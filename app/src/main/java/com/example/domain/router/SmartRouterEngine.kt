package com.example.domain.router

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.core.i18n.AppLanguage
import com.example.core.model.EngineType
import com.example.core.model.MemoryCategory
import com.example.core.model.RouterMode
import com.example.core.security.CryptoVault
import com.example.data.cloud.CloudMessagePayload
import com.example.data.cloud.CloudStreamEvent
import com.example.data.cloud.NumesCloudClient
import com.example.data.life.LifeCommandParser
import com.example.data.life.ParsedNovaCommand
import com.example.data.local.LifeItemDao
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import com.example.data.local.NovaSettingsState
import com.example.data.local.UsageLogDao
import com.example.data.local.UsageLogEntity
import com.example.data.localai.LocalModelManager
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface RouteEvent {
  data class EngineSelected(val engine: EngineType, val modelLabel: String) : RouteEvent
  data class Token(val delta: String) : RouteEvent
  data class Completed(
    val fullText: String,
    val engine: EngineType,
    val modelLabel: String,
    val latencyMs: Long,
    val suggestedMemoryToConfirm: String? = null,
  ) : RouteEvent
  data class Failed(
    val engine: EngineType,
    val httpStatus: Int?,
    val freeModelUnavailable: Boolean,
    val noLocalModelLoaded: Boolean,
    val messageAr: String,
    val messageEn: String,
  ) : RouteEvent
}

