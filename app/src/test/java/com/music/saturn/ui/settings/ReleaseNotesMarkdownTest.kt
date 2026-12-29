package com.music.saturn.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesMarkdownTest {

    @Test
    fun parsesHeadingsBulletsNumberedAndParagraphs() {
        val md = """
            ## Saturn v1.0.2
            Highlights for **this release**.

            ### New Features
            - Added `Local Songs` auto-scan
            - Added **Dynamic** theme mode
            1. First step
            2. Second step

            ---
            Enjoy listening!
        """.trimIndent()

        val blocks = ReleaseNotesMarkdown.parseBlocks(md)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(2, (blocks[0] as MarkdownBlock.Heading).level)
        assertEquals("Saturn v1.0.2", (blocks[0] as MarkdownBlock.Heading).text)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertTrue(blocks[2] is MarkdownBlock.Heading)
        assertEquals(3, (blocks[2] as MarkdownBlock.Heading).level)
        assertTrue(blocks[3] is MarkdownBlock.Bullet)
        assertTrue(blocks[4] is MarkdownBlock.Bullet)
        assertTrue(blocks[5] is MarkdownBlock.Numbered)
        assertTrue(blocks[6] is MarkdownBlock.Numbered)
        assertTrue(blocks[7] is MarkdownBlock.Divider)
        assertTrue(blocks[8] is MarkdownBlock.Paragraph)
    }

    @Test
    fun stripsRawMarkdownMarkersInInlineSpans() {
        val parsed = ReleaseNotesMarkdown.parseInline(
            "APK size is **`9.20 MB`** with *smooth* playback",
        )
        assertEquals("APK size is 9.20 MB with smooth playback", parsed.text)
        assertFalse(parsed.text.contains("**"))
        assertFalse(parsed.text.contains("`"))
        assertTrue(parsed.spanStyles.isNotEmpty())
    }
}
