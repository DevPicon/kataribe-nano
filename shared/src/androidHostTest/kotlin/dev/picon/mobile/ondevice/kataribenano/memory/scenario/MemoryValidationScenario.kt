package dev.picon.mobile.ondevice.kataribenano.memory.scenario

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType

sealed interface MemoryValidationStep {
    data class SubmitAction(val actionType: ActionType, val text: String) : MemoryValidationStep
    data object RestartApp : MemoryValidationStep
}

sealed interface MemoryValidationExpectation {
    data class PromptContains(val substring: String) : MemoryValidationExpectation
    data class LoreContains(val substring: String) : MemoryValidationExpectation
    data class LoreDoesNotContain(val substring: String) : MemoryValidationExpectation
    data class MemoryCountAtMost(val max: Int) : MemoryValidationExpectation
    data object NoDuplicateLoreContent : MemoryValidationExpectation
    data object NoValidationError : MemoryValidationExpectation
    data object DebugNotEmpty : MemoryValidationExpectation
}

data class MemoryValidationScenario(
    val name: String,
    val steps: List<MemoryValidationStep>,
    val expectations: List<MemoryValidationExpectation>,
)

data class MemoryValidationResult(
    val passed: Boolean,
    val failures: List<String>,
) {
    companion object {
        fun pass() = MemoryValidationResult(passed = true, failures = emptyList())
        fun fail(messages: List<String>) = MemoryValidationResult(passed = false, failures = messages)
    }
}
