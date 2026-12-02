package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.NovaContainer
import com.example.core.i18n.AppLanguage
import com.example.core.model.MemoryCategory
import com.example.core.model.RouterMode
import com.example.core.security.CryptoVault
import com.example.data.cloud.CloudMessagePayload
import com.example.data.files.ExtractedFileResult
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.IndexedFileEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.NovaSettingsState
import com.example.domain.agents.AgentCatalog
import com.example.domain.router.RouteEvent
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PendingAttachment(
  val displayName: String,
  val fileType: String,
  val extractedText: String,
)

data class PendingCloudConsentPrompt(
  val promptText: String,
  val attachment: PendingAttachment?,
  val overrideMode: RouterMode?,
  val allowWebSearch: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
  private val container: NovaContainer,
) : ViewModel() {

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  val conversations: StateFlow<List<ConversationEntity>> =
    _searchQuery
      .flatMapLatest { q ->
        if (q.isBlank()) container.database.conversationDao().observeAll()
        else container.database.conversationDao().search(q)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _activeThreadId = MutableStateFlow<String?>(null)
  val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

  val messages: StateFlow<List<ChatMessageEntity>> =
    _activeThreadId
      .flatMapLatest { tid ->
        if (tid == null) flowOf(emptyList())
        else container.database.chatMessageDao().observeForThread(tid)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _isGenerating = MutableStateFlow(false)
  val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

  private val _selectedAgentId = MutableStateFlow("personal_assistant")
  val selectedAgentId: StateFlow<String> = _selectedAgentId.asStateFlow()

  private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
  val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

  private val _pendingCloudConsent = MutableStateFlow<PendingCloudConsentPrompt?>(null)
  val pendingCloudConsent: StateFlow<PendingCloudConsentPrompt?> = _pendingCloudConsent.asStateFlow()

  private var generationJob: Job? = null

  fun setSearchQuery(q: String) {
    _searchQuery.value = q
  }

  fun selectThread(threadId: String) {
    _activeThreadId.value = threadId
  }

  fun selectAgent(agentId: String) {
    _selectedAgentId.value = agentId
  }

  fun createNewThread(title: String = "") {
    viewModelScope.launch {
      val id = UUID.randomUUID().toString()
      val conv =
        ConversationEntity(
          id = id,
          title = title.ifBlank { "NOVA Chat" },
          agentId = _selectedAgentId.value,
        )
      container.database.conversationDao().upsert(conv)
      _activeThreadId.value = id
    }
  }

  fun renameThread(threadId: String, newTitle: String) {
    if (newTitle.isBlank()) return
    viewModelScope.launch {
      container.database.conversationDao().rename(threadId, newTitle.trim(), System.currentTimeMillis())
    }
  }

  fun deleteThread(threadId: String) {
    viewModelScope.launch {
      container.database.conversationDao().deleteById(threadId)
      if (_activeThreadId.value == threadId) {
        _activeThreadId.value = null
      }
    }
  }

  fun attachUri(uri: Uri, explicitMime: String? = null) {
    viewModelScope.launch {
      val extracted: ExtractedFileResult = container.documentExtractor.extract(uri, explicitMime)
      val fileId = UUID.randomUUID().toString()
      container.database.indexedFileDao().upsert(
        IndexedFileEntity(
          id = fileId,
          displayName = extracted.displayName,
          mimeType = extracted.mimeType,
          fileType = extracted.fileType,
          localUri = uri.toString(),
          sizeBytes = extracted.sizeBytes,
          extractedText = extracted.extractedText,
          tablesJson = extracted.tablesJson,
          summary = extracted.summary,
          categoryLabel = extracted.categoryLabel,
        )
      )
      _pendingAttachment.value =
        PendingAttachment(
          displayName = extracted.displayName,
          fileType = extracted.fileType,
          extractedText = extracted.extractedText,
        )
    }
  }

  fun clearPendingAttachment() {
    _pendingAttachment.value = null
  }

  fun dismissCloudConsent() {
    _pendingCloudConsent.value = null
  }

  fun approveCloudConsentAndSend(settings: NovaSettingsState) {
    val pending = _pendingCloudConsent.value ?: return
    _pendingCloudConsent.value = null
    executeSend(
      promptText = pending.promptText,
      settings = settings,
      overrideMode = pending.overrideMode,
      attachment = pending.attachment,
      userConsentedCloudContext = true,
      allowWebSearch = pending.allowWebSearch,
    )
  }

  fun sendMessage(
    promptText: String,
    settings: NovaSettingsState,
    overrideMode: RouterMode? = null,
    allowWebSearch: Boolean = false,
  ) {
    val trimmed = promptText.trim()
    val attachment = _pendingAttachment.value
    if (trimmed.isBlank() && attachment == null) return

    val effectiveMode = overrideMode ?: settings.routerMode
    val willUseCloud =
      effectiveMode == RouterMode.CLOUD ||
        (effectiveMode == RouterMode.AUTO && container.routerEngine.isOnline())

    if (attachment != null && willUseCloud) {
      _pendingCloudConsent.value =
        PendingCloudConsentPrompt(
          promptText = trimmed.ifBlank { "Analyze attached file: ${attachment.displayName}" },
          attachment = attachment,
          overrideMode = overrideMode,
          allowWebSearch = allowWebSearch,
        )
      return
    }

    _pendingAttachment.value = null
    executeSend(
      promptText = trimmed.ifBlank { "Analyze attached file: ${attachment?.displayName}" },
      settings = settings,
      overrideMode = overrideMode,
      attachment = attachment,
      userConsentedCloudContext = false,
      allowWebSearch = allowWebSearch,
    )
  }

  private fun executeSend(
    promptText: String,
    settings: NovaSettingsState,
    overrideMode: RouterMode?,
    attachment: PendingAttachment?,
    userConsentedCloudContext: Boolean,
    allowWebSearch: Boolean,
  ) {
    _pendingAttachment.value = null
    generationJob?.cancel()
    generationJob =
      viewModelScope.launch {
        val threadId =
          _activeThreadId.value
            ?: UUID.randomUUID().toString().also { newId ->
              container.database.conversationDao().upsert(
                ConversationEntity(
                  id = newId,
                  title = promptText.take(40),
                  agentId = _selectedAgentId.value,
                )
              )
              _activeThreadId.value = newId
            }

        val existingHistory =
          container.database.chatMessageDao().getForThread(threadId).map {
            CloudMessagePayload(role = it.role, content = it.content)
          }

        val userMsg =
          ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            role = "user",
            content = promptText,
            attachmentName = attachment?.displayName,
            attachmentType = attachment?.fileType,
          )
        container.database.chatMessageDao().upsert(userMsg)

        val assistantId = UUID.randomUUID().toString()
        val initialAssistant =
          ChatMessageEntity(
            id = assistantId,
            threadId = threadId,
            role = "assistant",
            content = "",
            status = "STREAMING",
          )
        container.database.chatMessageDao().upsert(initialAssistant)
        _isGenerating.value = true

        val agentInstruction =
          AgentCatalog.agents.firstOrNull { it.id == _selectedAgentId.value }?.systemInstruction

        val builder = StringBuilder()
        var chosenEngine = ""
        var chosenModel = ""

        container.routerEngine
          .routeAndRespond(
            userPrompt = promptText,
            history = existingHistory,
            settings = settings,
            overrideMode = overrideMode,
            attachmentExtractedContext = attachment?.extractedText,
            userConsentedCloudContext = userConsentedCloudContext,
            agentSystemPrompt = agentInstruction,
            allowWebSearch = allowWebSearch,
            beforeCloudRequest = { container.syncRepository.requireCloudQuotaForCurrentUser() },
          )
          .collect { event ->
            when (event) {
              is RouteEvent.EngineSelected -> {
                chosenEngine =
                  if (settings.language == AppLanguage.AR) event.engine.labelAr
                  else event.engine.labelEn
                chosenModel = event.modelLabel
                container.database.chatMessageDao().upsert(
                  initialAssistant.copy(
                    engineName = chosenEngine,
                    modelId = chosenModel,
                    status = "STREAMING",
                  )
                )
              }
              is RouteEvent.Token -> {
                builder.append(event.delta)
                container.database.chatMessageDao().upsert(
                  initialAssistant.copy(
                    content = builder.toString(),
                    engineName = chosenEngine,
                    modelId = chosenModel,
                    status = "STREAMING",
                  )
                )
              }
              is RouteEvent.Completed -> {
                _isGenerating.value = false
                val finalEngine =
                  if (settings.language == AppLanguage.AR) event.engine.labelAr
                  else event.engine.labelEn
                container.database.chatMessageDao().upsert(
                  initialAssistant.copy(
                    content = event.fullText,
                    engineName = finalEngine,
                    modelId = event.modelLabel,
                    status = "DONE",
                    latencyMs = event.latencyMs,
                  )
                )
                val conv = container.database.conversationDao().getById(threadId)
                if (conv != null) {
                  container.database.conversationDao().upsert(
                    conv.copy(
                      title = if (conv.messageCount == 0) promptText.take(42) else conv.title,
                      lastPreview = event.fullText.take(100),
                      messageCount = conv.messageCount + 2,
                      updatedAt = System.currentTimeMillis(),
                    )
                  )
                }
              }
              is RouteEvent.Failed -> {
                _isGenerating.value = false
                val errText =
                  if (settings.language == AppLanguage.AR) event.messageAr else event.messageEn
                container.database.chatMessageDao().upsert(
                  initialAssistant.copy(
                    content = errText,
                    engineName =
                      if (settings.language == AppLanguage.AR) event.engine.labelAr
                      else event.engine.labelEn,
                    status = "ERROR",
                    errorCode = event.httpStatus,
                  )
                )
              }
            }
          }
      }
  }

  fun stopGeneration() {
    generationJob?.cancel()
    container.localModelManager.cancelGeneration()
    _isGenerating.value = false
  }

  fun retryOrRegenerate(assistantMsg: ChatMessageEntity, settings: NovaSettingsState, overrideMode: RouterMode? = null) {
    viewModelScope.launch {
      val threadMsgs = container.database.chatMessageDao().getForThread(assistantMsg.threadId)
      val idx = threadMsgs.indexOfFirst { it.id == assistantMsg.id }
      val lastUser =
        if (idx > 0) threadMsgs.subList(0, idx).lastOrNull { it.role == "user" }
        else threadMsgs.lastOrNull { it.role == "user" }
      container.database.chatMessageDao().deleteById(assistantMsg.id)
      if (lastUser != null) {
        executeSend(
          promptText = lastUser.content,
          settings = settings,
          overrideMode = overrideMode,
          attachment = null,
          userConsentedCloudContext = false,
          allowWebSearch = false,
        )
      }
    }
  }

  fun saveMessageToMemory(message: ChatMessageEntity) {
    viewModelScope.launch {
      val content = message.content.trim()
      if (content.isBlank()) return@launch
      val vec = container.localModelManager.computeEmbeddingVector(content).joinToString(",")
      container.database.memoryDao().upsert(
        MemoryEntity(
          id = UUID.randomUUID().toString(),
          category = MemoryCategory.CHAT_EXTRACT.id,
          title = content.lines().firstOrNull()?.take(50) ?: "Chat Memory",
          encryptedContent = CryptoVault.encrypt(content),
          sourceType = "chat",
          sourceRef = message.threadId,
          tagsCsv = message.modelId,
          embeddingJson = vec,
        )
      )
    }
  }

  companion object {
    fun factory(container: NovaContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer { ChatViewModel(container) }
    }
  }
}
