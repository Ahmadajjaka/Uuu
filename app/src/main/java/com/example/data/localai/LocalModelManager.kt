package com.example.data.localai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.data.local.LocalModelDao
import com.example.data.local.LocalModelEntity
import com.llamatik.library.platform.GenStream
import com.llamatik.library.platform.LlamaBridge
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class DeviceMemorySnapshot(
  val availableRamMb: Long,
  val totalRamMb: Long,
  val freeStorageMb: Long,
)

class LocalModelManager(
  private val context: Context,
  private val localModelDao: LocalModelDao,
) {
  private val modelsDir: File by lazy {
    File(context.filesDir, "nova_models").apply { mkdirs() }
  }

  private val downloadClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  private val _loadedModelId = MutableStateFlow<String?>(null)
  val loadedModelId: StateFlow<String?> = _loadedModelId.asStateFlow()

  private val _loadedEmbedModelId = MutableStateFlow<String?>(null)
  val loadedEmbedModelId: StateFlow<String?> = _loadedEmbedModelId.asStateFlow()

  private val _engineStatusNote = MutableStateFlow<String>("")
  val engineStatusNote: StateFlow<String> = _engineStatusNote.asStateFlow()

  fun observeCatalog(): Flow<List<LocalModelEntity>> = localModelDao.observeAll()

  suspend fun seedCuratedCatalogIfEmpty() =
    withContext(Dispatchers.IO) {
      val curated =
        listOf(
          LocalModelEntity(
            id = "qwen2_5_0_5b_q4",
            name = "Qwen 2.5 0.5B Instruct",
            family = "Qwen",
            categoryCode = "A",
            quantization = "Q4_K_M",
            architecture = "qwen2",
            license = "Apache-2.0",
            supportedLanguages = "AR / EN / 29+",
            downloadUrl =
              "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 417_000_000L,
            estimatedRamMb = 750,
            isCompatibleWithLlamaCpp = true,
          ),
          LocalModelEntity(
            id = "qwen2_5_1_5b_q4",
            name = "Qwen 2.5 1.5B Instruct",
            family = "Qwen",
            categoryCode = "B",
            quantization = "Q4_K_M",
            architecture = "qwen2",
            license = "Apache-2.0",
            supportedLanguages = "AR / EN",
            downloadUrl =
              "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 1_030_000_000L,
            estimatedRamMb = 1550,
            isCompatibleWithLlamaCpp = true,
          ),
          LocalModelEntity(
            id = "qwen2_5_coder_1_5b_q4",
            name = "Qwen 2.5 Coder 1.5B",
            family = "Qwen",
            categoryCode = "C",
            quantization = "Q4_K_M",
            architecture = "qwen2",
            license = "Apache-2.0",
            supportedLanguages = "Code / AR / EN",
            downloadUrl =
              "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 1_030_000_000L,
            estimatedRamMb = 1550,
            isCompatibleWithLlamaCpp = true,
          ),
          LocalModelEntity(
            id = "gemma_2_2b_it_q4",
            name = "Gemma 2 2B Instruct",
            family = "Gemma",
            categoryCode = "D",
            quantization = "Q4_K_M",
            architecture = "gemma2",
            license = "Gemma Terms",
            supportedLanguages = "AR / EN",
            downloadUrl =
              "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 1_710_000_000L,
            estimatedRamMb = 2400,
            isCompatibleWithLlamaCpp = true,
          ),
          LocalModelEntity(
            id = "llama_3_2_1b_q4",
            name = "Llama 3.2 1B Instruct",
            family = "Llama",
            categoryCode = "E",
            quantization = "Q4_K_M",
            architecture = "llama",
            license = "Llama 3.2 Community",
            supportedLanguages = "Multilingual",
            downloadUrl =
              "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 808_000_000L,
            estimatedRamMb = 1200,
            isCompatibleWithLlamaCpp = true,
          ),
          LocalModelEntity(
            id = "all_minilm_l6_v2_f16",
            name = "All-MiniLM-L6-v2 Embed",
            family = "MiniLM",
            categoryCode = "F",
            quantization = "F16",
            architecture = "bert",
            license = "Apache-2.0",
            supportedLanguages = "Semantic Vectors",
            downloadUrl =
              "https://huggingface.co/second-state/All-MiniLM-L6-v2-Embedding-GGUF/resolve/main/all-MiniLM-L6-v2-ggml-model-f16.gguf",
            expectedSha256 = "",
            downloadSizeBytes = 46_000_000L,
            estimatedRamMb = 160,
            isCompatibleWithLlamaCpp = true,
          ),
        )
      localModelDao.insertIgnore(curated)
    }

  fun readDeviceMemory(): DeviceMemorySnapshot {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memInfo)
    val stat = StatFs(context.filesDir.absolutePath)
    val freeStorageMb = (stat.availableBytes / (1024L * 1024L))
    return DeviceMemorySnapshot(
      availableRamMb = memInfo.availMem / (1024L * 1024L),
      totalRamMb = memInfo.totalMem / (1024L * 1024L),
      freeStorageMb = freeStorageMb,
    )
  }

  suspend fun downloadModel(modelId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val model = localModelDao.getById(modelId) ?: return@withContext Result.failure(
        IllegalArgumentException("Model not found")
      )
      if (!model.isCompatibleWithLlamaCpp) {
        return@withContext Result.failure(IllegalStateException("Incompatible GGUF architecture"))
      }
      val snapshot = readDeviceMemory()
      val requiredMb = model.downloadSizeBytes / (1024L * 1024L) + 150L
      if (snapshot.freeStorageMb < requiredMb) {
        return@withContext Result.failure(
          IllegalStateException("Insufficient storage: need ${requiredMb}MB, free ${snapshot.freeStorageMb}MB")
        )
      }

      val targetFile = File(modelsDir, "${model.id}.gguf")
      val partFile = File(modelsDir, "${model.id}.gguf.part")

      localModelDao.upsert(model.copy(status = "DOWNLOADING", downloadProgress = 0.01f))
      return@withContext try {
        val req = Request.Builder().url(model.downloadUrl).get().build()
        val response = downloadClient.newCall(req).execute()
        if (!response.isSuccessful) {
          response.close()
          localModelDao.upsert(model.copy(status = "ERROR", downloadProgress = 0f))
          return@withContext Result.failure(IllegalStateException("Download HTTP ${response.code}"))
        }
        val body = response.body ?: run {
          response.close()
          localModelDao.upsert(model.copy(status = "ERROR", downloadProgress = 0f))
          return@withContext Result.failure(IllegalStateException("Empty download body"))
        }

        val totalBytes = body.contentLength().takeIf { it > 0 } ?: model.downloadSizeBytes
        var downloaded = 0L
        var lastReportedProgress = 0f

        body.byteStream().use { input ->
          FileOutputStream(partFile).use { output ->
            val buf = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
              output.write(buf, 0, read)
              downloaded += read
              val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.01f, 0.99f)
              if (progress - lastReportedProgress >= 0.03f) {
                lastReportedProgress = progress
                localModelDao.upsert(model.copy(status = "DOWNLOADING", downloadProgress = progress))
              }
            }
          }
        }
        response.close()

        if (!verifyGgufMagic(partFile)) {
          partFile.delete()
          localModelDao.upsert(model.copy(status = "ERROR", downloadProgress = 0f))
          return@withContext Result.failure(IllegalStateException("Invalid GGUF file header"))
        }

        if (model.expectedSha256.isNotBlank()) {
          val actualHash = computeSha256(partFile)
          if (!actualHash.equals(model.expectedSha256, ignoreCase = true)) {
            partFile.delete()
            localModelDao.upsert(model.copy(status = "ERROR", downloadProgress = 0f))
            return@withContext Result.failure(IllegalStateException("SHA-256 verification failed"))
          }
        }

        if (targetFile.exists()) targetFile.delete()
        partFile.renameTo(targetFile)

        localModelDao.upsert(
          model.copy(
            localPath = targetFile.absolutePath,
            downloadSizeBytes = targetFile.length(),
            status = "INSTALLED",
            downloadProgress = 1f,
          )
        )
        Result.success(Unit)
      } catch (e: CancellationException) {
        partFile.delete()
        localModelDao.upsert(model.copy(status = "NOT_INSTALLED", downloadProgress = 0f))
        throw e
      } catch (e: Exception) {
        partFile.delete()
        localModelDao.upsert(model.copy(status = "ERROR", downloadProgress = 0f))
        Result.failure(e)
      }
    }

  suspend fun importLocalGguf(uri: Uri, displayName: String, categoryCode: String): Result<LocalModelEntity> =
    withContext(Dispatchers.IO) {
      val id = "custom_${UUID.randomUUID().toString().take(8)}"
      val target = File(modelsDir, "$id.gguf")
      return@withContext try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: return@withContext Result.failure(IllegalStateException("Cannot open GGUF URI"))

        if (!verifyGgufMagic(target)) {
          target.delete()
          return@withContext Result.failure(
            IllegalStateException("Selected file is not a valid GGUF model (missing GGUF magic header)")
          )
        }

        val sizeBytes = target.length()
        val estRam = ((sizeBytes / (1024L * 1024L)) * 1.45).toInt().coerceAtLeast(256)
        val record =
          LocalModelEntity(
            id = id,
            name = displayName.removeSuffix(".gguf"),
            family = "Custom GGUF",
            categoryCode = categoryCode,
            quantization = "GGUF",
            architecture = "llama.cpp",
            license = "User Supplied",
            supportedLanguages = "AR / EN",
            downloadUrl = "",
            expectedSha256 = computeSha256(target),
            downloadSizeBytes = sizeBytes,
            estimatedRamMb = estRam,
            localPath = target.absolutePath,
            status = "INSTALLED",
            downloadProgress = 1f,
            isCompatibleWithLlamaCpp = true,
          )
        localModelDao.upsert(record)
        Result.success(record)
      } catch (e: Exception) {
        target.delete()
        Result.failure(e)
      }
    }

  suspend fun loadModel(modelId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val model = localModelDao.getById(modelId) ?: return@withContext Result.failure(
        IllegalArgumentException("Model not found")
      )
      val path = model.localPath
      if (path.isNullOrBlank() || !File(path).exists()) {
        return@withContext Result.failure(IllegalStateException("Model file not installed"))
      }

      val mem = readDeviceMemory()
      if (mem.availableRamMb < (model.estimatedRamMb * 0.75)) {
        _engineStatusNote.value =
          "RAM low (${mem.availableRamMb}MB free, ~${model.estimatedRamMb}MB recommended)"
      }

      // Single heavy model guard: unload active chat model before loading another
      if (model.categoryCode != "F" && _loadedModelId.value != null && _loadedModelId.value != modelId) {
        unloadActiveChatModel()
      }

      localModelDao.upsert(model.copy(status = "LOADING"))
      return@withContext try {
        val ok =
          if (model.categoryCode == "F") {
            LlamaBridge.initEmbedModel(path)
          } else {
            LlamaBridge.updateGenerateParams(
              temperature = 0.65f,
              maxTokens = 768,
              topP = 0.9f,
              topK = 40,
              repeatPenalty = 1.1f,
              contextLength = 2048,
              numThreads = 4,
              useMmap = true,
              flashAttention = false,
              batchSize = 256,
            )
            LlamaBridge.initGenerateModel(path)
          }

        if (ok) {
          if (model.categoryCode == "F") {
            _loadedEmbedModelId.value = model.id
          } else {
            _loadedModelId.value = model.id
          }
          localModelDao.upsert(model.copy(status = "LOADED"))
          Result.success(Unit)
        } else {
          localModelDao.upsert(model.copy(status = "ERROR"))
          Result.failure(IllegalStateException("llama.cpp rejected model initialization"))
        }
      } catch (t: Throwable) {
        localModelDao.upsert(model.copy(status = "ERROR"))
        Result.failure(IllegalStateException("Native engine error: ${t.localizedMessage}", t))
      }
    }

  suspend fun unloadActiveChatModel() =
    withContext(Dispatchers.IO) {
      val activeId = _loadedModelId.value
      try {
        LlamaBridge.shutdown()
      } catch (_: Throwable) {}
      _loadedModelId.value = null
      _loadedEmbedModelId.value = null
      if (activeId != null) {
        localModelDao.getById(activeId)?.let {
          val nextStatus = if (!it.localPath.isNullOrBlank() && File(it.localPath).exists()) "INSTALLED" else "NOT_INSTALLED"
          localModelDao.upsert(it.copy(status = nextStatus))
        }
      }
    }

  suspend fun deleteModel(modelId: String) =
    withContext(Dispatchers.IO) {
      if (_loadedModelId.value == modelId || _loadedEmbedModelId.value == modelId) {
        unloadActiveChatModel()
      }
      val model = localModelDao.getById(modelId) ?: return@withContext
      model.localPath?.let { File(it).delete() }
      if (model.downloadUrl.isBlank()) {
        localModelDao.deleteById(modelId)
      } else {
        localModelDao.upsert(
          model.copy(localPath = null, status = "NOT_INSTALLED", downloadProgress = 0f)
        )
      }
    }

  fun streamLocalCompletion(
    systemPrompt: String,
    contextBlock: String,
    userPrompt: String,
  ): Flow<String> = callbackFlow {
    if (_loadedModelId.value == null) {
      close(IllegalStateException("No local GGUF model is loaded"))
      return@callbackFlow
    }
    try {
      LlamaBridge.generateStreamWithContext(
        systemPrompt,
        contextBlock,
        userPrompt,
        object : GenStream {
          override fun onDelta(delta: String) {
            trySend(delta)
          }

          override fun onComplete() {
            close()
          }

          override fun onError(message: String) {
            close(IllegalStateException(message))
          }
        },
      )
    } catch (t: Throwable) {
      close(t)
    }
    awaitClose {
      try {
        LlamaBridge.nativeCancelGenerate()
      } catch (_: Throwable) {}
    }
  }

  fun cancelGeneration() {
    try {
      LlamaBridge.nativeCancelGenerate()
    } catch (_: Throwable) {}
  }

  suspend fun benchmarkLoadedModel(modelId: String): Result<Float> =
    withContext(Dispatchers.IO) {
      if (_loadedModelId.value != modelId) {
        val loaded = loadModel(modelId)
        if (loaded.isFailure) return@withContext Result.failure(loaded.exceptionOrNull()!!)
      }
      val started = System.currentTimeMillis()
      return@withContext try {
        val out = LlamaBridge.generate("Count from 1 to 20 concisely.")
        val elapsedSec = ((System.currentTimeMillis() - started).coerceAtLeast(100L)) / 1000f
        val approxTokens = (out.split(Regex("\\s+")).size * 1.35f).coerceAtLeast(1f)
        val tps = approxTokens / elapsedSec
        localModelDao.getById(modelId)?.let {
          localModelDao.upsert(it.copy(lastBenchmarkTps = tps))
        }
        Result.success(tps)
      } catch (t: Throwable) {
        Result.failure(t)
      }
    }

  fun computeEmbeddingVector(text: String): FloatArray {
    if (_loadedEmbedModelId.value != null) {
      try {
        val nativeVec = LlamaBridge.embed(text)
        if (nativeVec.isNotEmpty()) return nativeVec
      } catch (_: Throwable) {}
    }
    // Lightweight deterministic semantic hashing fallback (64-dim) when F16 GGUF embedding model isn't loaded
    val dim = 64
    val vec = FloatArray(dim)
    val tokens = text.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
    for (token in tokens) {
      val hash = token.hashCode()
      val idx = ((hash % dim) + dim) % dim
      vec[idx] += 1f
      for (i in 0 until (token.length - 2)) {
        val tri = token.substring(i, i + 3).hashCode()
        val triIdx = ((tri % dim) + dim) % dim
        vec[triIdx] += 0.5f
      }
    }
    val norm = sqrt(vec.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-5f)
    for (i in vec.indices) vec[i] /= norm
    return vec
  }

  fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0f
    var dot = 0f
    for (i in a.indices) dot += a[i] * b[i]
    return dot
  }

  private fun verifyGgufMagic(file: File): Boolean {
    if (!file.exists() || file.length() < 4) return false
    return try {
      FileInputStream(file).use { fis ->
        val header = ByteArray(4)
        if (fis.read(header) != 4) return false
        header[0] == 'G'.code.toByte() &&
          header[1] == 'G'.code.toByte() &&
          header[2] == 'U'.code.toByte() &&
          header[3] == 'F'.code.toByte()
      }
    } catch (_: Exception) {
      false
    }
  }

  private fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buf = ByteArray(64 * 1024)
      var read: Int
      while (fis.read(buf).also { read = it } != -1) {
        digest.update(buf, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
