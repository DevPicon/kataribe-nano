package dev.picon.mobile.ondevice.kataribenano.settings

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.CoreFoundation.CFLocaleCopyCurrent
import platform.CoreFoundation.CFLocaleGetIdentifier
import platform.CoreFoundation.CFStringGetCStringPtr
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

@OptIn(ExperimentalForeignApi::class)
actual fun platformSystemLanguageTag(): String =
    CFStringGetCStringPtr(CFLocaleGetIdentifier(CFLocaleCopyCurrent()), 0x08000100u)
        ?.toKString()
        ?.substringBefore('-')
        ?: "en"
