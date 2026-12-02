package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
  @PrimaryKey val id: String,
  val title: String,
  val agentId: String = "personal_assistant",
  val lastPreview: String = "",
  val isPinned: Boolean = false,
  val messageCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "chat_messages",
  foreignKeys = [
    ForeignKey(
      entity = ConversationEntity::class,
      parentColumns = ["id"],
      childColumns = ["threadId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("threadId")],
)
data class ChatMessageEntity(
  @PrimaryKey val id: String,
  val threadId: String,
  val role: String, // "user" | "assistant" | "system"
  val content: String,
  val engineName: String = "",
  val modelId: String = "",
  val attachmentName: String? = null,
  val attachmentType: String? = null,
  val status: String = "DONE", // "STREAMING" | "DONE" | "ERROR"
  val errorCode: Int? = null,
  val latencyMs: Long = 0L,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "memories",
  indices = [Index("category"), Index("createdAt")],
)
data class MemoryEntity(
  @PrimaryKey val id: String,
  val category: String,
  val title: String,
  val encryptedContent: String,
  val sourceType: String, // "manual" | "voice" | "chat" | "file"
  val sourceRef: String = "",
  val tagsCsv: String = "",
  val embeddingJson: String = "",
  val isEncrypted: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "indexed_files",
  indices = [Index("fileType"), Index("indexedAt")],
)
data class IndexedFileEntity(
  @PrimaryKey val id: String,
  val displayName: String,
  val mimeType: String,
  val fileType: String, // PDF, TXT, DOCX, CSV, XLSX, IMAGE, AUDIO
  val localUri: String,
  val sizeBytes: Long,
  val extractedText: String,
  val tablesJson: String = "",
  val summary: String = "",
  val categoryLabel: String = "General",
  val indexedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "life_items",
  indices = [Index("itemType"), Index("status"), Index("dueAtMillis")],
)
data class LifeItemEntity(
  @PrimaryKey val id: String,
  val itemType: String, // TASK, REMINDER, EVENT, GOAL, HABIT, NOTE, EXPENSE
  val title: String,
  val details: String = "",
  val status: String = "ACTIVE", // ACTIVE, COMPLETED, ARCHIVED
  val category: String = "General",
  val amount: Double? = null,
  val currency: String = "EUR",
  val dueAtMillis: Long? = null,
  val streakCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_models")
data class LocalModelEntity(
  @PrimaryKey val id: String,
  val name: String,
  val family: String, // Qwen, Gemma, Llama, MiniLM
  val categoryCode: String, // A..F
  val quantization: String, // Q4_K_M, F16
  val architecture: String, // llama / qwen2 / gemma2 / bert
  val license: String,
  val supportedLanguages: String,
  val downloadUrl: String,
  val expectedSha256: String,
  val downloadSizeBytes: Long,
  val estimatedRamMb: Int,
  val localPath: String? = null,
  val status: String = "NOT_INSTALLED",
  val downloadProgress: Float = 0f,
  val lastBenchmarkTps: Float? = null,
  val isCompatibleWithLlamaCpp: Boolean = true,
)

@Entity(tableName = "agent_runs")
data class AgentRunEntity(
  @PrimaryKey val id: String,
  val agentId: String,
  val goalPrompt: String,
  val stepsJson: String,
  val status: String, // PENDING_APPROVAL, RUNNING, COMPLETED, CANCELLED
  val outputSummary: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "usage_logs")
data class UsageLogEntity(
  @PrimaryKey val id: String,
  val engineName: String,
  val modelId: String,
  val httpStatus: Int? = null,
  val latencyMs: Long = 0L,
  val success: Boolean = true,
  val errorType: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)
