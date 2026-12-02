package com.example.core.di

import android.content.Context
import com.example.data.cloud.NumesCloudClient
import com.example.data.files.DocumentExtractor
import com.example.data.local.NovaDatabase
import com.example.data.local.NovaPreferences
import com.example.data.localai.LocalModelManager
import com.example.data.sync.NovaSyncRepository
import com.example.data.voice.VoiceAssistantManager
import com.example.domain.router.SmartRouterEngine

class NovaContainer(context: Context) {
  val appContext: Context = context.applicationContext

  val database: NovaDatabase by lazy { NovaDatabase.getInstance(appContext) }
  val preferences: NovaPreferences by lazy { NovaPreferences(appContext) }
  val cloudClient: NumesCloudClient by lazy { NumesCloudClient() }
  val localModelManager: LocalModelManager by lazy {
    LocalModelManager(appContext, database.localModelDao())
  }
  val documentExtractor: DocumentExtractor by lazy { DocumentExtractor(appContext) }
  val voiceManager: VoiceAssistantManager by lazy { VoiceAssistantManager(appContext) }
  val syncRepository: NovaSyncRepository by lazy { NovaSyncRepository(appContext) }

  val routerEngine: SmartRouterEngine by lazy {
    SmartRouterEngine(
      context = appContext,
      numesCloudClient = cloudClient,
      localModelManager = localModelManager,
      memoryDao = database.memoryDao(),
      lifeItemDao = database.lifeItemDao(),
      usageLogDao = database.usageLogDao(),
    )
  }
}
