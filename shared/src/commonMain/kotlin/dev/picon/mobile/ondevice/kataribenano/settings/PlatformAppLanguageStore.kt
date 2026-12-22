package dev.picon.mobile.ondevice.kataribenano.settings

interface AppLanguageStore {
    fun readSelection(): AppLanguageSelection

    fun writeSelection(selection: AppLanguageSelection)
}

expect object PlatformAppLanguageStore : AppLanguageStore

expect fun platformSystemLanguageTag(): String
