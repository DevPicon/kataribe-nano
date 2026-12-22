package dev.picon.mobile.ondevice.kataribenano.settings

import android.content.Context
import java.util.Locale

actual object PlatformAppLanguageStore : AppLanguageStore {
    private const val PREFERENCES_NAME = "kataribe_settings"
    private const val LANGUAGE_KEY = "app_language"
    private var preferences: android.content.SharedPreferences? = null

    override fun readSelection(): AppLanguageSelection =
        AppLanguageSelection.fromPersistedValue(preferences?.getString(LANGUAGE_KEY, null))

    override fun writeSelection(selection: AppLanguageSelection) {
        preferences?.edit()?.putString(LANGUAGE_KEY, selection.persistedValue)?.apply()
    }

    fun init(context: Context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
}

actual fun platformSystemLanguageTag(): String = Locale.getDefault().toLanguageTag()
