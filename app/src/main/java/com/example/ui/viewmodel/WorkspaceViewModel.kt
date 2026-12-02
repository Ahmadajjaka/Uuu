package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.NovaContainer
import com.example.core.i18n.AppLanguage
import com.example.core.model.LifeItemType
import com.example.core.model.MemoryCategory
import com.example.core.model.RouterMode
import com.example.core.security.CryptoVault
import com.example.data.cloud.CloudMessagePayload
import com.example.data.local.AgentRunEntity
import com.example.data.local.IndexedFileEntity
import com.example.data.local.LifeItemEntity
import com.example.data.local.LocalModelEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.NovaSettingsState
import com.example.data.local.UsageLogEntity
import com.example.data.localai.DeviceMemorySnapshot
import com.example.domain.agents.AgentCatalog
import com.example.domain.agents.AgentStepStatus
import com.example.domain.agents.AgentWorkflowStep
import com.example.domain.router.RouteEvent
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class DecryptedMemoryUi(
  val entity: MemoryEntity,
  val plainContent: String,
)

data class ActiveAgentWorkflow(
  val runId: String,
  val agentId: String,
  val goal: String,
  val fileId: String?,
  val steps: List<AgentWorkflowStep>,
  val generatedOutput: String = "",
  val statusMessage: String = "",
)

