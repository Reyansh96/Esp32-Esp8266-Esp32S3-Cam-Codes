package com.studywithai.app.data.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.Chunk
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.coroutineContext

/**
 * Turns the PDF the student picked into a [Chapter]: page text, cleaned, then split
 * into overlapping chunks that are small enough to put in a prompt and big enough
 * to still make sense on their own.
 */
class PdfImporter(private val context: Context) {

    /** Progress callback so the import sheet can show real page counts, not a fake bar. */
    fun interface Progress {
        fun onPage(page: Int, total: Int)
    }

    class EmptyPdfException : Exception(
        "No selectable text found in this PDF. It looks like a scan — this version can't read scanned pages."
    )

    suspend fun import(uri: Uri, titleOverride: String? = null, progress: Progress? = null): Chapter =
        withContext(Dispatchers.IO) {
            val displayName = queryDisplayName(uri) ?: "chapter.pdf"

            val pages = context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Could not open the selected file." }
                PDDocument.load(input).use { document ->
                    val stripper = PDFTextStripper().apply { sortByPosition = true }
                    val total = document.numberOfPages
                    (1..total).map { pageNo ->
                        coroutineContext.ensureActive()
                        stripper.startPage = pageNo
                        stripper.endPage = pageNo
                        val text = runCatching { stripper.getText(document) }.getOrDefault("")
                        progress?.onPage(pageNo, total)
                        clean(text)
                    }
                }
            }

            val joined = pages.joinToString(" ").trim()
            if (joined.length < MIN_USABLE_CHARS) throw EmptyPdfException()

            val chunks = chunk(pages)
            Chapter(
                id = UUID.randomUUID().toString(),
                title = titleOverride?.takeIf { it.isNotBlank() } ?: guessTitle(pages, displayName),
                sourceFileName = displayName,
                pageCount = pages.size,
                wordCount = joined.split(Regex("\\s+")).count { it.isNotBlank() },
                importedAt = System.currentTimeMillis(),
                chunks = chunks
            )
        }

    // ------------------------------------------------------------ cleaning

    /**
     * PDF extraction leaves artefacts that waste prompt budget and confuse the model:
     * hyphenated line breaks, hard-wrapped lines mid-sentence, ligatures, and the
     * page furniture that repeats on every page.
     */
    private fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(' ', ' ')
            .replace("ﬁ", "fi").replace("ﬂ", "fl")
            .replace(Regex("-\\n\\s*"), "")            // re-join hyphenated words
            .replace(Regex("(?<![.!?:;\"')\\]])\\n(?![\\n•\\-\\d])"), " ")  // unwrap soft line breaks
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun guessTitle(pages: List<String>, fallbackFile: String): String {
        val firstPage = pages.firstOrNull().orEmpty()
        val candidate = firstPage.lineSequence()
            .map { it.trim() }
            .filter { it.length in 6..90 }
            .filterNot { it.matches(Regex("^[\\d\\s.\\-|]+$")) }   // page numbers, rules
            .firstOrNull()
        return candidate ?: fallbackFile.removeSuffix(".pdf").removeSuffix(".PDF")
            .replace('_', ' ').replace('-', ' ').trim()
    }

    // ------------------------------------------------------------ chunking

    /**
     * Splits on sentence boundaries into ~[TARGET_CHARS] windows with [OVERLAP_CHARS]
     * of carry-over, so a fact that straddles a boundary still appears whole in one chunk.
     * Each chunk remembers the page it started on so the tutor can cite it.
     */
    private fun chunk(pages: List<String>): List<Chunk> {
        val out = mutableListOf<Chunk>()
        val buffer = StringBuilder()
        var bufferStartPage = 1

        fun flush(currentPage: Int) {
            val text = buffer.toString().trim()
            if (text.length >= MIN_CHUNK_CHARS) {
                out += Chunk(index = out.size, page = bufferStartPage, text = text)
            } else if (text.isNotEmpty() && out.isNotEmpty()) {
                // Too small to stand alone — fold the tail into the previous chunk.
                val last = out.removeAt(out.lastIndex)
                out += last.copy(text = last.text + " " + text)
            }
            val carry = text.takeLast(OVERLAP_CHARS).substringAfter(". ", "")
            buffer.setLength(0)
            buffer.append(carry)
            bufferStartPage = currentPage
        }

        pages.forEachIndexed { i, pageText ->
            val pageNo = i + 1
            if (pageText.isBlank()) return@forEachIndexed
            for (sentence in splitSentences(pageText)) {
                if (buffer.length + sentence.length > TARGET_CHARS) flush(pageNo)
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(sentence)
            }
        }
        flush(pages.size)

        // Final flush leaves the overlap carry in the buffer; emit it only if substantial.
        val tail = buffer.toString().trim()
        if (tail.length >= MIN_CHUNK_CHARS && out.none { it.text.endsWith(tail) }) {
            out += Chunk(index = out.size, page = pages.size, text = tail)
        }
        return out
    }

    private fun splitSentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9\"'(])|\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            // A "sentence" longer than a whole chunk is really a table or a formula dump.
            .flatMap { if (it.length <= TARGET_CHARS) listOf(it) else it.chunked(TARGET_CHARS) }

    // ------------------------------------------------------------ misc

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()

    private companion object {
        const val TARGET_CHARS = 1400
        const val OVERLAP_CHARS = 200
        const val MIN_CHUNK_CHARS = 240
        const val MIN_USABLE_CHARS = 400
    }
}
