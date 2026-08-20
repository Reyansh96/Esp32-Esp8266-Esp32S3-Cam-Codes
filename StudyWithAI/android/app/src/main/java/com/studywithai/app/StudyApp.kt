package com.studywithai.app

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // PDFBox ships its font metrics as Android assets and needs this before any load().
        PDFBoxResourceLoader.init(this)

        // Warm the library so the first frame isn't an empty list that then pops in.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            container.chapters.load()
        }
    }
}
