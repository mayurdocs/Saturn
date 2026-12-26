package com.music.saturn.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun semVerParsesAndComparesCorrectly() {
        val v100 = SemVer.parse("v1.0.0")
        val v101 = SemVer.parse("1.0.1")
        val v110 = SemVer.parse("v1.1.0")
        val v200 = SemVer.parse("2.0")

        assertNotNull(v100)
        assertNotNull(v101)
        assertNotNull(v110)
        assertNotNull(v200)
        assertTrue(v100!! < v101!!)
        assertTrue(v101 < v110!!)
        assertTrue(v110 < v200!!)
        assertEquals(SemVer(1, 0, 0), SemVer.parse("1.0.0"))
        assertNull(SemVer.parse("invalid-tag"))
    }

    @Test
    fun sha256ParsersExtractCleanHex() {
        val sample = "a3f5c8e1d2b49076f1e2d3c4b5a6978800112233445566778899aabbccddeeff"
        assertEquals(sample, AppUpdateManager.parseDigestField("sha256:$sample"))
        assertNull(AppUpdateManager.parseDigestField("sha256:short"))

        val sums = """
            deadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeefdeadbeef  other.apk
            $sample  Saturn-v1.0.1-universal.apk
        """.trimIndent()
        assertEquals(sample, AppUpdateManager.extractSha256ForAsset(sums, "Saturn-v1.0.1-universal.apk"))

        val notes = "### Integrity\nSHA-256: `$sample`\n"
        assertEquals(sample, AppUpdateManager.extractSha256FromNotes(notes))
    }
}
