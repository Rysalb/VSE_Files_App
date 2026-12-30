package com.vse.files.data

import android.content.Context

/**
 * Lightweight SharedPreferences store for per-PDF page bookmarks and reading-mode prefs.
 */
object BookmarksStore {
    private const val PREFS = "vse_reader_prefs"
    private const val KEY_PREFIX = "bm_"
    private const val KEY_MODE = "reader_color_mode"
    private const val KEY_HORIZ = "reader_horiz_paging"

    private fun keyFor(docId: String): String = KEY_PREFIX + docId.hashCode().toUInt().toString(16)

    fun getBookmarks(context: Context, docKey: String): Set<Int> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(keyFor(docKey), "").orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split(',').mapNotNull { it.toIntOrNull() }.toSortedSet()
    }

    fun toggleBookmark(context: Context, docKey: String, pageIndex: Int): Set<Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cur = getBookmarks(context, docKey).toMutableSet()
        if (!cur.add(pageIndex)) cur.remove(pageIndex)
        val sorted = cur.toSortedSet()
        prefs.edit().putString(keyFor(docKey), sorted.joinToString(",")).apply()
        return sorted
    }

    fun getColorMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_MODE, 0)

    fun setColorMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_MODE, mode.coerceIn(0, 4)).apply()
    }

    fun isHorizontalPaging(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HORIZ, false)

    fun setHorizontalPaging(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_HORIZ, enabled).apply()
    }
}
