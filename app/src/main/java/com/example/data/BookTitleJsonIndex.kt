package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

data class BookIndexEntry(
    val id: String,
    val title: String,
    val author: String,
    val normalizedTitle: String,
    val normalizedAuthor: String
)

object BookTitleJsonIndex {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizeVietnamese(input: String): String {
        val replacedD = input
            .replace('đ', 'd')
            .replace('Đ', 'D')
        val decomposed = Normalizer.normalize(replacedD, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    fun fromBooks(books: List<BookEntity>): List<BookIndexEntry> =
        books.map { book ->
            BookIndexEntry(
                id = book.id,
                title = book.title,
                author = book.author,
                normalizedTitle = normalizeVietnamese(book.title),
                normalizedAuthor = normalizeVietnamese(book.author)
            )
        }

    fun toJson(entries: List<BookIndexEntry>): String {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("title", entry.title)
            obj.put("author", entry.author)
            obj.put("normalizedTitle", entry.normalizedTitle)
            obj.put("normalizedAuthor", entry.normalizedAuthor)
            array.put(obj)
        }
        return array.toString()
    }

    fun parseJson(json: String): List<BookIndexEntry> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    val author = obj.optString("author")
                    if (id.isEmpty()) continue
                    val normTitle = obj.optString("normalizedTitle")
                        .ifEmpty { normalizeVietnamese(title) }
                    val normAuthor = obj.optString("normalizedAuthor")
                        .ifEmpty { normalizeVietnamese(author) }
                    add(
                        BookIndexEntry(
                            id = id,
                            title = title,
                            author = author,
                            normalizedTitle = normTitle,
                            normalizedAuthor = normAuthor
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Pure-JVM friendly JSON serialization (does not require org.json stub when running unit tests).
     */
    fun toSafeJson(entries: List<BookIndexEntry>): String = buildString {
        append('[')
        entries.forEachIndexed { index, e ->
            if (index > 0) append(',')
            append('{')
            append("\"id\":\"").append(escapeJson(e.id)).append("\",")
            append("\"title\":\"").append(escapeJson(e.title)).append("\",")
            append("\"author\":\"").append(escapeJson(e.author)).append("\",")
            append("\"normalizedTitle\":\"").append(escapeJson(e.normalizedTitle)).append("\",")
            append("\"normalizedAuthor\":\"").append(escapeJson(e.normalizedAuthor)).append("\"")
            append('}')
        }
        append(']')
    }

    fun parseSafeJson(json: String): List<BookIndexEntry> {
        val trimmed = json.trim()
        if (!trimmed.startsWith('[') || !trimmed.endsWith(']')) return emptyList()
        val result = mutableListOf<BookIndexEntry>()
        var i = 1
        while (i < trimmed.length) {
            while (i < trimmed.length && (trimmed[i].isWhitespace() || trimmed[i] == ',')) i++
            if (i >= trimmed.length || trimmed[i] == ']') break
            if (trimmed[i] != '{') break
            val map = mutableMapOf<String, String>()
            i++ // skip '{'
            while (i < trimmed.length) {
                while (i < trimmed.length && (trimmed[i].isWhitespace() || trimmed[i] == ',')) i++
                if (i >= trimmed.length || trimmed[i] == '}') {
                    i++
                    break
                }
                val (key, nextIdxAfterKey) = readJsonString(trimmed, i) ?: return result
                i = nextIdxAfterKey
                while (i < trimmed.length && (trimmed[i].isWhitespace() || trimmed[i] == ':')) i++
                val (value, nextIdxAfterVal) = readJsonString(trimmed, i) ?: return result
                i = nextIdxAfterVal
                map[key] = value
            }
            val id = map["id"].orEmpty()
            val title = map["title"].orEmpty()
            val author = map["author"].orEmpty()
            if (id.isNotEmpty()) {
                result.add(
                    BookIndexEntry(
                        id = id,
                        title = title,
                        author = author,
                        normalizedTitle = map["normalizedTitle"].orEmpty()
                            .ifEmpty { normalizeVietnamese(title) },
                        normalizedAuthor = map["normalizedAuthor"].orEmpty()
                            .ifEmpty { normalizeVietnamese(author) }
                    )
                )
            }
        }
        return result
    }

    fun filterMatchingIds(entries: List<BookIndexEntry>, rawQuery: String): Set<String> {
        val query = normalizeVietnamese(rawQuery)
        if (query.isBlank()) return entries.map { it.id }.toSet()
        return entries.filter {
            it.normalizedTitle.contains(query) || it.normalizedAuthor.contains(query)
        }.map { it.id }.toSet()
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private fun readJsonString(src: String, start: Int): Pair<String, Int>? {
        if (start >= src.length || src[start] != '"') return null
        val sb = StringBuilder()
        var i = start + 1
        while (i < src.length) {
            val c = src[i]
            if (c == '\\' && i + 1 < src.length) {
                val next = src[i + 1]
                when (next) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    else -> sb.append(next)
                }
                i += 2
            } else if (c == '"') {
                return sb.toString() to (i + 1)
            } else {
                sb.append(c)
                i++
            }
        }
        return null
    }
}
