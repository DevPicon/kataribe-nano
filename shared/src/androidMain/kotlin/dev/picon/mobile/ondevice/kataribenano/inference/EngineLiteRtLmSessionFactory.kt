package dev.picon.mobile.ondevice.kataribenano.inference

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import java.io.File

internal class EngineLiteRtLmSessionFactory(
    private val cacheDir: File,
) : LiteRtLmSessionFactory {
    override fun create(
        modelPath: String,
        modelDescriptor: LocalModelDescriptor,
    ): LiteRtLmSession {
        val engineConfig = EngineConfig(
            modelPath = modelPath,
            backend = Backend.CPU(),
            cacheDir = cacheDir.absolutePath,
        )
        return EngineLiteRtLmSession(engineConfig)
    }
}

private class EngineLiteRtLmSession(
    engineConfig: EngineConfig,
) : LiteRtLmSession {
    private val engine = Engine(engineConfig)

    override fun initialize() {
        engine.initialize()
    }

    override fun generate(prompt: String): String {
        return engine.createConversation().use { conversation ->
            conversation.sendMessage(prompt).toString().trim()
        }
    }

    override fun close() {
        engine.close()
    }
}
