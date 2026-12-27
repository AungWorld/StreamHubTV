package com.streamhub.tv

import android.content.Context

/** Small SharedPreferences wrapper for playback positions. */
object Prefs {

    private const val FILE = "streamhub_prefs"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun resumeMs(context: Context, key: String): Long =
        prefs(context).getLong("resume_$key", 0L)

    fun saveResume(context: Context, key: String, positionMs: Long) {
        if (key.isEmpty() || positionMs <= 0L) return
        prefs(context).edit().putLong("resume_$key", positionMs).apply()
    }

    fun clearResume(context: Context, key: String) {
        prefs(context).edit().remove("resume_$key").apply()
    }
}
