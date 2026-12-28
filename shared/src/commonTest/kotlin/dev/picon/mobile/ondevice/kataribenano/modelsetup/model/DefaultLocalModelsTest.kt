package dev.picon.mobile.ondevice.kataribenano.modelsetup.model

import dev.picon.mobile.ondevice.kataribenano.memory.embedding.EmbeddingGemma2
import kotlin.test.Test
import kotlin.test.assertTrue

class DefaultLocalModelsTest {
    @Test
    fun defaultModelUrlsNameAFixedRevision() {
        val urls = listOf(DefaultLocalModels.gemma4E2B.downloadUrl, EmbeddingGemma2.URL)

        urls.forEach { url ->
            assertTrue(
                url != null && PINNED_REVISION.containsMatchIn(url),
                "A branch such as main can change under the app; name a full commit hash: $url",
            )
        }
    }

    private companion object {
        val PINNED_REVISION = Regex("/resolve/[0-9a-f]{40}/")
    }
}
