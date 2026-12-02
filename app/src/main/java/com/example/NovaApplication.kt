package com.example

import android.app.Application
import com.example.core.di.NovaContainer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class NovaApplication : Application() {
  lateinit var container: NovaContainer
    private set

  override fun onCreate() {
    super.onCreate()
    PDFBoxResourceLoader.init(applicationContext)
    container = NovaContainer(applicationContext)
  }
}
