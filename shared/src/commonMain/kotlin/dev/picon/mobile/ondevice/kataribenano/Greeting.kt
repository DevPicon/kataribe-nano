package dev.picon.mobile.ondevice.kataribenano

class Greeting {
    private val platform = getPlatform()

    fun greet(): String {
        return sayHello(platform.name)
    }
}