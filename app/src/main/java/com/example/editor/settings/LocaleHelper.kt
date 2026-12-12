package com.example.editor.settings

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Utility to manage dynamic application locales, RTL layout direction,
 * and language persistence across system configurations.
 */
object LocaleHelper {

    fun isSystemArabic(context: Context? = null): Boolean {
        try {
            val sysLocales = Resources.getSystem().configuration.locales
            for (i in 0 until sysLocales.size()) {
                val lang = sysLocales[i]?.language?.lowercase() ?: ""
                if (lang == "ar" || lang.startsWith("ar")) return true
            }
        } catch (_: Exception) {}

        try {
            if (context != null) {
                val appLocales = context.resources.configuration.locales
                for (i in 0 until appLocales.size()) {
                    val lang = appLocales[i]?.language?.lowercase() ?: ""
                    if (lang == "ar" || lang.startsWith("ar")) return true
                }
            }
        } catch (_: Exception) {}

        val defaultLang = Locale.getDefault().language.lowercase()
        return defaultLang == "ar" || defaultLang.startsWith("ar")
    }

    fun applyLocale(context: Context, languageCode: String) {
        try {
            val normalizedCode = languageCode.lowercase()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val localeManager = context.getSystemService(LocaleManager::class.java)
                val targetList = if (normalizedCode == "system") {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(normalizedCode)
                }
                if (localeManager != null && localeManager.applicationLocales != targetList) {
                    localeManager.applicationLocales = targetList
                }
            }

            val localeListCompat = if (normalizedCode == "system") {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(normalizedCode)
            }
            if (AppCompatDelegate.getApplicationLocales() != localeListCompat) {
                AppCompatDelegate.setApplicationLocales(localeListCompat)
            }

            val targetLocale = when (normalizedCode) {
                "ar" -> Locale("ar")
                "en" -> Locale("en")
                else -> if (isSystemArabic(context)) Locale("ar") else Locale("en")
            }
            if (Locale.getDefault().language != targetLocale.language) {
                Locale.setDefault(targetLocale)
            }

            val currentConfig = context.resources.configuration
            val currentLang = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                currentConfig.locales.get(0)?.language
            } else {
                @Suppress("DEPRECATION")
                currentConfig.locale?.language
            }
            if (currentLang != targetLocale.language) {
                val config = Configuration(currentConfig)
                config.setLocale(targetLocale)
                config.setLayoutDirection(targetLocale)
                @Suppress("DEPRECATION")
                context.resources.updateConfiguration(config, context.resources.displayMetrics)
            }
        } catch (_: Exception) {
            // Graceful fallback
        }
    }

    fun isRtl(languageCode: String, context: Context? = null): Boolean {
        return when (languageCode.lowercase()) {
            "ar" -> true
            "en" -> false
            else -> isSystemArabic(context)
        }
    }
}
