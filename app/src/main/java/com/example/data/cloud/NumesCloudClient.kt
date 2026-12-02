package com.example.data.cloud

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class CloudMessagePayload(
  val role: String,
  val content: String,
)

data class CloudCapabilities(
  val provider: String,
  val defaultModel: String,
  val streaming: Boolean,
  val visionDirect: Boolean,
  val audioDirect: Boolean,
  val nativeToolCallingTested: Boolean,
  val paidFallbackAllowed: Boolean,
  val numesKeyConfiguredOnBackend: Boolean,
)

data class WebSearchResult(
  val title: String,
  val snippet: String,
  val url: String,
)

sealed interface CloudStreamEvent {
  data class Token(val text: String) : CloudStreamEvent
  data class Completed(val fullText: String, val latencyMs: Long, val modelUsed: String) :
    CloudStreamEvent
  data class Failed(
    val httpStatus: Int?,
    val code: String,
    val retryable: Boolean,
    val freeModelUnavailable: Boolean,
    val messageAr: String,
    val messageEn: String,
  ) : CloudStreamEvent
}

class NumesCloudClient(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build(),
) {
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun checkBackendCapabilities(baseUrl: String): Result<CloudCapabilities> =
    withContext(Dispatchers.IO) {
      val cleanBase = baseUrl.trim().removeSuffix("/")
      if (cleanBase.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Backend URL is empty"))
      }
      try {
        val healthReq = Request.Builder().url("$cleanBase/health").get().build()
        val healthRes = client.newCall(healthReq).execute()
        val healthBody = healthRes.body?.string().orEmpty()
        val healthJson = if (healthBody.isNotBlank()) JSONObject(healthBody) else JSONObject()

        val capReq = Request.Builder().url("$cleanBase/api/v1/capabilities").get().build()
        val capRes = client.newCall(capReq).execute()
        if (!capRes.isSuccessful) {
          return@withContext Result.failure(
            IllegalStateException("Backend returned HTTP ${capRes.code}")
          )
        }
        val capJson = JSONObject(capRes.body?.string().orEmpty())
        Result.success(
          CloudCapabilities(
            provider = capJson.optString("provider", "Numes AI"),
            defaultModel =
              capJson.optString("defaultModel", "deepseek/deepseek-v4.1-flash:free"),
            streaming = capJson.optBoolean("streaming", true),
            visionDirect = capJson.optBoolean("visionDirect", false),
            audioDirect = capJson.optBoolean("audioDirect", false),
            nativeToolCallingTested = capJson.optBoolean("nativeToolCallingTested", false),
            paidFallbackAllowed = capJson.optBoolean("paidFallbackAllowed", false),
            numesKeyConfiguredOnBackend = healthJson.optBoolean("numesConfigured", false),
          )
        )
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun webSearch(baseUrl: String, query: String): Result<List<WebSearchResult>> =
    withContext(Dispatchers.IO) {
      val cleanBase = baseUrl.trim().removeSuffix("/")
      try {
        val payload = JSONObject().apply { put("query", query) }
        val req =
          Request.Builder()
            .url("$cleanBase/api/v1/search")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val res = client.newCall(req).execute()
        if (!res.isSuccessful) {
          return@withContext Result.failure(IllegalStateException("HTTP ${res.code}"))
        }
        val json = JSONObject(res.body?.string().orEmpty())
        val arr = json.optJSONArray("results") ?: JSONArray()
        val out = buildList {
          for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            add(
              WebSearchResult(
                title = item.optString("title"),
                snippet = item.optString("snippet"),
                url = item.optString("url"),
              )
            )
          }
        }
        Result.success(out)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  fun streamChatCompletion(
    baseUrl: String,
    modelId: String,
    sessionId: String,
    messages: List<CloudMessagePayload>,
    stream: Boolean = true,
  ): Flow<CloudStreamEvent> = callbackFlow {
    val cleanBase = baseUrl.trim().removeSuffix("/")
    val startedAt = System.currentTimeMillis()
    val literalModel = modelId.trim().ifBlank { "deepseek/deepseek-v4.1-flash:free" }

    val msgArray = JSONArray().apply {
      messages.forEach { msg ->
        put(
          JSONObject().apply {
            put("role", msg.role)
            put("content", msg.content)
          }
        )
      }
    }
    val payload = JSONObject().apply {
      put("model", literalModel)
      put("messages", msgArray)
      put("stream", stream)
      put("temperature", 0.7)
    }

    val request =
      Request.Builder()
        .url("$cleanBase/api/v1/chat/completions")
        .header("x-nova-session", sessionId)
        .header("Accept", if (stream) "text/event-stream" else "application/json")
        .post(payload.toString().toRequestBody(jsonMediaType))
        .build()

    val call: Call = client.newCall(request)
    try {
      val response = withContext(Dispatchers.IO) { call.execute() }
      if (!response.isSuccessful) {
        val status = response.code
        response.close()
        trySend(mapHttpFailure(status))
        close()
        return@callbackFlow
      }

      val body = response.body
      if (body == null) {
        response.close()
        trySend(mapHttpFailure(502))
        close()
        return@callbackFlow
      }

      val contentType = response.header("Content-Type").orEmpty()
      val fullBuilder = StringBuilder()

      if (stream && contentType.contains("text/event-stream", ignoreCase = true)) {
        withContext(Dispatchers.IO) {
          BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
              val trimmed = line!!.trim()
              if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
              val dataPart = trimmed.removePrefix("data:").trim()
              if (dataPart == "[DONE]") break
              try {
                val obj = JSONObject(dataPart)
                val choices = obj.optJSONArray("choices") ?: continue
                if (choices.length() == 0) continue
                val choice0 = choices.getJSONObject(0)
                val delta = choice0.optJSONObject("delta")
                val token = delta?.optString("content").orEmpty()
                if (token.isNotEmpty()) {
                  fullBuilder.append(token)
                  trySend(CloudStreamEvent.Token(token))
                }
              } catch (_: Exception) {
                // Ignore non-JSON keepalive comments
              }
            }
          }
        }
      } else {
        val raw = withContext(Dispatchers.IO) { body.string() }
        val json = JSONObject(raw)
        val content =
          json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        if (content.isNotEmpty()) {
          fullBuilder.append(content)
          trySend(CloudStreamEvent.Token(content))
        }
      }

      response.close()
      trySend(
        CloudStreamEvent.Completed(
          fullText = fullBuilder.toString(),
          latencyMs = System.currentTimeMillis() - startedAt,
          modelUsed = literalModel,
        )
      )
    } catch (e: SocketTimeoutException) {
      trySend(
        CloudStreamEvent.Failed(
          httpStatus = 504,
          code = "TIMEOUT",
          retryable = true,
          freeModelUnavailable = true,
          messageAr = "انتهت مهلة الاتصال بخادم Numes السحابي. يمكنك إعادة المحاولة.",
          messageEn = "Connection to Numes cloud timed out. Please retry.",
        )
      )
    } catch (e: Exception) {
      trySend(
        CloudStreamEvent.Failed(
          httpStatus = null,
          code = "NETWORK_ERROR",
          retryable = true,
          freeModelUnavailable = true,
          messageAr = "النموذج المجاني غير متاح مؤقتاً (${e.localizedMessage ?: "خطأ اتصال"}).",
          messageEn = "Free cloud model is temporarily unavailable (${e.localizedMessage ?: "network error"}).",
        )
      )
    }

    close()
    awaitClose { call.cancel() }
  }

  private fun mapHttpFailure(status: Int): CloudStreamEvent.Failed {
    val (ar, en) =
      when (status) {
        401 ->
          "فشل التحقق من التفويض على الخادم السحابي (401)." to
            "Cloud proxy authorization failed (401)."
        403 ->
          "تم رفض الوصول إلى النموذج السحابي (403)." to
            "Cloud model access forbidden (403)."
        404 ->
          "نقطة الاتصال أو معرف النموذج غير موجود (404)." to
            "Cloud endpoint or model ID not found (404)."
        429 ->
          "تم بلوغ حد الطلبات للنموذج المجاني مؤقتاً (429). أعد المحاولة بعد قليل." to
            "Free model rate limit reached (429). Please retry shortly."
        500, 502, 503 ->
          "النموذج المجاني غير متاح مؤقتاً ($status). لم يتم التحويل إلى أي نموذج مدفوع." to
            "Free cloud model is temporarily unavailable ($status). No paid fallback was triggered."
        else ->
          "حدث خطأ في الاتصال السحابي ($status)." to "Cloud connection error ($status)."
      }
    return CloudStreamEvent.Failed(
      httpStatus = status,
      code = "HTTP_$status",
      retryable = status in setOf(408, 429, 500, 502, 503, 504),
      freeModelUnavailable = true,
      messageAr = ar,
      messageEn = en,
    )
  }
}
