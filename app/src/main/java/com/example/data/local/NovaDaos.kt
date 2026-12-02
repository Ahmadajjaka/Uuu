package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
  @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
  fun observeAll(): Flow<List<ConversationEntity>>

  @Query(
    "SELECT * FROM conversations WHERE title LIKE '%' || :query || '%' OR lastPreview LIKE '%' || :query || '%' ORDER BY updatedAt DESC"
  )
  fun search(query: String): Flow<List<ConversationEntity>>

  @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): ConversationEntity?

  @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
  suspend fun getAllOnce(): List<ConversationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(conversation: ConversationEntity)

  @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
  suspend fun rename(id: String, title: String, updatedAt: Long)

  @Query("DELETE FROM conversations WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM conversations")
  suspend fun deleteAll()
}

@Dao
interface ChatMessageDao {
  @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC")
  fun observeForThread(threadId: String): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC")
  suspend fun getForThread(threadId: String): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(message: ChatMessageEntity)

  @Query("DELETE FROM chat_messages WHERE id = :messageId")
  suspend fun deleteById(messageId: String)
}

@Dao
interface MemoryDao {
  @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<MemoryEntity>>

  @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
  suspend fun getAllOnce(): List<MemoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(memory: MemoryEntity)

  @Query("DELETE FROM memories WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM memories")
  suspend fun deleteAll()
}

@Dao
interface IndexedFileDao {
  @Query("SELECT * FROM indexed_files ORDER BY indexedAt DESC")
  fun observeAll(): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files ORDER BY indexedAt DESC")
  suspend fun getAllOnce(): List<IndexedFileEntity>

  @Query("SELECT * FROM indexed_files WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): IndexedFileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(file: IndexedFileEntity)

  @Query("DELETE FROM indexed_files WHERE id = :id")
  suspend fun deleteById(id: String)
}

@Dao
interface LifeItemDao {
  @Query("SELECT * FROM life_items ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<LifeItemEntity>>

  @Query("SELECT * FROM life_items ORDER BY createdAt DESC")
  suspend fun getAllOnce(): List<LifeItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: LifeItemEntity)

  @Query("UPDATE life_items SET status = :status, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateStatus(id: String, status: String, updatedAt: Long)

  @Query("DELETE FROM life_items WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM life_items")
  suspend fun deleteAll()
}

@Dao
interface LocalModelDao {
  @Query("SELECT * FROM local_models ORDER BY categoryCode ASC, downloadSizeBytes ASC")
  fun observeAll(): Flow<List<LocalModelEntity>>

  @Query("SELECT * FROM local_models ORDER BY categoryCode ASC")
  suspend fun getAllOnce(): List<LocalModelEntity>

  @Query("SELECT * FROM local_models WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): LocalModelEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(model: LocalModelEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(models: List<LocalModelEntity>)

  @Query("DELETE FROM local_models WHERE id = :id")
  suspend fun deleteById(id: String)
}

@Dao
interface AgentRunDao {
  @Query("SELECT * FROM agent_runs ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<AgentRunEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(run: AgentRunEntity)
}

@Dao
interface UsageLogDao {
  @Query("SELECT * FROM usage_logs ORDER BY createdAt DESC LIMIT 100")
  fun observeRecent(): Flow<List<UsageLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(log: UsageLogEntity)

  @Query("DELETE FROM usage_logs")
  suspend fun clearAll()
}
