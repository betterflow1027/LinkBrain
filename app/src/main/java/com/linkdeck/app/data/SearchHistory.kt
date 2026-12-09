package com.linkdeck.app.data

import android.content.Context

/** 최근 검색어(최대 5개)를 SharedPreferences 에 보관한다. */
class SearchHistory(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): List<String> = prefs.getString(KEY, "")
        .orEmpty()
        .split(SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(MAX)

    fun push(query: String): List<String> {
        val value = query.trim().replace(Regex("\\s+"), " ")
        if (value.length < 2) return load()
        val next = (listOf(value) + load().filter { it != value }).take(MAX)
        prefs.edit().putString(KEY, next.joinToString(SEPARATOR)).apply()
        return next
    }

    fun remove(query: String): List<String> {
        val next = load().filter { it != query }
        prefs.edit().putString(KEY, next.joinToString(SEPARATOR)).apply()
        return next
    }

    fun clear(): List<String> {
        prefs.edit().remove(KEY).apply()
        return emptyList()
    }

    companion object {
        private const val PREFS = "linkdeck_search"
        private const val KEY = "recent"
        private const val SEPARATOR = "\u0001"
        private const val MAX = 5
    }
}
