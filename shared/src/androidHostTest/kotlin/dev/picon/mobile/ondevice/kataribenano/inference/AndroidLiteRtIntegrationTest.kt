package dev.picon.mobile.ondevice.kataribenano.inference

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.modelsetup.engine.AndroidLiteRtModelManager
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.LocalModelDescriptor
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.narration.engine.AndroidLiteRtLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import java.io.File
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AndroidLiteRtIntegrationTest {
    @Test
    fun managerReportsMissingWhenNoModelFileExists() {
        val runtime = AndroidLiteRtRuntime(
            modelDescriptor = testDescriptor(),
            modelsDirectory = createTempDirectory().toFile(),
            sessionFactory = RecordingSessionFactory("unused"),
        )
        val manager = AndroidLiteRtModelManager(runtime)

        val state = runSuspend { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.MISSING, state)
    }

    @Test
    fun managerMapsChecksumMismatchToError() {
        val modelsDirectory = createTempDirectory().toFile()
        val descriptor = testDescriptor(
            fileContent = "expected-content",
            sha256 = "deadbeef",
        )
        File(modelsDirectory, descriptor.localFilename).writeText("actual-content")
        val runtime = AndroidLiteRtRuntime(
            modelDescriptor = descriptor,
            modelsDirectory = modelsDirectory,
            sessionFactory = RecordingSessionFactory("unused"),
        )
        val manager = AndroidLiteRtModelManager(runtime)

        val state = runSuspend { manager.prepareSelectedModel() }

        assertEquals(ModelReadinessState.ERROR, state)
    }

    @Test
    fun orchestratorHandsSharedPromptToAndroidNarrator() {
        val fileContent = "tiny-model"
        val descriptor = testDescriptor(fileContent = fileContent)
        val modelsDirectory = createTempDirectory().toFile()
        File(modelsDirectory, descriptor.localFilename).writeText(fileContent)
        val sessionFactory = RecordingSessionFactory(response = """{"version":1,"tone":"direct","beats":["o0"]}""")
        val runtime = AndroidLiteRtRuntime(
            modelDescriptor = descriptor,
            modelsDirectory = modelsDirectory,
            sessionFactory = sessionFactory,
        )
        val narrator = AndroidLiteRtLocalNarrator(runtime)

        runSuspend { runtime.prepare() }

        val output = runSuspend {
            NarrationOrchestrator(narrator = narrator).narrate(
                resolution = successfulResolution(),
                character = rogue(),
                recap = "The hallway is silent.",
            )
        }

        assertEquals(ModelReadinessState.READY, runSuspend { runtime.getReadinessState() })
        assertEquals(
            dev.picon.mobile.ondevice.kataribenano.narration.grounding.NarrativeDelivery.MODEL_PLAN,
            output.diagnostics!!.delivery,
        )
        assertContains(output.text, "examination succeeds")
        assertContains(assertNotNull(sessionFactory.lastSchema), "additionalProperties")
        assertContains(assertNotNull(sessionFactory.lastSchema), "o0")
        assertContains(assertNotNull(sessionFactory.lastPrompt), "## Player Action")
        assertContains(assertNotNull(sessionFactory.lastPrompt), "The hallway is silent.")
    }

    private class RecordingSessionFactory(
        private val response: String,
    ) : LiteRtLmSessionFactory {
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
                    return response
                }

                override fun close() = Unit
            }
        }
    }

    private fun testDescriptor(
        fileContent: String = "",
        sha256: String = sha256(fileContent),
    ): LocalModelDescriptor =
        LocalModelDescriptor(
            id = "test-model",
            displayName = "Test Model",
            version = "it",
            engine = "LiteRT-LM",
            backend = "CPU",
            format = ".litertlm",
            localFilename = "test-model.litertlm",
            expectedSizeBytes = fileContent.toByteArray().size.toLong(),
            sha256 = sha256,
            defaultContextLength = 128,
        )

    private fun successfulResolution(): SceneResolutionResult =
        SceneResolutionResult(
            scene =
                Scene.create(
                    id = "crypt",
                    title = "Whispering Crypt",
                    description = "Dust skates across cracked marble.",
                ),
            action =
                PlayerAction.create(
                    type = ActionType.INSPECT,
                    rawInput = "Inspect the runes around the sealed sarcophagus.",
                    target =
                        ActionTarget(
                            type = ActionTargetType.OBJECT,
                            id = "sarcophagus",
                            displayName = "Sealed sarcophagus",
                        ),
                ),
            diceResolution =
                DiceRollResult(
                    roll = DiceRoll(diceCount = 1, sides = 20, modifier = 2),
                    dice = listOf(DieRoll(sides = 20, value = 14)),
                    total = 16,
                ),
            difficultyClass = 12,
            success = true,
            mechanicalSummary = "Inspect check on Sealed sarcophagus succeeds (16 vs DC 12).",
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

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(value.toByteArray())
        return bytes.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun <T> runSuspend(block: suspend () -> T): T = runBlocking { block() }
}
