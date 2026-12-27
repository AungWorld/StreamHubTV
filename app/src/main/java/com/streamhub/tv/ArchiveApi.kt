package com.streamhub.tv

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Thin client for Internet Archive's public search and metadata APIs.
 * Only public-domain / freely available items are requested (feature_films
 * and classic_tv collections, or a title search across movies).
 */
object ArchiveApi {

    private const val BASE = "https://archive.org"
    private const val USER_AGENT = "StreamHubTV/1.0 (Android TV)"

    data class SearchResult(val items: List<MediaCard>, val total: Long)

    data class VideoFile(val name: String, val size: Long)

    data class Details(
        val id: String,
        val title: String,
        val year: String?,
        val description: String,
        val videos: List<VideoFile>,
        val subtitles: List<String>
    ) {
        fun subtitleFor(videoName: String): String? {
            if (subtitles.isEmpty()) return null
            val base = videoName.substringBeforeLast('.').lowercase()
            return subtitles.firstOrNull { candidate ->
                val subBase = candidate.substringAfterLast('/').substringBeforeLast('.').lowercase()
                subBase == base || subBase.startsWith(base) || base.startsWith(subBase)
            } ?: subtitles.firstOrNull()
        }
    }

    fun imageUrl(id: String): String = "$BASE/services/img/$id"

    fun streamUrl(id: String, fileName: String): String =
        "$BASE/download/$id/" + Uri.encode(fileName, "/")

    fun search(collection: String?, query: String?, page: Int, rows: Int = 40): SearchResult {
        val q = buildString {
            append("mediatype:movies")
            // Keep only items that actually contain an MP4/H.264 file, so every
            // card the user opens has something to play.
            append(" AND format:(MPEG4 OR h.264)")
            if (!collection.isNullOrBlank()) {
                append(" AND collection:\"").append(collection).append('"')
            }
            if (!query.isNullOrBlank()) {
                val words = query.lowercase()
                    .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                    .split(Regex("\\s+"))
                    .filter { it.length > 1 }
                    .take(6)
                if (words.isNotEmpty()) {
                    append(" AND (")
                    words.forEachIndexed { index, word ->
                        if (index > 0) append(" AND ")
                        append("title:(").append(word).append(')')
                    }
                    append(')')
                }
            }
        }

        val url = buildString {
            append(BASE).append("/advancedsearch.php?q=").append(encode(q))
            for (field in listOf("identifier", "title", "year", "downloads")) {
                append("&fl[]=").append(field)
            }
            append("&rows=").append(rows)
            append("&page=").append(page)
            append("&output=json")
            append("&sort[]=").append(encode("downloads desc"))
        }

        val root = JSONObject(get(url))
        val response = root.optJSONObject("response") ?: return SearchResult(emptyList(), 0)
        val total = response.optLong("numFound", 0)
        val docs = response.optJSONArray("docs") ?: return SearchResult(emptyList(), total)

        val items = ArrayList<MediaCard>(docs.length())
        for (i in 0 until docs.length()) {
            val obj = docs.optJSONObject(i) ?: continue
            val id = obj.optString("identifier").trim()
            if (id.isEmpty()) continue
            val title = clean(obj.optString("title")).ifBlank { id }
            val year = yearOf(obj.opt("year"))
            items.add(
                MediaCard(
                    id = id,
                    title = title,
                    year = year,
                    imageUrl = imageUrl(id)
                )
            )
        }
        return SearchResult(items, total)
    }

    fun metadata(id: String): Details {
        val root = JSONObject(get("$BASE/metadata/$id"))
        val meta = root.optJSONObject("metadata") ?: JSONObject()
        val title = clean(meta.optString("title")).ifBlank { id }
        val year = yearOf(meta.opt("year")) ?: yearOf(meta.opt("date"))
        val description = descriptionOf(meta.opt("description"))

        val videos = ArrayList<Pair<String, Long>>()
        val subtitles = ArrayList<String>()
        val files = root.optJSONArray("files")
        if (files != null) {
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val name = file.optString("name").trim()
                if (name.isEmpty()) continue
                val lower = name.lowercase()
                if (lower.startsWith("__") || lower.contains(".thumbs/")) continue

                when {
                    lower.endsWith(".srt") || lower.endsWith(".vtt") ||
                        lower.endsWith(".ass") || lower.endsWith(".ssa") -> subtitles.add(name)

                    lower.endsWith(".mp4") || lower.endsWith(".m4v") ||
                        lower.endsWith(".mkv") || lower.endsWith(".webm") -> {
                        val size = file.optLong("size", 0L)
                        if (size == 0L || size > 1_000_000L) videos.add(name to size)
                    }
                }
            }
        }

        return Details(
            id = id,
            title = title,
            year = year,
            description = description,
            videos = groupVideos(videos),
            subtitles = subtitles.sorted()
        )
    }

    /**
     * Many Archive items contain several encodings of the same film
     * (e.g. his_girl_friday.mp4 and his_girl_friday_512kb.mp4). Keep the
     * largest file per logical title so a film doesn't look like 2 episodes.
     */
    private fun groupVideos(raw: List<Pair<String, Long>>): List<VideoFile> {
        if (raw.isEmpty()) return emptyList()
        val best = LinkedHashMap<String, Pair<String, Long>>()
        for ((name, size) in raw) {
            val key = normalize(name)
            val current = best[key]
            if (current == null || (size > 0 && size > current.second)) {
                best[key] = name to size
            }
        }
        return best.values
            .sortedBy { it.first.lowercase() }
            .map { VideoFile(it.first, it.second) }
    }

    private fun normalize(name: String): String {
        var value = name.substringBeforeLast('.').lowercase()
        value = value.replace(Regex("[._\\- ](512k(b)?|512|hq|hd|sd|ipod|ia|mpeg4|h264)$"), "")
        value = value.replace(Regex("[._\\- ]+"), " ")
        return value.trim()
    }

    private fun yearOf(value: Any?): String? {
        val text = value?.toString()?.trim() ?: return null
        if (text.isBlank() || text == "null") return null
        return text.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) } ?: text
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/json")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code from archive.org")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun clean(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var text = raw
        text = text.replace(Regex("(?i)<br\\s*/?>"), " ")
        text = text.replace(Regex("<[^>]+>"), " ")
        text = decodeEntities(text)
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun descriptionOf(value: Any?): String {
        val raw = when (value) {
            is JSONArray -> (0 until value.length())
                .joinToString("\n\n") { cleanBlock(value.optString(it)) }

            is String -> cleanBlock(value)
            null -> ""
            else -> cleanBlock(value.toString())
        }
        return raw.take(1800).trim()
    }

    private fun cleanBlock(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw
        text = text.replace(Regex("(?i)<br\\s*/?>"), "\n")
        text = text.replace(Regex("(?i)</p\\s*>"), "\n\n")
        text = text.replace(Regex("<[^>]+>"), "")
        text = decodeEntities(text)
        text = text.replace(Regex("[ \\t]+"), " ")
        text = text.replace(Regex("\\n[ \\t]+"), "\n")
        text = text.replace(Regex("\\n{3,}"), "\n\n")
        return text.trim()
    }

    private fun decodeEntities(text: String): String = text
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&ndash;", "–")
        .replace("&mdash;", "—")
        .replace("&rsquo;", "’")
        .replace("&lsquo;", "‘")
        .replace("&hellip;", "…")
}
