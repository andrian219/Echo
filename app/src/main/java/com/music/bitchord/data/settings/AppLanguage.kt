package com.music.bitchord.data.settings

import android.content.Context

/**
 * Echo's UI language: Indonesian by default, English by choice.
 *
 * The choice lives in our own prefs and is applied by MainActivity's
 * attachBaseContext wrap plus its resources update -- deliberately not
 * AppCompat per-app locales, which stored the choice without applying it
 * on some devices, and not setApplicationLocales in Application.onCreate,
 * which coincided with a launch force-close. Defaulting to "id" here is
 * what keeps Indonesian the language of a fresh install on any system
 * locale.
 */
object AppLanguage {
    private const val PREFS = "bitchord_settings"
    private const val KEY = "app_language"

    @Volatile
    var current: String = "id"
        private set

    fun load(context: Context): String {
        val tag = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "id")
        current = if (tag == "en") "en" else "id"
        return current
    }

    fun save(context: Context, tag: String) {
        current = if (tag == "en") "en" else "id"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, current).apply()
    }

    /** For the few user-visible strings that live outside resources. */
    fun tr(indonesian: String, english: String): String =
        if (current == "en") english else indonesian
}
