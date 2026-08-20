package com.studywithai.app

import android.content.Context
import com.studywithai.app.data.nim.NimClient
import com.studywithai.app.data.pdf.PdfImporter
import com.studywithai.app.data.repo.ChapterRepository
import com.studywithai.app.data.settings.SettingsRepository
import com.studywithai.app.domain.Retriever
import com.studywithai.app.domain.StudyAiService
import kotlinx.serialization.json.Json

/**
 * The whole dependency graph, by hand.
 *
 * It is small enough that a DI framework would cost more (build time, annotation
 * processing, indirection) than it saves. Everything is lazy, so importing a PDF
 * doesn't pay for the HTTP stack and vice versa.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true    // models add keys we never asked for
        isLenient = true
        encodeDefaults = true       // NIM needs every request field spelled out
        explicitNulls = false
        coerceInputValues = true    // a null where a String was promised becomes ""
    }

    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }

    val chapters: ChapterRepository by lazy { ChapterRepository(appContext, json) }

    val pdfImporter: PdfImporter by lazy { PdfImporter(appContext) }

    val nim: NimClient by lazy { NimClient(settings, json) }

    val retriever: Retriever by lazy { Retriever(nim) }

    val ai: StudyAiService by lazy { StudyAiService(nim, retriever, json) }
}
