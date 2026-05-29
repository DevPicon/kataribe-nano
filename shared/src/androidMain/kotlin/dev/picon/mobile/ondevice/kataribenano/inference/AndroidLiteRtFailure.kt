package dev.picon.mobile.ondevice.kataribenano.inference

internal enum class AndroidLiteRtFailureCategory {
    MISSING_MODEL,
    INVALID_FILE,
    CHECKSUM_MISMATCH,
    UNSUPPORTED_MODEL_FORMAT,
    LOAD_FAILURE,
    INFERENCE_FAILURE,
    OUT_OF_MEMORY,
    TIMEOUT_OR_CANCELLATION,
}

internal data class AndroidLiteRtFailure(
    val category: AndroidLiteRtFailureCategory,
    val userMessage: String,
    val cause: Throwable? = null,
)

internal fun Throwable.toAndroidLiteRtFailure(): AndroidLiteRtFailure {
    val message = message?.trim().orEmpty()
    return when {
        this is OutOfMemoryError -> AndroidLiteRtFailure(
            category = AndroidLiteRtFailureCategory.OUT_OF_MEMORY,
            userMessage = "The device ran out of memory while preparing local inference.",
            cause = this,
        )
        this is kotlinx.coroutines.CancellationException ||
            message.contains("timeout", ignoreCase = true) ||
            message.contains("cancel", ignoreCase = true) ->
            AndroidLiteRtFailure(
                category = AndroidLiteRtFailureCategory.TIMEOUT_OR_CANCELLATION,
                userMessage = "Local inference was cancelled before it finished.",
                cause = this,
            )
        else -> AndroidLiteRtFailure(
            category = AndroidLiteRtFailureCategory.INFERENCE_FAILURE,
            userMessage = "Local inference failed while generating narration.",
            cause = this,
        )
    }
}
