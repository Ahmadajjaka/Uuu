package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ConversationEntity::class,
    ChatMessageEntity::class,
    MemoryEntity::class,
    IndexedFileEntity::class,
    LifeItemEntity::class,
    LocalModelEntity::class,
    AgentRunEntity::class,
    UsageLogEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class NovaDatabase : RoomDatabase() {
  abstract fun conversationDao(): ConversationDao
  abstract fun chatMessageDao(): ChatMessageDao
  abstract fun memoryDao(): MemoryDao
  abstract fun indexedFileDao(): IndexedFileDao
  abstract fun lifeItemDao(): LifeItemDao
  abstract fun localModelDao(): LocalModelDao
  abstract fun agentRunDao(): AgentRunDao
  abstract fun usageLogDao(): UsageLogDao

  companion object {
    @Volatile private var INSTANCE: NovaDatabase? = null

    fun getInstance(context: Context): NovaDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                NovaDatabase::class.java,
                "nova_ai_core.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
