package com.music.saturn.v101

import com.music.saturn.backend.StorageAwareCachePolicy
import com.music.saturn.provider.ProviderKind
import com.music.saturn.updates.SemVer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaturnV101Test {

    private val mb = 1024L * 1024L

    @Test
    fun storageAwareCachePolicyRespectsLowStorage() {
        assertEquals(
            StorageAwareCachePolicy.CAP_CRITICAL_BYTES,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(1024 * mb, 150 * mb),
        )
        assertEquals(
            StorageAwareCachePolicy.CAP_CRITICAL_BYTES,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(1024 * mb, 0L),
        )
        assertEquals(
            StorageAwareCachePolicy.CAP_WARN_BYTES,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(1024 * mb, 500 * mb),
        )
        assertEquals(
            StorageAwareCachePolicy.CAP_MODERATE_BYTES,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(1024 * mb, 1_100 * mb),
        )
    }

    @Test
    fun storageAwareCachePolicyHonorsUserCapWhenPlentyOfSpace() {
        assertEquals(
            250 * mb,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(250 * mb, 20_000 * mb),
        )
        assertEquals(
            1024 * mb,
            StorageAwareCachePolicy.computeEffectiveMaxBytes(1024 * mb, 12_000 * mb),
        )
    }

    @Test
    fun providerArchitectureExposesGuestYtMusicAndReservesSpotify() {
        assertTrue(ProviderKind.GUEST.isImplemented)
        assertFalse(ProviderKind.GUEST.supportsAccountSync)
        assertTrue(ProviderKind.YOUTUBE_MUSIC.isImplemented)
        assertTrue(ProviderKind.YOUTUBE_MUSIC.supportsAccountSync)
        assertFalse(ProviderKind.SPOTIFY.isImplemented)
    }

    @Test
    fun version101UpgradesCleanlyOver100() {
        val v100 = SemVer.parse("v1.0.0")!!
        val v101 = SemVer.parse("v1.0.1")!!
        assertTrue(v101 > v100)
    }
}
