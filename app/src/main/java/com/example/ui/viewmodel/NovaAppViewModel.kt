package com.example.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.NovaContainer
import com.example.core.i18n.AppLanguage
import com.example.core.model.MemoryConsentPolicy
import com.example.core.model.NovaThemeStyle
import com.example.core.model.OrbVisualState
import com.example.core.model.RouterMode
import com.example.core.security.AppFingerprintHelper
import com.example.core.security.AppSigningInfo
import com.example.data.cloud.CloudCapabilities
import com.example.data.local.NovaSettingsState
import com.example.data.sync.RechargeCardDoc
import com.example.data.sync.ReferralRecordDoc
import com.example.data.sync.UserAccountDoc
import com.example.data.voice.VoiceUiState
import com.example.domain.router.RouteEvent
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceSessionResult(
  val transcript: String = "",
  val reply: String = "",
  val engineLabel: String = "",
  val isThinking: Boolean = false,
  val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class NovaAppViewModel(
  private val container: NovaContainer,
) : ViewModel() {

  val settings: StateFlow<NovaSettingsState> =
    container.preferences.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = NovaSettingsState(),
    )

  val authUser: StateFlow<FirebaseUser?> =
    container.syncRepository.observeAuthState().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = null,
    )

  val userAccount: StateFlow<UserAccountDoc?> =
    authUser
      .flatMapLatest { user ->
        if (user == null) flowOf(null)
        else container.syncRepository.observeUserAccount(user.uid)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val myReferrals: StateFlow<List<ReferralRecordDoc>> =
    authUser
      .flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else container.syncRepository.observeMyReferrals(user.uid)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val adminUsers: StateFlow<List<UserAccountDoc>> =
    userAccount
      .flatMapLatest { account ->
        if (account?.isAdmin == true) container.syncRepository.observeAllUsersAdmin()
        else flowOf(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val adminCards: StateFlow<List<RechargeCardDoc>> =
    userAccount
      .flatMapLatest { account ->
        if (account?.isAdmin == true) container.syncRepository.observeAllRechargeCardsAdmin()
        else flowOf(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val adminReferrals: StateFlow<List<ReferralRecordDoc>> =
    userAccount
      .flatMapLatest { account ->
        if (account?.isAdmin == true) container.syncRepository.observeAllReferralsAdmin()
        else flowOf(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val signingInfo: AppSigningInfo by lazy {
    AppFingerprintHelper.readSigningInfo(container.appContext)
  }

  private val _showWelcomeDialog = MutableStateFlow(false)
  val showWelcomeDialog: StateFlow<Boolean> = _showWelcomeDialog.asStateFlow()

  private val _isAuthBusy = MutableStateFlow(false)
  val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

  val voiceUiState: StateFlow<VoiceUiState> = container.voiceManager.state
  val loadedLocalModelId: StateFlow<String?> = container.localModelManager.loadedModelId

  private val _isOnline = MutableStateFlow(container.routerEngine.isOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val _voiceOverlayVisible = MutableStateFlow(false)
  val voiceOverlayVisible: StateFlow<Boolean> = _voiceOverlayVisible.asStateFlow()

  private val _voiceSession = MutableStateFlow(VoiceSessionResult())
  val voiceSession: StateFlow<VoiceSessionResult> = _voiceSession.asStateFlow()

  private val _isThinkingGlobally = MutableStateFlow(false)
  private val _hasGlobalError = MutableStateFlow(false)

  val orbState: StateFlow<OrbVisualState> =
    combine(voiceUiState, _isThinkingGlobally, _hasGlobalError) { voice, thinking, error ->
        when {
          error -> OrbVisualState.ERROR
          voice.isListening -> OrbVisualState.LISTENING
          thinking -> OrbVisualState.THINKING
          voice.isSpeaking -> OrbVisualState.SPEAKING
          else -> OrbVisualState.IDLE
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OrbVisualState.IDLE)

  private val _backendCapabilities = MutableStateFlow<CloudCapabilities?>(null)
  val backendCapabilities: StateFlow<CloudCapabilities?> = _backendCapabilities.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private var voiceJob: Job? = null

  init {
    viewModelScope.launch {
      container.localModelManager.seedCuratedCatalogIfEmpty()
      refreshConnectivity()
      val silent = container.syncRepository.attemptSilentSignIn(settings.value.language.code).getOrNull()
      if (silent?.isNewAccount == true) {
        _showWelcomeDialog.value = true
      }
    }
  }

  fun refreshConnectivity() {
    _isOnline.value = container.routerEngine.isOnline()
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun showStatusMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun dismissWelcomeDialog() {
    _showWelcomeDialog.value = false
  }

  fun toggleLanguage() {
    viewModelScope.launch {
      val next =
        if (settings.value.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
      container.preferences.setLanguage(next)
      authUser.value?.uid?.let { uid ->
        container.syncRepository.updatePreferredLanguage(uid, next.code)
      }
    }
  }

  fun setThemeStyle(style: NovaThemeStyle) {
    viewModelScope.launch { container.preferences.setThemeStyle(style) }
  }

  fun setRouterMode(mode: RouterMode) {
    viewModelScope.launch { container.preferences.setRouterMode(mode) }
  }

  fun updateCloudSettings(proxyUrl: String, modelId: String) {
    viewModelScope.launch {
      container.preferences.setBackendProxyUrl(proxyUrl)
      container.preferences.setCloudModelId(modelId)
    }
  }

  fun updateVoiceSettings(langTag: String, rate: Float) {
    viewModelScope.launch { container.preferences.setVoiceSettings(langTag, rate) }
  }

  fun setSoundEffectsEnabled(enabled: Boolean) {
    viewModelScope.launch { container.preferences.setSoundEffectsEnabled(enabled) }
  }

  fun setMemoryConsentPolicy(policy: MemoryConsentPolicy) {
    viewModelScope.launch { container.preferences.setMemoryConsentPolicy(policy) }
  }

  fun setWebSearchEnabled(enabled: Boolean) {
    viewModelScope.launch { container.preferences.setWebSearchEnabled(enabled) }
  }

  fun probeBackend() {
    viewModelScope.launch {
      refreshConnectivity()
      val res = container.cloudClient.checkBackendCapabilities(settings.value.backendProxyUrl)
      res
        .onSuccess { caps ->
          _backendCapabilities.value = caps
          _hasGlobalError.value = false
          val ar = settings.value.language == AppLanguage.AR
          _statusMessage.value =
            if (ar) {
              if (caps.numesKeyConfiguredOnBackend) "الخادم السحابي جاهز (${caps.defaultModel})"
              else "تم الاتصال بالخادم، لكن NUMES_API_KEY غير مضبوط على الخادم بعد."
            } else {
              if (caps.numesKeyConfiguredOnBackend) "Backend ready (${caps.defaultModel})"
              else "Backend reachable, but NUMES_API_KEY is not configured on the server yet."
            }
        }
        .onFailure { err ->
          _hasGlobalError.value = true
          _statusMessage.value = err.localizedMessage ?: "Backend unreachable"
        }
    }
  }

  fun signInWithGoogle(activity: Activity) {
    viewModelScope.launch {
      _isAuthBusy.value = true
      val res = container.syncRepository.signInInteractive(activity, settings.value.language.code)
      _isAuthBusy.value = false
      res
        .onSuccess { outcome ->
          if (outcome.isNewAccount) {
            _showWelcomeDialog.value = true
          }
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم تسجيل الدخول بحساب Google بنجاح"
            else "Signed in with Google successfully"
        }
        .onFailure { e ->
          _statusMessage.value = e.localizedMessage
        }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      container.syncRepository.signOut()
      _showWelcomeDialog.value = false
      _statusMessage.value =
        if (settings.value.language == AppLanguage.AR) "تم تسجيل الخروج"
        else "Signed out"
    }
  }

  fun saveAccessNote(note: String) {
    val uid = authUser.value?.uid ?: return
    viewModelScope.launch {
      container.syncRepository.updateAccessNote(uid, note)
        .onSuccess {
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم إرسال الملاحظة للأدمن"
            else "Note sent to Admin"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun redeemRechargeCard(rawCode: String) {
    val user = authUser.value ?: return
    viewModelScope.launch {
      container.syncRepository.redeemRechargeCard(user.uid, user.email, rawCode)
        .onSuccess { card ->
          val ar = settings.value.language == AppLanguage.AR
          val proPart = if (card.grantsPro) (if (ar) " + تفعيل PRO!" else " + PRO Activated!") else ""
          _statusMessage.value =
            if (ar) "تم شحن +${card.pointsValue} نقطة بنجاح$proPart"
            else "Redeemed +${card.pointsValue} points$proPart"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun applyReferralCode(rawCode: String) {
    val user = authUser.value ?: return
    viewModelScope.launch {
      container.syncRepository.applyReferralCode(user.uid, user.email, user.displayName, rawCode)
        .onSuccess {
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم تفعيل كود الدعوة بنجاح"
            else "Referral code applied"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  // --- ADMIN CONTROLS ---

  fun adminApproveUser(targetUid: String) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, status = "APPROVED")
        .onSuccess {
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تمت الموافقة على المستخدم"
            else "User approved"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminBanUser(targetUid: String) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, status = "BANNED")
        .onSuccess {
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم حظر المستخدم"
            else "User suspended"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminTogglePro(targetUid: String, nextPro: Boolean) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, proActive = nextPro)
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminSetUserPoints(targetUid: String, newPoints: Long) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, points = newPoints)
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminSetUserQuota(targetUid: String, newLimit: Long) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, aiQuotaLimit = newLimit)
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminResetUserUsage(targetUid: String) {
    viewModelScope.launch {
      container.syncRepository.adminUpdateUser(targetUid, aiRequestsUsed = 0L)
        .onSuccess {
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم تصفير عداد الاستهلاك"
            else "AI usage counter reset"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminCreateRechargeCard(customCode: String?, pointsValue: Long, grantsPro: Boolean) {
    val adminUid = authUser.value?.uid ?: return
    viewModelScope.launch {
      container.syncRepository.adminCreateRechargeCard(adminUid, customCode, pointsValue, grantsPro)
        .onSuccess { code ->
          _statusMessage.value =
            if (settings.value.language == AppLanguage.AR) "تم إنشاء بطاقة الشحن: $code"
            else "Created recharge card: $code"
        }
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  fun adminToggleCardDisabled(code: String, disable: Boolean) {
    viewModelScope.launch {
      container.syncRepository.adminSetRechargeCardDisabled(code, disable)
        .onFailure { _statusMessage.value = it.localizedMessage }
    }
  }

  // --- VOICE OVERLAY ---

  fun openVoiceOverlay() {
    _voiceOverlayVisible.value = true
  }

  fun closeVoiceOverlay() {
    container.voiceManager.stopListening()
    container.voiceManager.stopSpeaking()
    _voiceOverlayVisible.value = false
  }

  fun startVoiceCapture() {
    refreshConnectivity()
    _hasGlobalError.value = false
    val langTag = settings.value.voiceLanguageTag
    container.voiceManager.startListening(langTag) { transcript ->
      processVoiceTranscript(transcript)
    }
  }

  fun stopVoiceCapture() {
    container.voiceManager.stopListening()
  }

  fun processVoiceTranscript(transcript: String) {
    voiceJob?.cancel()
    voiceJob =
      viewModelScope.launch {
        _isThinkingGlobally.value = true
        _hasGlobalError.value = false
        _voiceSession.value =
          VoiceSessionResult(transcript = transcript, isThinking = true)

        val currentSettings = settings.value
        val buffer = StringBuilder()
        var engineLabel = ""

        container.routerEngine
          .routeAndRespond(
            userPrompt = transcript,
            history = emptyList(),
            settings = currentSettings,
            beforeCloudRequest = { container.syncRepository.requireCloudQuotaForCurrentUser() },
          )
          .collect { event ->
            when (event) {
              is RouteEvent.EngineSelected -> {
                engineLabel = "${event.engine.labelEn} (${event.modelLabel})"
              }
              is RouteEvent.Token -> {
                buffer.append(event.delta)
                _voiceSession.value =
                  _voiceSession.value.copy(
                    reply = buffer.toString(),
                    engineLabel = engineLabel,
                  )
              }
              is RouteEvent.Completed -> {
                _isThinkingGlobally.value = false
                _voiceSession.value =
                  VoiceSessionResult(
                    transcript = transcript,
                    reply = event.fullText,
                    engineLabel = "${event.engine.labelEn} • ${event.modelLabel}",
                    isThinking = false,
                  )
                container.voiceManager.speak(
                  event.fullText,
                  currentSettings.voiceLanguageTag,
                  currentSettings.voiceSpeechRate,
                )
              }
              is RouteEvent.Failed -> {
                _isThinkingGlobally.value = false
                _hasGlobalError.value = true
                val errMsg =
                  if (currentSettings.language == AppLanguage.AR) event.messageAr
                  else event.messageEn
                _voiceSession.value =
                  VoiceSessionResult(
                    transcript = transcript,
                    reply = "",
                    engineLabel = event.engine.labelEn,
                    isThinking = false,
                    error = errMsg,
                  )
              }
            }
          }
      }
  }

  fun stopVoicePlayback() {
    container.voiceManager.stopSpeaking()
  }

  fun replayVoiceReply() {
    val s = settings.value
    container.voiceManager.replayLast(s.voiceLanguageTag, s.voiceSpeechRate)
  }

  fun speakText(text: String) {
    val s = settings.value
    container.voiceManager.speak(text, s.voiceLanguageTag, s.voiceSpeechRate)
  }

  companion object {
    fun factory(container: NovaContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer { NovaAppViewModel(container) }
    }
  }
}