class WorkspaceViewModel(
  private val container: NovaContainer,
) : ViewModel() {

  // --- SMART MEMORY ---
  private val _memoryQuery = MutableStateFlow("")
  val memoryQuery: StateFlow<String> = _memoryQuery.asStateFlow()

  private val _memoryCategoryFilter = MutableStateFlow<String?>(null)
  val memoryCategoryFilter: StateFlow<String?> = _memoryCategoryFilter.asStateFlow()

  val memories: StateFlow<List<DecryptedMemoryUi>> =
    combine(
        container.database.memoryDao().observeAll(),
        _memoryQuery,
        _memoryCategoryFilter,
      ) { rawList, query, catFilter ->
        val filteredCat =
          if (catFilter == null) rawList else rawList.filter { it.category == catFilter }
        val decrypted =
          filteredCat.map { DecryptedMemoryUi(it, CryptoVault.decrypt(it.encryptedContent)) }
        if (query.isBlank()) {
          decrypted
        } else {
          val qVec = container.localModelManager.computeEmbeddingVector(query)
          val qLower = query.lowercase()
          decrypted
            .map { item ->
              val lexical =
                if (
                  item.entity.title.lowercase().contains(qLower) ||
                    item.plainContent.lowercase().contains(qLower) ||
                    item.entity.tagsCsv.lowercase().contains(qLower)
                ) 1.0f else 0f
              val vec =
                item.entity.embeddingJson
                  .split(',')
                  .mapNotNull { it.toFloatOrNull() }
                  .toFloatArray()
              val semantic =
                if (vec.size == qVec.size) container.localModelManager.cosineSimilarity(qVec, vec)
                else 0f
              item to (lexical + semantic)
            }
            .filter { it.second > 0.25f }
            .sortedByDescending { it.second }
            .map { it.first }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  fun setMemorySearch(q: String) {
    _memoryQuery.value = q
  }

  fun setMemoryCategory(cat: String?) {
    _memoryCategoryFilter.value = cat
  }

  fun upsertMemory(
    existingId: String? = null,
    title: String,
    content: String,
    category: MemoryCategory,
    sourceType: String = "manual",
    tagsCsv: String = "",
  ) {
    if (title.isBlank() || content.isBlank()) return
    viewModelScope.launch {
      val vec = container.localModelManager.computeEmbeddingVector("$title $content").joinToString(",")
      container.database.memoryDao().upsert(
        MemoryEntity(
          id = existingId ?: UUID.randomUUID().toString(),
          category = category.id,
          title = title.trim(),
          encryptedContent = CryptoVault.encrypt(content.trim()),
          sourceType = sourceType,
          tagsCsv = tagsCsv.trim(),
          embeddingJson = vec,
          updatedAt = System.currentTimeMillis(),
        )
      )
    }
  }

  fun deleteMemory(id: String) {
    viewModelScope.launch { container.database.memoryDao().deleteById(id) }
  }

  // --- AI FILES CENTER ---
  val indexedFiles: StateFlow<List<IndexedFileEntity>> =
    container.database.indexedFileDao().observeAll().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      emptyList(),
    )

  private val _fileActionOutput = MutableStateFlow<String>("")
  val fileActionOutput: StateFlow<String> = _fileActionOutput.asStateFlow()

  private val _isFileBusy = MutableStateFlow(false)
  val isFileBusy: StateFlow<Boolean> = _isFileBusy.asStateFlow()

  fun importFile(uri: Uri, explicitMime: String? = null) {
    viewModelScope.launch {
      _isFileBusy.value = true
      val extracted = container.documentExtractor.extract(uri, explicitMime)
      container.database.indexedFileDao().upsert(
        IndexedFileEntity(
          id = UUID.randomUUID().toString(),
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
      _fileActionOutput.value = extracted.summary
      _isFileBusy.value = false
    }
  }

  fun deleteFile(id: String) {
    viewModelScope.launch { container.database.indexedFileDao().deleteById(id) }
  }

  fun generateLocalQaForFile(file: IndexedFileEntity) {
    val pairs = container.documentExtractor.generateQaPairs(file.extractedText)
    _fileActionOutput.value =
      pairs.joinToString("\n\n") { (q, a) -> "$q\n$a" }.ifBlank { file.summary }
  }

  fun saveFileExtractAsNote(file: IndexedFileEntity) {
    viewModelScope.launch {
      container.database.lifeItemDao().upsert(
        LifeItemEntity(
          id = UUID.randomUUID().toString(),
          itemType = LifeItemType.NOTE.id,
          title = file.displayName,
          details = file.summary.ifBlank { file.extractedText.take(1500) },
          category = file.categoryLabel,
        )
      )
      _fileActionOutput.value = "Saved note from ${file.displayName}"
    }
  }

  fun askFileWithRouter(
    file: IndexedFileEntity,
    question: String,
    settings: NovaSettingsState,
    consentedToCloud: Boolean,
  ) {
    viewModelScope.launch {
      _isFileBusy.value = true
      _fileActionOutput.value = ""
      val sb = StringBuilder()
      container.routerEngine
        .routeAndRespond(
          userPrompt = question,
          history = emptyList(),
          settings = settings,
          overrideMode = if (consentedToCloud) null else RouterMode.LOCAL,
          attachmentExtractedContext = file.extractedText,
          userConsentedCloudContext = consentedToCloud,
          beforeCloudRequest = { container.syncRepository.requireCloudQuotaForCurrentUser() },
        )
        .collect { ev ->
          when (ev) {
            is RouteEvent.Token -> {
              sb.append(ev.delta)
              _fileActionOutput.value = sb.toString()
            }
            is RouteEvent.Completed -> {
              _fileActionOutput.value = ev.fullText
              _isFileBusy.value = false
            }
            is RouteEvent.Failed -> {
              val localSummary = container.documentExtractor.buildExtractiveSummary(file.extractedText, file.displayName)
              val msg = if (settings.language == AppLanguage.AR) ev.messageAr else ev.messageEn
              _fileActionOutput.value = "$msg\n\n---\n$localSummary"
              _isFileBusy.value = false
            }
            is RouteEvent.EngineSelected -> Unit
          }
        }
    }
  }

  // --- LIFE MANAGEMENT ---
  val lifeItems: StateFlow<List<LifeItemEntity>> =
    container.database.lifeItemDao().observeAll().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      emptyList(),
    )

  private val _lifeCommandFeedback = MutableStateFlow<String>("")
  val lifeCommandFeedback: StateFlow<String> = _lifeCommandFeedback.asStateFlow()

  fun addLifeItem(
    type: LifeItemType,
    title: String,
    details: String = "",
    category: String = "General",
    amount: Double? = null,
    currency: String = "EUR",
    dueAtMillis: Long? = null,
  ) {
    if (title.isBlank()) return
    viewModelScope.launch {
      container.database.lifeItemDao().upsert(
        LifeItemEntity(
          id = UUID.randomUUID().toString(),
          itemType = type.id,
          title = title.trim(),
          details = details.trim(),
          category = category,
          amount = amount,
          currency = currency,
          dueAtMillis = dueAtMillis,
        )
      )
    }
  }

  fun toggleLifeItemComplete(item: LifeItemEntity) {
    viewModelScope.launch {
      if (item.itemType == LifeItemType.HABIT.id) {
        container.database.lifeItemDao().upsert(
          item.copy(
            streakCount = item.streakCount + 1,
            updatedAt = System.currentTimeMillis(),
          )
        )
      } else {
        val next = if (item.status == "COMPLETED") "ACTIVE" else "COMPLETED"
        container.database.lifeItemDao().updateStatus(item.id, next, System.currentTimeMillis())
      }
    }
  }

  fun deleteLifeItem(id: String) {
    viewModelScope.launch { container.database.lifeItemDao().deleteById(id) }
  }

  fun runLifeNaturalCommand(command: String, settings: NovaSettingsState) {
    if (command.isBlank()) return
    viewModelScope.launch {
      container.routerEngine
        .routeAndRespond(
          userPrompt = command,
          history = emptyList(),
          settings = settings,
          overrideMode = RouterMode.LOCAL,
        )
        .collect { ev ->
          when (ev) {
            is RouteEvent.Completed -> _lifeCommandFeedback.value = ev.fullText
            is RouteEvent.Failed ->
              _lifeCommandFeedback.value =
                if (settings.language == AppLanguage.AR) ev.messageAr else ev.messageEn
            else -> Unit
          }
        }
    }
  }

  // --- LOCAL MODEL MANAGER ---
  val localModels: StateFlow<List<LocalModelEntity>> =
    container.localModelManager.observeCatalog().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      emptyList(),
    )

  val loadedModelId: StateFlow<String?> = container.localModelManager.loadedModelId

  private val _deviceMemory = MutableStateFlow(container.localModelManager.readDeviceMemory())
  val deviceMemory: StateFlow<DeviceMemorySnapshot> = _deviceMemory.asStateFlow()

  private val _modelFeedback = MutableStateFlow<String?>(null)
  val modelFeedback: StateFlow<String?> = _modelFeedback.asStateFlow()

  fun refreshDeviceMemory() {
    _deviceMemory.value = container.localModelManager.readDeviceMemory()
  }

  fun clearModelFeedback() {
    _modelFeedback.value = null
  }

  fun downloadModel(modelId: String) {
    viewModelScope.launch {
      val res = container.localModelManager.downloadModel(modelId)
      res.onFailure { _modelFeedback.value = it.localizedMessage }
      refreshDeviceMemory()
    }
  }

  fun loadLocalModel(modelId: String) {
    viewModelScope.launch {
      val res = container.localModelManager.loadModel(modelId)
      res
        .onSuccess {
          container.preferences.setActiveLocalModelId(modelId)
          _modelFeedback.value = "Loaded $modelId"
        }
        .onFailure { _modelFeedback.value = it.localizedMessage }
      refreshDeviceMemory()
    }
  }

  fun unloadLocalModel() {
    viewModelScope.launch {
      container.localModelManager.unloadActiveChatModel()
      container.preferences.setActiveLocalModelId("")
      refreshDeviceMemory()
    }
  }

  fun deleteLocalModel(modelId: String) {
    viewModelScope.launch {
      container.localModelManager.deleteModel(modelId)
      refreshDeviceMemory()
    }
  }

  fun benchmarkLocalModel(modelId: String) {
    viewModelScope.launch {
      val res = container.localModelManager.benchmarkLoadedModel(modelId)
      res
        .onSuccess { tps ->
          _modelFeedback.value = "Benchmark: ${"%.2f".format(tps)} tokens/sec"
        }
        .onFailure { _modelFeedback.value = it.localizedMessage }
    }
  }

  fun importLocalGguf(uri: Uri, displayName: String, categoryCode: String) {
    viewModelScope.launch {
      val res = container.localModelManager.importLocalGguf(uri, displayName, categoryCode)
      res
        .onSuccess { _modelFeedback.value = "Imported ${it.name}" }
        .onFailure { _modelFeedback.value = it.localizedMessage }
    }
  }

  // --- AI AGENTS ---
  val agentRuns: StateFlow<List<AgentRunEntity>> =
    container.database.agentRunDao().observeAll().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      emptyList(),
    )

  private val _activeWorkflow = MutableStateFlow<ActiveAgentWorkflow?>(null)
  val activeWorkflow: StateFlow<ActiveAgentWorkflow?> = _activeWorkflow.asStateFlow()

  fun startAgentWorkflow(
    agentId: String,
    goal: String,
    selectedFile: IndexedFileEntity?,
    settings: NovaSettingsState,
    allowCloud: Boolean,
  ) {
    if (goal.isBlank()) return
    val runId = UUID.randomUUID().toString()
    val steps = AgentCatalog.buildWorkflowForGoal(goal, selectedFile != null)
    _activeWorkflow.value =
      ActiveAgentWorkflow(
        runId = runId,
        agentId = agentId,
        goal = goal,
        fileId = selectedFile?.id,
        steps = steps,
      )
    advanceWorkflow(settings, selectedFile, allowCloud)
  }

  fun approveCurrentAgentStep(settings: NovaSettingsState, selectedFile: IndexedFileEntity?, allowCloud: Boolean) {
    val wf = _activeWorkflow.value ?: return
    val idx = wf.steps.indexOfFirst { it.status == AgentStepStatus.AWAITING_APPROVAL }
    if (idx < 0) return
    val step = wf.steps[idx]

    viewModelScope.launch {
      val updatedSteps = wf.steps.toMutableList()
      updatedSteps[idx] = step.copy(status = AgentStepStatus.RUNNING)
      _activeWorkflow.value = wf.copy(steps = updatedSteps)

      when (step.toolName) {
        "life_write" -> {
          container.database.lifeItemDao().upsert(
            LifeItemEntity(
              id = UUID.randomUUID().toString(),
              itemType = LifeItemType.TASK.id,
              title = wf.goal.take(120),
              details = wf.generatedOutput.take(1000),
              category = "Agent Plan",
            )
          )
        }
        "memory_write" -> {
          val text = wf.generatedOutput.ifBlank { wf.goal }
          container.database.memoryDao().upsert(
            MemoryEntity(
              id = UUID.randomUUID().toString(),
              category = MemoryCategory.PROJECT.id,
              title = wf.goal.take(50),
              encryptedContent = CryptoVault.encrypt(text),
              sourceType = "agent:${wf.agentId}",
              embeddingJson = container.localModelManager.computeEmbeddingVector(text).joinToString(","),
            )
          )
        }
      }

      updatedSteps[idx] = step.copy(status = AgentStepStatus.COMPLETED, resultNote = "Approved & executed")
      _activeWorkflow.value = _activeWorkflow.value?.copy(steps = updatedSteps)
      persistAgentRun(_activeWorkflow.value!!)
      advanceWorkflow(settings, selectedFile, allowCloud)
    }
  }

  fun rejectCurrentAgentStep() {
    val wf = _activeWorkflow.value ?: return
    val updated =
      wf.steps.map {
        if (it.status == AgentStepStatus.AWAITING_APPROVAL) {
          it.copy(status = AgentStepStatus.SKIPPED, resultNote = "Cancelled by user")
        } else it
      }
    _activeWorkflow.value = wf.copy(steps = updated, statusMessage = "Sensitive step skipped")
  }

  private fun advanceWorkflow(
    settings: NovaSettingsState,
    selectedFile: IndexedFileEntity?,
    allowCloud: Boolean,
  ) {
    viewModelScope.launch {
      val current = _activeWorkflow.value ?: return@launch
      val nextIdx = current.steps.indexOfFirst { it.status == AgentStepStatus.PENDING }
      if (nextIdx < 0) {
        persistAgentRun(current)
        return@launch
      }
      val step = current.steps[nextIdx]
      if (step.requiresApproval) {
        val updated = current.steps.toMutableList()
        updated[nextIdx] = step.copy(status = AgentStepStatus.AWAITING_APPROVAL)
        _activeWorkflow.value = current.copy(steps = updated)
        return@launch
      }

      val runningList = current.steps.toMutableList()
      runningList[nextIdx] = step.copy(status = AgentStepStatus.RUNNING)
      _activeWorkflow.value = current.copy(steps = runningList)

      var outputText = current.generatedOutput
      if (step.toolName == "file_extract" && selectedFile != null) {
        outputText = selectedFile.summary.ifBlank { selectedFile.extractedText.take(1500) }
      } else if (step.toolName == "ai_reasoning") {
        val agent = AgentCatalog.agents.firstOrNull { it.id == current.agentId }
        val sb = StringBuilder()
        container.routerEngine
          .routeAndRespond(
            userPrompt = current.goal,
            history = emptyList<CloudMessagePayload>(),
            settings = settings,
            overrideMode = if (allowCloud) agent?.defaultEngine else RouterMode.LOCAL,
            attachmentExtractedContext = selectedFile?.extractedText,
            userConsentedCloudContext = allowCloud,
            agentSystemPrompt = agent?.systemInstruction,
            beforeCloudRequest = { container.syncRepository.requireCloudQuotaForCurrentUser() },
          )
          .collect { ev ->
            when (ev) {
              is RouteEvent.Token -> {
                sb.append(ev.delta)
                _activeWorkflow.value = _activeWorkflow.value?.copy(generatedOutput = sb.toString())
              }
              is RouteEvent.Completed -> outputText = ev.fullText
              is RouteEvent.Failed -> {
                outputText =
                  if (selectedFile != null) selectedFile.summary
                  else if (settings.language == AppLanguage.AR) ev.messageAr else ev.messageEn
              }
              else -> Unit
            }
          }
      }

      val doneList = (_activeWorkflow.value ?: current).steps.toMutableList()
      doneList[nextIdx] = step.copy(status = AgentStepStatus.COMPLETED)
      _activeWorkflow.value =
        (_activeWorkflow.value ?: current).copy(steps = doneList, generatedOutput = outputText)
      advanceWorkflow(settings, selectedFile, allowCloud)
    }
  }

  private suspend fun persistAgentRun(wf: ActiveAgentWorkflow) {
    val arr = JSONArray()
    wf.steps.forEach {
      arr.put(
        JSONObject().apply {
          put("title", it.titleEn)
          put("status", it.status.name)
        }
      )
    }
    val done = wf.steps.all { it.status == AgentStepStatus.COMPLETED || it.status == AgentStepStatus.SKIPPED }
    container.database.agentRunDao().upsert(
      AgentRunEntity(
        id = wf.runId,
        agentId = wf.agentId,
        goalPrompt = wf.goal,
        stepsJson = arr.toString(),
        status = if (done) "COMPLETED" else "AWAITING_APPROVAL",
        outputSummary = wf.generatedOutput.take(500),
      )
    )
  }

  // --- TELEMETRY & EXPORT ---
  val usageLogs: StateFlow<List<UsageLogEntity>> =
    container.database.usageLogDao().observeRecent().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      emptyList(),
    )

  suspend fun exportAllDataJson(): String {
    val memories = container.database.memoryDao().getAllOnce()
    val life = container.database.lifeItemDao().getAllOnce()
    val files = container.database.indexedFileDao().getAllOnce()
    val root = JSONObject()
    root.put("app", "NOVA AI")
    root.put("exportedAt", System.currentTimeMillis())
    root.put(
      "memories",
      JSONArray().apply {
        memories.forEach {
          put(
            JSONObject().apply {
              put("id", it.id)
              put("category", it.category)
              put("title", it.title)
              put("content", CryptoVault.decrypt(it.encryptedContent))
              put("sourceType", it.sourceType)
            }
          )
        }
      },
    )
    root.put(
      "lifeItems",
      JSONArray().apply {
        life.forEach {
          put(
            JSONObject().apply {
              put("id", it.id)
              put("type", it.itemType)
              put("title", it.title)
              put("status", it.status)
              put("amount", it.amount)
              put("currency", it.currency)
            }
          )
        }
      },
    )
    root.put("indexedFilesCount", files.size)
    return root.toString(2)
  }

  fun clearUsageAndTempLogs() {
    viewModelScope.launch { container.database.usageLogDao().clearAll() }
  }

  companion object {
    fun factory(container: NovaContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer { WorkspaceViewModel(container) }
    }
  }
}
