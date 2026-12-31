package com.music.saturn.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewYear2027BannerTest {

    @Test
    fun `welcome animation active only on Jan 1 2027`() {
        assertFalse(isNewYearDay2027(LocalDate.of(2026, 12, 31)))
        assertTrue(isNewYearDay2027(LocalDate.of(2027, 1, 1)))
        assertFalse(isNewYearDay2027(LocalDate.of(2027, 1, 2)))
    }
}
