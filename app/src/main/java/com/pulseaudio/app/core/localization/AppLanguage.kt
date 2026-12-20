package com.pulseaudio.app.core.localization

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.pulseaudio.app.core.AppConstants

/**
 * In-app language choice. Stored outside DataStore so it can be applied synchronously in
 * Application.onCreate before the first Activity is created (important for correct RTL).
 */
enum class AppLanguage(val storageValue: String, val languageTag: String?) {
    SYSTEM("system", null),
    ENGLISH("en", "en"),
    ARABIC("ar", "ar"),
    GERMAN("de", "de");

    companion object {
        fun fromStored(value: String?): AppLanguage =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

class LanguageManager(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(AppConstants.LANGUAGE_PREFS, Context.MODE_PRIVATE)

    fun current(): AppLanguage = AppLanguage.fromStored(prefs.getString(KEY_LANGUAGE, null))

    fun apply(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.storageValue).apply()
        applyLocales(language)
    }

    fun applySaved() {
        applyLocales(current())
    }

    private fun applyLocales(language: AppLanguage) {
        val locales = language.languageTag?.let(LocaleListCompat::forLanguageTags)
            ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(locales)
    }

    private companion object {
        const val KEY_LANGUAGE = "app_language"
    }
}
