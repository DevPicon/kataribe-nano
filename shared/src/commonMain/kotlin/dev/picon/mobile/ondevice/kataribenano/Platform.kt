package dev.picon.mobile.ondevice.kataribenano

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform