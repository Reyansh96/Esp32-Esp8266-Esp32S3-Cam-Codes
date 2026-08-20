package com.studywithai.app.domain

import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.Chunk
import com.studywithai.app.data.nim.NimClient
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Picks the slices of the chapter that go into a prompt.
 *
 * A 40-page chapter does not fit in a context window worth paying for, and stuffing
 * it in makes answers worse, not better. So:
 *   - whole-chapter tasks (overview, mind map) get an even spread across the chapter
 *   - question-shaped tasks (tutor chat) get the chunks that actually match the question
 *
 * Matching is cosine similarity over NIM embeddings when they exist, and a
 * TF-IDF-ish keyword score when they don't — so the tutor still works offline-ish,
 * on a chapter that was imported before an embedding model was configured.
 */
class Retriever(private val nim: NimClient) {

    /** Embeds every chunk of a chapter. Batched, because NIM caps inputs per call. */
    suspend fun embedChapter(chapter: Chapter, onProgress: (Int, Int) -> Unit = { _, _ -> }): Chapter {
        if (chapter.chunks.isEmpty()) return chapter
        val embedded = chapter.chunks.toMutableList()
        val total = chapter.chunks.size

        chapter.chunks.chunked(BATCH).forEachIndexed { batchIndex, batch ->
            val vectors = nim.embed(batch.map { it.text }, inputType = "passage")
            batch.forEachIndexed { i, chunk ->
                vectors.getOrNull(i)?.let { embedded[chunk.index] = chunk.copy(embedding = it) }
            }
            onProgress(((batchIndex + 1) * BATCH).coerceAtMost(total), total)
        }
        return chapter.copy(chunks = embedded)
    }

    /** The chunks most relevant to [query], best first. */
    suspend fun retrieve(chapter: Chapter, query: String, topK: Int = 5): List<Chunk> {
        if (chapter.chunks.size <= topK) return chapter.chunks

        val scored = if (chapter.isEmbedded) {
            runCatching {
                val queryVector = nim.embed(listOf(query), inputType = "query").firstOrNull()
                requireNotNull(queryVector)
                chapter.chunks.map { it to cosine(queryVector, it.embedding!!) }
            }.getOrElse { keywordScores(chapter.chunks, query) }
        } else {
            keywordScores(chapter.chunks, query)
        }

        return scored.sortedByDescending { it.second }
            .take(topK)
            .sortedBy { it.first.index }        // restore reading order for the prompt
            .map { it.first }
    }

    /** Formats retrieved chunks with their page numbers so the tutor can cite them. */
    fun asExcerpts(chunks: List<Chunk>): String =
        chunks.joinToString("\n\n") { "[page ${it.page}]\n${it.text}" }

    /**
     * An even sample across the whole chapter, capped at [budgetChars].
     * Always keeps the opening (where chapters state their aims) and the closing
     * (where they summarise), then spreads the remaining budget over the middle.
     */
    fun evenSpread(chapter: Chapter, budgetChars: Int = DEFAULT_BUDGET): String {
        val full = chapter.fullText()
        if (full.length <= budgetChars) return full

        val chunks = chapter.chunks
        val perChunk = (budgetChars / chunks.size.coerceAtLeast(1)).coerceAtLeast(300)
        val keep = (budgetChars / perChunk).coerceIn(3, chunks.size)

        val indices = buildSet {
            add(0)
            add(chunks.lastIndex)
            val step = (chunks.size - 1).toDouble() / (keep - 1).coerceAtLeast(1)
            for (i in 0 until keep) add((i * step).toInt().coerceIn(0, chunks.lastIndex))
        }.sorted()

        return indices.joinToString("\n\n[…]\n\n") { i ->
            chunks[i].text.take(perChunk)
        }.take(budgetChars)
    }

    // ------------------------------------------------------------ scoring

    private fun cosine(a: List<Float>, b: List<Float>): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    /**
     * Fallback ranking: term overlap weighted by inverse document frequency, so
     * "photosynthesis" counts for far more than "the".
     */
    private fun keywordScores(chunks: List<Chunk>, query: String): List<Pair<Chunk, Double>> {
        val terms = tokenize(query).filterNot { it in STOP_WORDS }.toSet()
        if (terms.isEmpty()) return chunks.map { it to 0.0 }

        val docTokens = chunks.map { tokenize(it.text) }
        val docFreq = terms.associateWith { term ->
            docTokens.count { tokens -> tokens.contains(term) }.coerceAtLeast(1)
        }
        val n = chunks.size.toDouble()

        return chunks.mapIndexed { i, chunk ->
            val tokens = docTokens[i]
            val length = tokens.size.coerceAtLeast(1).toDouble()
            val score = terms.sumOf { term ->
                val tf = tokens.count { it == term } / length
                tf * ln(1.0 + n / docFreq.getValue(term))
            }
            chunk to score
        }
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }

    private companion object {
        const val BATCH = 24
        const val DEFAULT_BUDGET = 14_000
        val STOP_WORDS = setOf(
            "the", "and", "for", "are", "but", "not", "you", "all", "can", "was", "how",
            "what", "why", "does", "with", "this", "that", "from", "have", "has", "its",
            "into", "your", "about", "which", "when", "where", "explain", "tell"
        )
    }
}