class SmartRouterEngine(
  private val context: Context,
  private val numesCloudClient: NumesCloudClient,
  private val localModelManager: LocalModelManager,
  private val memoryDao: MemoryDao,
  private val lifeItemDao: LifeItemDao,
  private val usageLogDao: UsageLogDao,
) {
  fun isOnline(): Boolean {
    return try {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val network = cm.activeNetwork ?: return false
      val caps = cm.getNetworkCapabilities(network) ?: return false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
      false
    }
  }

  fun routeAndRespond(
    userPrompt: String,
    history: List<CloudMessagePayload>,
    settings: NovaSettingsState,
    overrideMode: RouterMode? = null,
    attachmentExtractedContext: String? = null,
    userConsentedCloudContext: Boolean = false,
    agentSystemPrompt: String? = null,
    allowWebSearch: Boolean = false,
    beforeCloudRequest: (suspend () -> Result<Unit>)? = null,
  ): Flow<RouteEvent> = flow {
    val startedAt = System.currentTimeMillis()
    val effectiveMode = overrideMode ?: settings.routerMode
    val isArabic = settings.language == AppLanguage.AR

    // 1. Internal Life / Memory tool fast path (no big LLM needed!)
    if (attachmentExtractedContext.isNullOrBlank() && agentSystemPrompt.isNullOrBlank()) {
      val lifeItems = lifeItemDao.getAllOnce()
      when (val cmd = LifeCommandParser.parse(userPrompt, lifeItems)) {
        is ParsedNovaCommand.CreateLifeItem -> {
          lifeItemDao.upsert(cmd.item)
          val reply = if (isArabic) cmd.replyAr else cmd.replyEn
          emit(RouteEvent.EngineSelected(EngineType.LOCAL_TOOL, "NOVA Life Engine"))
          emit(RouteEvent.Token(reply))
          emit(
            RouteEvent.Completed(
              fullText = reply,
              engine = EngineType.LOCAL_TOOL,
              modelLabel = "NOVA Life Engine",
              latencyMs = System.currentTimeMillis() - startedAt,
            )
          )
          logUsage(EngineType.LOCAL_TOOL.name, "life_parser", null, System.currentTimeMillis() - startedAt, true, null)
          return@flow
        }
        is ParsedNovaCommand.QueryExpensesMonth -> {
          val reply = if (isArabic) cmd.replyAr else cmd.replyEn
          emit(RouteEvent.EngineSelected(EngineType.LOCAL_TOOL, "NOVA Finance Query"))
          emit(RouteEvent.Token(reply))
          emit(RouteEvent.Completed(reply, EngineType.LOCAL_TOOL, "NOVA Finance Query", System.currentTimeMillis() - startedAt))
          return@flow
        }
        is ParsedNovaCommand.QueryPendingTasks -> {
          val reply = if (isArabic) cmd.replyAr else cmd.replyEn
          emit(RouteEvent.EngineSelected(EngineType.LOCAL_TOOL, "NOVA Tasks Query"))
          emit(RouteEvent.Token(reply))
          emit(RouteEvent.Completed(reply, EngineType.LOCAL_TOOL, "NOVA Tasks Query", System.currentTimeMillis() - startedAt))
          return@flow
        }
        is ParsedNovaCommand.SaveMemoryRequest -> {
          val mem =
            MemoryEntity(
              id = UUID.randomUUID().toString(),
              category = MemoryCategory.PERSONAL.id,
              title = cmd.content.take(48),
              encryptedContent = CryptoVault.encrypt(cmd.content),
              sourceType = "chat",
              embeddingJson = localModelManager.computeEmbeddingVector(cmd.content).joinToString(","),
            )
          memoryDao.upsert(mem)
          val reply =
            if (isArabic) "تم حفظ المعلومة في الذاكرة الذكية المشفرة: «${cmd.content}»."
            else "Saved to encrypted Smart Memory: \"${cmd.content}\"."
          emit(RouteEvent.EngineSelected(EngineType.LOCAL_MEMORY, "NOVA Smart Memory"))
          emit(RouteEvent.Token(reply))
          emit(RouteEvent.Completed(reply, EngineType.LOCAL_MEMORY, "NOVA Smart Memory", System.currentTimeMillis() - startedAt))
          return@flow
        }
        is ParsedNovaCommand.RecallMemoryQuery -> {
          val matched = searchMemories(cmd.topicQuery)
          val reply =
            if (matched.isEmpty()) {
              if (isArabic) "لم أجد معلومات محفوظة عن «${cmd.topicQuery}» في ذاكرتك."
              else "I found no saved memories matching \"${cmd.topicQuery}\"."
            } else {
              val header =
                if (isArabic) "إليك ما تم حفظه بإذنك عن «${cmd.topicQuery}»:\n"
                else "Here is what you saved about \"${cmd.topicQuery}\":\n"
              header + matched.joinToString("\n") { "• [${it.first.category}] ${it.second} (${it.first.sourceType})" }
            }
          emit(RouteEvent.EngineSelected(EngineType.LOCAL_MEMORY, "NOVA Smart Memory"))
          emit(RouteEvent.Token(reply))
          emit(RouteEvent.Completed(reply, EngineType.LOCAL_MEMORY, "NOVA Smart Memory", System.currentTimeMillis() - startedAt))
          return@flow
        }
        ParsedNovaCommand.NotInternalCommand -> Unit
      }
    }

    // 2. Decide Cloud vs Local
    val online = isOnline()
    val localLoadedId = localModelManager.loadedModelId.value
    val wantsLocalOnly =
      effectiveMode == RouterMode.LOCAL ||
        (effectiveMode == RouterMode.AUTO && !online) ||
        (!attachmentExtractedContext.isNullOrBlank() && !userConsentedCloudContext && localLoadedId != null)

    if (wantsLocalOnly) {
      if (localLoadedId == null) {
        val msgAr =
          if (!online) "لا يوجد اتصال بالإنترنت، ولا يوجد نموذج محلي محمّل في الذاكرة. يرجى تحميل نموذج GGUF من مدير النماذج."
          else "لا يوجد نموذج محلي محمّل حالياً. افتح «النماذج المحلية» لتحميل وتشغيل نموذج GGUF."
        val msgEn =
          if (!online) "You are offline and no local GGUF model is loaded in RAM. Load a GGUF model from Local Model Manager."
          else "No local GGUF model is currently loaded. Open Local Model Manager to load one."
        emit(
          RouteEvent.Failed(
            engine = EngineType.LOCAL_LLM,
            httpStatus = null,
            freeModelUnavailable = false,
            noLocalModelLoaded = true,
            messageAr = msgAr,
            messageEn = msgEn,
          )
        )
        return@flow
      }

      emit(RouteEvent.EngineSelected(EngineType.LOCAL_LLM, localLoadedId))
      val sysPrompt =
        agentSystemPrompt
          ?: "You are NOVA AI, a helpful Arabic & English personal assistant running locally on Android. Never invent memories."
      val ctx = attachmentExtractedContext?.take(3000).orEmpty()
      val fullOut = StringBuilder()
      try {
        localModelManager.streamLocalCompletion(sysPrompt, ctx, userPrompt).collect { token ->
          fullOut.append(token)
          emit(RouteEvent.Token(token))
        }
        val latency = System.currentTimeMillis() - startedAt
        logUsage(EngineType.LOCAL_LLM.name, localLoadedId, null, latency, true, null)
        emit(RouteEvent.Completed(fullOut.toString(), EngineType.LOCAL_LLM, localLoadedId, latency))
      } catch (e: Exception) {
        val latency = System.currentTimeMillis() - startedAt
        logUsage(EngineType.LOCAL_LLM.name, localLoadedId, null, latency, false, e.localizedMessage)
        emit(
          RouteEvent.Failed(
            engine = EngineType.LOCAL_LLM,
            httpStatus = null,
            freeModelUnavailable = false,
            noLocalModelLoaded = false,
            messageAr = "تعذر إكمال التوليد المحلي: ${e.localizedMessage}",
            messageEn = "Local generation failed: ${e.localizedMessage}",
          )
        )
      }
      return@flow
    }

    // 3. Cloud Path via Numes Proxy
    if (!online) {
      emit(
        RouteEvent.Failed(
          engine = EngineType.CLOUD_NUMES,
          httpStatus = null,
          freeModelUnavailable = true,
          noLocalModelLoaded = localLoadedId == null,
          messageAr = "لا يوجد اتصال بالإنترنت لاستخدام النموذج السحابي.",
          messageEn = "No internet connection for Cloud DeepSeek.",
        )
      )
      return@flow
    }

    if (beforeCloudRequest != null) {
      val quotaResult = beforeCloudRequest.invoke()
      if (quotaResult.isFailure) {
        val reason = quotaResult.exceptionOrNull()?.localizedMessage.orEmpty()
        emit(
          RouteEvent.Failed(
            engine = EngineType.CLOUD_NUMES,
            httpStatus = 403,
            freeModelUnavailable = true,
            noLocalModelLoaded = localLoadedId == null,
            messageAr = "تم إيقاف الطلب السحابي: ${reason.ifBlank { "الحساب بانتظار الموافقة أو انتهت حصة الاستخدام." }}",
            messageEn = "Cloud AI blocked: ${reason.ifBlank { "Approval pending or AI quota limit reached." }}",
          )
        )
        return@flow
      }
    }

    val webContext =
      if (allowWebSearch && settings.webSearchEnabled) {
        val searchRes = numesCloudClient.webSearch(settings.backendProxyUrl, userPrompt).getOrNull()
        if (!searchRes.isNullOrEmpty()) {
          "\n\n[Web Search Context]\n" +
            searchRes.joinToString("\n") { "- ${it.title}: ${it.snippet} (${it.url})" }
        } else ""
      } else ""

    val systemInstruction =
      buildString {
        append(
          agentSystemPrompt
            ?: "You are NOVA AI (YOUR PERSONAL INTELLIGENCE), an advanced Arabic-first & English bilingual personal assistant. Answer clearly using Markdown, tables, and code blocks when helpful. Never fabricate memories or claim tool execution that did not happen."
        )
        if (!attachmentExtractedContext.isNullOrBlank() && userConsentedCloudContext) {
          append("\n\n[User-Approved Extracted Document Context]\n")
          append(attachmentExtractedContext.take(12_000))
        }
        if (webContext.isNotBlank()) append(webContext)
      }

    val messages =
      buildList {
        add(CloudMessagePayload("system", systemInstruction))
        addAll(history.takeLast(12))
        add(CloudMessagePayload("user", userPrompt))
      }

    val cloudModel = settings.cloudModelId
    emit(RouteEvent.EngineSelected(EngineType.CLOUD_NUMES, cloudModel))

    numesCloudClient
      .streamChatCompletion(
        baseUrl = settings.backendProxyUrl,
        modelId = cloudModel,
        sessionId = "nova_android_session",
        messages = messages,
        stream = true,
      )
      .collect { event ->
        when (event) {
          is CloudStreamEvent.Token -> emit(RouteEvent.Token(event.text))
          is CloudStreamEvent.Completed -> {
            logUsage(EngineType.CLOUD_NUMES.name, event.modelUsed, 200, event.latencyMs, true, null)
            emit(
              RouteEvent.Completed(
                fullText = event.fullText,
                engine = EngineType.CLOUD_NUMES,
                modelLabel = event.modelUsed,
                latencyMs = event.latencyMs,
              )
            )
          }
          is CloudStreamEvent.Failed -> {
            val latency = System.currentTimeMillis() - startedAt
            logUsage(
              EngineType.CLOUD_NUMES.name,
              cloudModel,
              event.httpStatus,
              latency,
              false,
              event.code,
            )
            emit(
              RouteEvent.Failed(
                engine = EngineType.CLOUD_NUMES,
                httpStatus = event.httpStatus,
                freeModelUnavailable = event.freeModelUnavailable,
                noLocalModelLoaded = false,
                messageAr = event.messageAr,
                messageEn = event.messageEn,
              )
            )
          }
        }
      }
  }

  suspend fun searchMemories(query: String): List<Pair<MemoryEntity, String>> {
    val all = memoryDao.getAllOnce()
    if (query.isBlank()) {
      return all.map { it to CryptoVault.decrypt(it.encryptedContent) }
    }
    val qVec = localModelManager.computeEmbeddingVector(query)
    val qLower = query.lowercase()
    return all
      .map { mem ->
        val plain = CryptoVault.decrypt(mem.encryptedContent)
        val lexicalScore =
          if (mem.title.lowercase().contains(qLower) || plain.lowercase().contains(qLower) || mem.tagsCsv.lowercase().contains(qLower)) {
            1.0f
          } else 0f
        val memVec =
          mem.embeddingJson
            .split(',')
            .mapNotNull { it.toFloatOrNull() }
            .toFloatArray()
        val semanticScore =
          if (memVec.size == qVec.size) localModelManager.cosineSimilarity(qVec, memVec) else 0f
        Triple(mem, plain, lexicalScore + semanticScore)
      }
      .filter { it.third > 0.28f }
      .sortedByDescending { it.third }
      .map { it.first to it.second }
  }

  private suspend fun logUsage(
    engine: String,
    modelId: String,
    httpStatus: Int?,
    latencyMs: Long,
    success: Boolean,
    errorType: String?,
  ) {
    usageLogDao.insert(
      UsageLogEntity(
        id = UUID.randomUUID().toString(),
        engineName = engine,
        modelId = modelId,
        httpStatus = httpStatus,
        latencyMs = latencyMs,
        success = success,
        errorType = errorType,
      )
    )
  }
}
