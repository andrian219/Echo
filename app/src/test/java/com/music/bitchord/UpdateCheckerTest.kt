package com.music.bitchord

import com.music.bitchord.data.UpdateChecker
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `release tags parse to a plain version`() {
        assertEquals("1.3.5", UpdateChecker.versionOf("echo-v1.3.5"))
        assertEquals("1.3.5", UpdateChecker.versionOf("v1.3.5"))
        assertNull(UpdateChecker.versionOf("echo-latest"))
    }

    @Test
    fun `only a strictly newer version is offered`() {
        assertTrue(UpdateChecker.isNewer("1.3.5", "1.3.4"))
        assertTrue(UpdateChecker.isNewer("1.4.0", "1.3.9"))
        assertEquals("1.41.0", UpdateChecker.versionOf("echo-v1.41-beta.1"))
        assertFalse(UpdateChecker.isNewer("1.4.0", "1.41-beta.1"))
        assertTrue(UpdateChecker.isNewer("1.41", "1.41-beta.1"))
        assertFalse(UpdateChecker.isNewer("1.41-beta.1", "1.41"))
        assertTrue(UpdateChecker.isApkAsset("echo-1.41.apk", "1.41.0"))
        assertTrue(UpdateChecker.isApkAsset("echo-1.41.0.apk", "1.41.0"))
        assertFalse(UpdateChecker.isApkAsset("echo-1.40.apk", "1.41.0"))
        assertFalse(UpdateChecker.isNewer("1.3.5", "1.3.5"))
        assertFalse(UpdateChecker.isNewer("1.3.4", "1.3.5"))
    }

    @Test
    fun `the bundled lossless addon is seeded once, switched off`() {
        val seeded = SourceRegistry.sourcesForInit(
            emptyList(),
            forceJioSaavnOff = true,
            seedLosslessAddon = true,
        )
        val lossless = seeded.single { it.label == "Lossless FLAC" }
        assertEquals(SourceKind.ADDON, lossless.kind)
        assertFalse(lossless.enabled)
        assertTrue(seeded.single { it.kind == SourceKind.YOUTUBE }.enabled)

        // After the one-shot marker, a deleted entry stays deleted.
        val deleted = seeded.filterNot { it.id == lossless.id }
        val nextLaunch = SourceRegistry.sourcesForInit(
            deleted,
            forceJioSaavnOff = false,
            seedLosslessAddon = false,
        )
        assertTrue(nextLaunch.none { it.label == "Lossless FLAC" })

        // And a user who already added the same address gets no duplicate.
        val manual = listOf(
            SourceConfig(
                kind = SourceKind.ADDON,
                baseUrl = "https://bitchord-hires-addon.vercel.app",
                enabled = true,
            ),
        )
        val merged = SourceRegistry.sourcesForInit(
            manual,
            forceJioSaavnOff = false,
            seedLosslessAddon = true,
        )
        assertEquals(1, merged.count { it.kind == SourceKind.ADDON })
    }
}
