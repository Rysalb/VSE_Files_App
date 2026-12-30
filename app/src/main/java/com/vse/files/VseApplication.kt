package com.vse.files

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.vse.files.data.LibraryRepository
import com.vse.files.data.SettingsRepository

class VseApplication : Application() {
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        libraryRepository = LibraryRepository(this)
        settingsRepository = SettingsRepository(this)
    }
}
