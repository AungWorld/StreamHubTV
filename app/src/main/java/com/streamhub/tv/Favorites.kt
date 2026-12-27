package com.streamhub.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Favourites are stored locally, no account needed. */
object Favorites {

    private const val FILE = "streamhub_favorites"
    private const val KEY = "items"

    fun list(context: Context): List<MediaCard> {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            val out = ArrayList<MediaCard>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val year = o.optString("year").takeIf { it.isNotBlank() && it != "null" }
                out.add(
                    MediaCard(
                        id = id,
                        title = o.optString("title", id),
                        year = year,
                        imageUrl = ArchiveApi.imageUrl(id)
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun contains(context: Context, id: String): Boolean = list(context).any { it.id == id }

    /** Returns true when the card is now a favourite. */
    fun toggle(context: Context, card: MediaCard): Boolean {
        val items = list(context).toMutableList()
        val index = items.indexOfFirst { it.id == card.id }
        val nowFavorite: Boolean
        if (index >= 0) {
            items.removeAt(index)
            nowFavorite = false
        } else {
            items.add(0, MediaCard(card.id, card.title, card.year, ArchiveApi.imageUrl(card.id)))
            nowFavorite = true
        }
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("year", item.year ?: "")
            )
        }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
        return nowFavorite
    }
}
