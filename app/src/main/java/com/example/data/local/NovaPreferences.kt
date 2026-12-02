package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.core.i18n.AppLanguage
import com.example.core.model.MemoryConsentPolicy
import com.example.core.model.NovaThemeStyle
import com.example.core.model.RouterMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

data class NovaSettingsState(
  val language: AppLanguage = AppLanguage.AR,
  val themeStyle: NovaThemeStyle = NovaThemeStyle.NIGHT,
  val routerMode: RouterMode = RouterMode.AUTO,
  val backendProxyUrl: String = BuildConfig.NOVA_DEFAULT_BACKEND_URL,
  val cloudProviderName: String = "Numes AI",
  val cloudModelId: String = "deepseek/deepseek-v4.1-flash:free",
  val activeLocalModelId: String = "",
  val voiceLanguageTag: String = "ar-SA",
  val voiceSpeechRate: Float = 1.0f,
  val soundEffectsEnabled: Boolean = true,
  val memoryConsentPolicy: MemoryConsentPolicy = MemoryConsentPolicy.ASK_ALWAYS,
  val webSearchEnabled: Boolean = true,
)

class NovaPreferences(private val context: Context) {
  private object Keys {
    val LANGUAGE = stringPreferencesKey("language")
    val THEME_STYLE = stringPreferencesKey("theme_style")
    val ROUTER_MODE = stringPreferencesKey("router_mode")
    val BACKEND_URL = stringPreferencesKey("backend_proxy_url")
    val CLOUD_MODEL_ID = stringPreferencesKey("cloud_model_id")
    val ACTIVE_LOCAL_MODEL_ID = stringPreferencesKey("active_local_model_id")
    val VOICE_LANG = stringPreferencesKey("voice_lang")
    val VOICE_RATE = floatPreferencesKey("voice_rate")
    val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
    val MEMORY_CONSENT = stringPreferencesKey("memory_consent")
    val WEB_SEARCH = booleanPreferencesKey("web_search")
  }

  val settingsFlow: Flow<NovaSettingsState> =
    context.novaDataStore.data.map { prefs ->
      NovaSettingsState(
        language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
        themeStyle = NovaThemeStyle.fromId(prefs[Keys.THEME_STYLE]),
        routerMode = RouterMode.fromId(prefs[Keys.ROUTER_MODE]),
        backendProxyUrl = prefs[Keys.BACKEND_URL]?.takeIf { it.isNotBlank() }
          ?: BuildConfig.NOVA_DEFAULT_BACKEND_URL,
        cloudModelId = prefs[Keys.CLOUD_MODEL_ID]?.takeIf { it.isNotBlank() }
          ?: "deepseek/deepseek-v4.1-flash:free",
        activeLocalModelId = prefs[Keys.ACTIVE_LOCAL_MODEL_ID] ?: "",
        voiceLanguageTag = prefs[Keys.VOICE_LANG] ?: "ar-SA",
        voiceSpeechRate = prefs[Keys.VOICE_RATE] ?: 1.0f,
        soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
        memoryConsentPolicy = MemoryConsentPolicy.fromId(prefs[Keys.MEMORY_CONSENT]),
        webSearchEnabled = prefs[Keys.WEB_SEARCH] ?: true,
      )
    }

  suspend fun setLanguage(language: AppLanguage) {
    context.novaDataStore.edit {
      it[Keys.LANGUAGE] = language.code
      it[Keys.VOICE_LANG] = if (language == AppLanguage.AR) "ar-SA" else "en-US"
    }
  }

  suspend fun setThemeStyle(style: NovaThemeStyle) {
    context.novaDataStore.edit { it[Keys.THEME_STYLE] = style.id }
  }

  suspend fun setRouterMode(mode: RouterMode) {
    context.novaDataStore.edit { it[Keys.ROUTER_MODE] = mode.id }
  }

  suspend fun setBackendProxyUrl(url: String) {
    context.novaDataStore.edit { it[Keys.BACKEND_URL] = url.trim().removeSuffix("/") }
  }

  suspend fun setCloudModelId(modelId: String) {
    context.novaDataStore.edit {
      it[Keys.CLOUD_MODEL_ID] = modelId.trim().ifBlank { "deepseek/deepseek-v4.1-flash:free" }
    }
  }

  suspend fun setActiveLocalModelId(modelId: String) {
    context.novaDataStore.edit { it[Keys.ACTIVE_LOCAL_MODEL_ID] = modelId }
  }

  suspend fun setVoiceSettings(languageTag: String, rate: Float) {
    context.novaDataStore.edit {
      it[Keys.VOICE_LANG] = languageTag
      it[Keys.VOICE_RATE] = rate.coerceIn(0.6f, 1.8f)
    }
  }

  suspend fun setSoundEffectsEnabled(enabled: Boolean) {
    context.novaDataStore.edit { it[Keys.SOUND_EFFECTS] = enabled }
  }

  suspend fun setMemoryConsentPolicy(policy: MemoryConsentPolicy) {
    context.novaDataStore.edit { it[Keys.MEMORY_CONSENT] = policy.id }
  }

  suspend fun setWebSearchEnabled(enabled: Boolean) {
    context.novaDataStore.edit { it[Keys.WEB_SEARCH] = enabled }
  }
}
