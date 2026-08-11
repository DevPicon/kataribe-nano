package dev.picon.mobile.ondevice.kataribenano.settings

import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults

actual object PlatformAppLanguageStore : AppLanguageStore {
    private const val LANGUAGE_KEY = "app_language"
    private val defaults: NSUserDefaults
        get() = NSUserDefaults.standardUserDefaults

    override fun readSelection(): AppLanguageSelection =
        AppLanguageSelection.fromPersistedValue(defaults.stringForKey(LANGUAGE_KEY))

    override fun writeSelection(selection: AppLanguageSelection) {
        defaults.setObject(selection.persistedValue, forKey = LANGUAGE_KEY)
    }
}

actual fun platformSystemLanguageTag(): String = NSLocale.currentLocale.languageCode ?: "en"
