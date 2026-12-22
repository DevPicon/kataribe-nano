package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.AttributeRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultActionResolverTest {

    @Test
    fun dialogueWarningIsScopedToTheAuthoredSceneAndNpc() {
        val resolver = DefaultActionResolver(FakeDiceEngine())
        val scene = Scene.create(id = "vault-antechamber", title = "Vault", description = "A vault.")
        val npc = ActionTarget(ActionTargetType.NPC, "whispering-custodian", "Whispering custodian")
        val action =
            PlayerAction.create(
                type = ActionType.TALK,
                rawInput = "Talk to the whispering custodian.",
                target = npc,
            )

        runSuspend {
            val request = SceneResolutionRequest(scene = scene, action = action, character = rogue())
            assertTrue(resolver.resolve(request).learnedDialogueFact != null)
            assertNull(resolver.resolve(request.copy(scene = scene.copy(id = "another-vault"))).learnedDialogueFact)
            val otherNpc = npc.copy(id = "other-custodian")
            assertNull(resolver.resolve(request.copy(action = action.copy(target = otherNpc))).learnedDialogueFact)
        }
    }

    @Test
    fun custodianSharesGateFactOnlyAfterSuccessfulTalkOnBrassKeyTopic() {
        val scene = Scene.create(id = "vault-antechamber", title = "Vault", description = "A vault.")
        val npc = ActionTarget(ActionTargetType.NPC, "whispering-custodian", "Whispering custodian")
        val action =
            PlayerAction.create(
                type = ActionType.TALK,
                rawInput = "Ask the whispering custodian about the BRASS key.",
                target = npc,
            )
        val request = SceneResolutionRequest(scene = scene, action = action, character = rogue())
        val resolver = DefaultActionResolver(FakeDiceEngine())
        val failedResolver =
            DefaultActionResolver(
                FakeDiceEngine(
                    D20CheckResult(
                        dieRoll = DieRoll(sides = 20, value = 1),
                        modifier = 0,
                        total = 1,
                        difficultyClass = 10,
                        success = false,
                    ),
                ),
            )

        runSuspend {
            val fact = resolver.resolve(request).learnedDialogueFact
            assertEquals("vault-antechamber:whispering-custodian:brass-key", fact?.id)
            assertNull(failedResolver.resolve(request).learnedDialogueFact)
            val otherTopic = action.copy(rawInput = "Ask the custodian about the brass keyhole.")
            val otherFact = resolver.resolve(request.copy(action = otherTopic)).learnedDialogueFact
            assertEquals("vault-antechamber:whispering-custodian:sigil-floor-warning", otherFact?.id)
        }
    }

    @Test
    fun sneakActionUsesDiceEngineWithDexterityModifier() {
        val diceEngine = FakeDiceEngine(
            checkResult = D20CheckResult(
                dieRoll = DieRoll(sides = 20, value = 12),
                modifier = 3,
                total = 15,
                difficultyClass = 14,
                success = true,
            )
        )
        val resolver = DefaultActionResolver(diceEngine)

        val result = runSuspend {
            resolve(
                resolver = resolver,
                action = PlayerAction.create(
                    type = ActionType.SNEAK,
                    rawInput = "Slip through the shadows",
                    target = ActionTarget(
                        type = ActionTargetType.PLACE,
                        id = "gate",
                        displayName = "Old gate",
                    ),
                ),
                character = rogue(),
            )
        }

        assertEquals(DiceCheck(difficultyClass = 14, modifier = 3, reason = "Sneak check"), diceEngine.lastCheck)
        assertEquals(15, result.diceResolution?.total)
        assertEquals(14, result.difficultyClass)
        assertTrue(result.success)
        assertEquals(StoryEntryType.DICE_RESULT, result.storyEntries.single().type)
        assertEquals("Sneak check 15 vs DC 14", result.storyEntries.single().text)
    }

    @Test
    fun failedAttackReturnsVisibleDifficultyClassAndFailureState() {
        val resolver = DefaultActionResolver(
            FakeDiceEngine(
                checkResult = D20CheckResult(
                    dieRoll = DieRoll(sides = 20, value = 4),
                    modifier = 2,
                    total = 6,
                    difficultyClass = 12,
                    success = false,
                )
            )
        )

        val result = runSuspend {
            resolve(
                resolver = resolver,
                action = PlayerAction.create(
                    type = ActionType.ATTACK,
                    rawInput = "Swing at the goblin",
                    target = ActionTarget(
                        type = ActionTargetType.CREATURE,
                        displayName = "Goblin scout",
                    ),
                ),
                character = fighter(),
            )
        }

        assertEquals(12, result.difficultyClass)
        assertFalse(result.success)
        assertEquals(6, result.diceResolution?.total)
        assertEquals("Attack check on Goblin scout fails (6 vs DC 12).", result.mechanicalSummary)
    }

    @Test
    fun castSpellUsesClassAppropriateSpellcastingModifier() {
        val diceEngine = FakeDiceEngine(
            checkResult = D20CheckResult(
                dieRoll = DieRoll(sides = 20, value = 9),
                modifier = 4,
                total = 13,
                difficultyClass = 13,
                success = true,
            )
        )
        val resolver = DefaultActionResolver(diceEngine)

        runSuspend {
            resolve(
                resolver = resolver,
                action = PlayerAction.create(
                    type = ActionType.CAST_SPELL,
                    rawInput = "Cast warding light",
                ),
                character = cleric(),
            )
        }

        assertEquals(4, diceEngine.lastCheck?.modifier)
        assertEquals(13, diceEngine.lastCheck?.difficultyClass)
        assertEquals("Spell check", diceEngine.lastCheck?.reason)
    }

    @Test
    fun customActionDoesNotInvokeDiceEngine() {
        val diceEngine = FakeDiceEngine()
        val resolver = DefaultActionResolver(diceEngine)

        val result = runSuspend {
            resolve(
                resolver = resolver,
                action = PlayerAction.create(
                    type = ActionType.CUSTOM,
                    rawInput = "Sit by the fire and listen",
                ),
                character = rogue(),
            )
        }

        assertNull(diceEngine.lastCheck)
        assertNull(result.diceResolution)
        assertNull(result.difficultyClass)
        assertTrue(result.success)
        assertEquals("custom resolves without a dice check.", result.mechanicalSummary)
    }

    private suspend fun resolve(
        resolver: DefaultActionResolver,
        action: PlayerAction,
        character: PlayerCharacter,
    ) = resolver.resolve(
        SceneResolutionRequest(
            scene = Scene.create(
                id = "courtyard",
                title = "Courtyard",
                description = "Rain pools between broken flagstones.",
            ),
            action = action,
            character = character,
        )
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null

        block.startCoroutine(
            object : Continuation<T> {
                override val context: CoroutineContext = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            }
        )

        return checkNotNull(outcome).getOrThrow()
    }

    private fun rogue(): PlayerCharacter = PlayerCharacter.create(
        name = "Mira",
        characterClass = CharacterClass.ROGUE,
        stats = CharacterStats(
            strength = 10,
            dexterity = 16,
            constitution = 12,
            intelligence = 13,
            wisdom = 11,
            charisma = 9,
        ),
    )

    private fun fighter(): PlayerCharacter = PlayerCharacter.create(
        name = "Thorn",
        characterClass = CharacterClass.FIGHTER,
        stats = CharacterStats(
            strength = 14,
            dexterity = 12,
            constitution = 13,
            intelligence = 10,
            wisdom = 10,
            charisma = 8,
        ),
    )

    private fun cleric(): PlayerCharacter = PlayerCharacter.create(
        name = "Aster",
        characterClass = CharacterClass.CLERIC,
        stats = CharacterStats(
            strength = 11,
            dexterity = 10,
            constitution = 12,
            intelligence = 13,
            wisdom = 18,
            charisma = 14,
        ),
    )

    private class FakeDiceEngine(
        private val checkResult: D20CheckResult = D20CheckResult(
            dieRoll = DieRoll(sides = 20, value = 10),
            modifier = 0,
            total = 10,
            difficultyClass = 10,
            success = true,
        ),
    ) : DiceEngine {
        var lastCheck: DiceCheck? = null

        override fun roll(roll: DiceRoll): DiceRollResult {
            error("roll should not be called by action resolver")
        }

        override fun resolve(check: DiceCheck): D20CheckResult {
            lastCheck = check
            return checkResult
        }

        override fun rollD20(modifier: Int, difficultyClass: Int?): D20CheckResult {
            error("rollD20 should not be called directly by action resolver")
        }

        override fun rollAttributeScore(): AttributeRollResult {
            error("rollAttributeScore is not used by action resolver")
        }
    }
}
