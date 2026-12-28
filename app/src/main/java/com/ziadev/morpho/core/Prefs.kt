package com.ziadev.morpho.core

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The three settings that belong to the app rather than to one conversion.
 *
 * Language is applied by wrapping the activity's context, which works from minSdk 24
 * up; Android's own per-app language only exists from API 33, and pulling in AppCompat
 * just for this would add a whole dependency for one preference.
 */
object Prefs {
    private const val FILE = "morpho"
    private const val KEY_LANGUAGE = "language"          // "system" | "en" | "ar"
    private const val KEY_CONTAINER = "default_container"
    private const val KEY_FONT = "default_font"
    private const val KEY_DESTINATION = "destination"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun language(context: Context): String = prefs(context).getString(KEY_LANGUAGE, "system") ?: "system"

    fun setLanguage(context: Context, value: String) =
        prefs(context).edit().putString(KEY_LANGUAGE, value).apply()

    fun defaultContainer(context: Context): String? = prefs(context).getString(KEY_CONTAINER, null)

    fun setDefaultContainer(context: Context, id: String?) =
        prefs(context).edit().apply { if (id == null) remove(KEY_CONTAINER) else putString(KEY_CONTAINER, id) }.apply()

    fun defaultFont(context: Context): String? = prefs(context).getString(KEY_FONT, null)

    fun setDefaultFont(context: Context, family: String?) =
        prefs(context).edit().apply { if (family == null) remove(KEY_FONT) else putString(KEY_FONT, family) }.apply()

    /** The folder results go into, so history can find a saved file after a restart. */
    fun destination(context: Context): String? = prefs(context).getString(KEY_DESTINATION, null)

    fun setDestination(context: Context, uri: String?) =
        prefs(context).edit().apply { if (uri == null) remove(KEY_DESTINATION) else putString(KEY_DESTINATION, uri) }.apply()

    /** The chosen locale, or null when the app should follow the phone. */
    fun locale(context: Context): Locale? = when (language(context)) {
        "en" -> Locale("en")
        "ar" -> Locale("ar")
        else -> null
    }

    fun wrap(base: Context): Context {
        val locale = locale(base) ?: return base
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
