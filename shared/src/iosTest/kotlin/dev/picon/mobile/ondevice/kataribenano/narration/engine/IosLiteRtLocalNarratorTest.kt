package dev.picon.mobile.ondevice.kataribenano.narration.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.inference.IosLiteRtRuntime
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSession
import dev.picon.mobile.ondevice.kataribenano.inference.LiteRtLmSessionFactory
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class IosLiteRtLocalNarratorTest {

    @Test
    fun orchestratorHandsPromptToIosNarratorRuntime() {
        val sessionFactory = PromptCapturingSessionFactory()
        val modelsDirectory = createTempModelsDirectory("narrator")
        writeFile("$modelsDirectory/missing-model.litertlm", "abc".encodeToByteArray())
        val runtime = IosLiteRtRuntime(
            modelDescriptor = LocalModelDescriptor(
                id = "ios-narrator-model",
                displayName = "iOS Narrator Model",
                format = ".litertlm",
                localFilename = "missing-model.litertlm",
            ),
            modelsDirectoryPath = modelsDirectory,
            sessionFactory = sessionFactory,
        )
        val narrator = IosLiteRtLocalNarrator(runtime = runtime)
        val output = runBlocking {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = "Rain pushes through the gatehouse.",
            )
        }

        val prompt = assertNotNull(sessionFactory.lastPrompt)
        assertContains(prompt, "## Player Action")
        assertContains(prompt, "Slip past the guard and hug the wall")
        assertContains(output.text, "no confirmed answer")
        assertEquals(
            dev.picon.mobile.ondevice.kataribenano.narration.grounding.NarrativeDelivery.MODEL_PLAN,
            output.diagnostics!!.delivery,
        )
        assertContains(assertNotNull(sessionFactory.lastSchema), "additionalProperties")
        assertEquals(prompt, output.prompt)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun writeFile(path: String, bytes: ByteArray) {
        val handle = fopen(path, "wb") ?: error("Could not open $path for writing")
        try {
            bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), handle)
            }
        } finally {
            fclose(handle)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun createTempModelsDirectory(label: String): String {
        val baseDirectory = "${NSTemporaryDirectory().trimEnd('/')}/kataribe-nano-ios-tests/$label"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = baseDirectory,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return baseDirectory
    }

    private class PromptCapturingSessionFactory : LiteRtLmSessionFactory {
        var lastPrompt: String? = null
        var lastSchema: String? = null

        override fun create(
            modelPath: String,
            modelDescriptor: LocalModelDescriptor,
        ): LiteRtLmSession {
            return object : LiteRtLmSession {
                override fun initialize() = Unit

                override fun generate(
                    prompt: String,
                    responseSchema: String?,
                ): String {
                    lastPrompt = prompt
                    lastSchema = responseSchema
                    return """{"version":1,"tone":"direct","beats":["u0"]}"""
                }

                override fun close() = Unit
            }
        }
    }

    private fun successfulResolution(): SceneResolutionResult =
        SceneResolutionResult(
            scene =
                Scene.create(
                    id = "gate",
                    title = "North Gate",
                    description = "Rain darkens the old stone archway.",
                ),
            action =
                PlayerAction.create(
                    type = ActionType.SNEAK,
                    rawInput = "Slip past the guard and hug the wall",
                    target =
                        ActionTarget(
                            type = ActionTargetType.NPC,
                            id = "guard",
                            displayName = "Half-asleep guard",
                        ),
                ),
            difficultyClass = 14,
            success = true,
            mechanicalSummary = "Sneak check on Half-asleep guard succeeds (15 vs DC 14).",
        )

    private fun rogue(): PlayerCharacter =
        PlayerCharacter.create(
            name = "Mira",
            characterClass = CharacterClass.ROGUE,
            stats =
                CharacterStats(
                    strength = 10,
                    dexterity = 16,
                    constitution = 12,
                    intelligence = 13,
                    wisdom = 11,
                    charisma = 9,
                ),
        )
}
