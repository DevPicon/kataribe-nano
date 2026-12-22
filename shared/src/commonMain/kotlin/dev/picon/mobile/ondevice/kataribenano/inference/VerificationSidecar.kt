package dev.picon.mobile.ondevice.kataribenano.inference

internal data class VerificationSidecar(
    val expectedSha256: String,
    val fileSize: Long,
    val fileLastModifiedSec: Long,
    val verifiedAtMs: Long,
) {
    fun matches(
        expectedSha256: String,
        fileSize: Long,
        fileLastModifiedSec: Long,
    ): Boolean =
        this.expectedSha256.equals(expectedSha256, ignoreCase = true) &&
            this.fileSize == fileSize &&
            this.fileLastModifiedSec == fileLastModifiedSec
}

internal fun parseVerificationSidecar(raw: String): VerificationSidecar? {
    val fields =
        raw
            .lineSequence()
            .mapNotNull { line ->
                val separator = line.indexOf('=')
                if (separator <= 0) null else line.substring(0, separator) to line.substring(separator + 1)
            }.toMap()
    val expectedSha256 = fields["expectedSha256"]?.takeIf { it.isNotBlank() }
    val fileSize = fields["fileSize"]?.toLongOrNull()
    val fileLastModifiedSec = fields["fileLastModifiedSec"]?.toLongOrNull()
    val verifiedAtMs = fields["verifiedAtMs"]?.toLongOrNull()
    if (expectedSha256 == null || fileSize == null || fileLastModifiedSec == null || verifiedAtMs == null) {
        return null
    }
    if (fileSize < 0 || fileLastModifiedSec < 0 || verifiedAtMs < 0) return null
    return VerificationSidecar(expectedSha256, fileSize, fileLastModifiedSec, verifiedAtMs)
}

internal fun VerificationSidecar.asProperties(): String =
    buildString {
        appendLine("expectedSha256=$expectedSha256")
        appendLine("fileSize=$fileSize")
        appendLine("fileLastModifiedSec=$fileLastModifiedSec")
        appendLine("verifiedAtMs=$verifiedAtMs")
    }
