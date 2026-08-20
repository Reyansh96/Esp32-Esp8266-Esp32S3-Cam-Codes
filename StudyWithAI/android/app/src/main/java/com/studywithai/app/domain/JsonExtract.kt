package com.studywithai.app.domain

/**
 * Models are told to answer with bare JSON. They mostly do — and then sometimes wrap
 * it in ```json fences, prefix it with "Sure! Here's the quiz:", or trail off
 * mid-array when they hit the token limit.
 *
 * This is the one place that copes with all of that, so every generator can just
 * decode the string it gets back.
 */
object JsonExtract {

    class MalformedJsonException(val raw: String) :
        Exception("The model didn't return usable JSON. Try again, or switch model in Settings.")

    /**
     * Pulls the first complete JSON object or array out of [raw].
     * Balances braces while ignoring anything inside string literals, then closes
     * any structure the model left open.
     */
    fun extract(raw: String): String {
        val text = stripFences(raw).trim()
        if (text.isEmpty()) throw MalformedJsonException(raw)

        val start = text.indexOfFirst { it == '{' || it == '[' }
        if (start < 0) throw MalformedJsonException(raw)

        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        var end = -1

        for (i in start until text.length) {
            val c = text[i]
            when {
                escaped -> escaped = false
                c == '\\' && inString -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' || c == '[' -> stack.addLast(c)
                c == '}' || c == ']' -> {
                    if (stack.isNotEmpty()) stack.removeLast()
                    if (stack.isEmpty()) { end = i; break }
                }
            }
        }

        if (end >= 0) return text.substring(start, end + 1)

        // Truncated output: salvage it by trimming the dangling fragment and closing up.
        return repairTruncated(text.substring(start), stack, inString)
            ?: throw MalformedJsonException(raw)
    }

    /**
     * Closes an unfinished JSON document: drop the partial trailing value, drop a
     * trailing comma, then emit the closers still on the stack, innermost first.
     */
    private fun repairTruncated(fragment: String, stack: ArrayDeque<Char>, inString: Boolean): String? {
        if (stack.isEmpty()) return null

        var body = fragment
        if (inString) {
            // Cut back to the character before the unterminated string opened.
            val lastQuote = body.lastIndexOf('"')
            if (lastQuote <= 0) return null
            body = body.substring(0, lastQuote)
        }
        // Drop a half-written key/element, e.g. `..., {"stem": "x"}, {"ste`
        val lastComplete = body.indexOfLast { it == '}' || it == ']' || it == '"' }
        if (lastComplete < 0) return null
        body = body.substring(0, lastComplete + 1).trimEnd().trimEnd(',')

        // Recount what is still open after the trim.
        val closers = StringBuilder()
        val open = ArrayDeque<Char>()
        var str = false
        var esc = false
        for (c in body) {
            when {
                esc -> esc = false
                c == '\\' && str -> esc = true
                c == '"' -> str = !str
                str -> Unit
                c == '{' || c == '[' -> open.addLast(c)
                c == '}' || c == ']' -> if (open.isNotEmpty()) open.removeLast()
            }
        }
        while (open.isNotEmpty()) {
            closers.append(if (open.removeLast() == '{') '}' else ']')
        }
        val repaired = body + closers
        return repaired.takeIf { it.length > 2 }
    }

    private fun stripFences(raw: String): String {
        val fence = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)```")
        val match = fence.find(raw)
        return match?.groupValues?.get(1) ?: raw
    }
}
