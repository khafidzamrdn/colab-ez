package com.colabez.app.core.util

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight zero-key prompt translator (auto/ID -> EN) using the public
 * Google Translate gtx endpoint over HTTPS.
 */
object PromptTranslator {

    private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"

    suspend fun translateToEnglish(text: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext Result.success("")
        runCatching {
            val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            val url = URL("$ENDPOINT?client=gtx&sl=auto&tl=en&dt=t&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "ColabEz/0.1.0")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseTranslateResponse(body)
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Pure-Kotlin parser for the nested JSON array returned by
     * `translate_a/single?client=gtx`: `[[["translated","source",...],...],...]`.
     */
    internal fun parseTranslateResponse(json: String): String {
        val s = json.trim()
        var i = 0
        if (i >= s.length || s[i] != '[') return ""
        i++ // outer [
        while (i < s.length && s[i].isWhitespace()) i++
        if (i >= s.length || s[i] != '[') return ""
        i++ // segments [

        val out = StringBuilder()
        while (i < s.length) {
            while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
            if (i >= s.length || s[i] == ']') break
            if (s[i] != '[') break
            i++ // segment [
            while (i < s.length && s[i].isWhitespace()) i++
            if (i < s.length && s[i] == '"') {
                val (segment, nextIdx) = readJsonString(s, i)
                if (segment.isNotEmpty() && segment != "null") {
                    out.append(segment)
                }
                i = nextIdx
            }
            // skip rest of segment array
            var depth = 1
            while (i < s.length && depth > 0) {
                when (s[i]) {
                    '"' -> i = readJsonString(s, i).second
                    '[' -> {
                        depth++
                        i++
                    }
                    ']' -> {
                        depth--
                        i++
                    }
                    else -> i++
                }
            }
        }
        return out.toString().trim()
    }

    private fun readJsonString(s: String, startQuote: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startQuote + 1
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                when (val esc = s[i + 1]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 5 < s.length) {
                            val hex = s.substring(i + 2, i + 6)
                            hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                            i += 4
                        }
                    }
                    else -> sb.append(esc)
                }
                i += 2
            } else if (ch == '"') {
                return sb.toString() to (i + 1)
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString() to i
    }

    /**
     * Normalizes a Hugging Face URL (e.g. `https://huggingface.co/owner/repo/...`)
     * into `owner/repo` and strips accidentally pasted newlines or extra tokens
     * while leaving local `/content/...` paths intact.
     */
    fun normalizeModelInput(raw: String): String {
        val firstLine = raw.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return ""
        if (firstLine.startsWith("/")) return firstLine
        val firstToken = firstLine.split(Regex("""\s+""")).firstOrNull().orEmpty()
        val hfPrefix = Regex("""^https?://(?:www\.)?huggingface\.co/([^/\s]+)/([^/\s?#]+)""", RegexOption.IGNORE_CASE)
        val match = hfPrefix.find(firstToken)
        if (match != null) {
            return "${match.groupValues[1]}/${match.groupValues[2]}"
        }
        return firstToken
    }
}
