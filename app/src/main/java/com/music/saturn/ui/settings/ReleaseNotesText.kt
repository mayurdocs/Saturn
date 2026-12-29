package com.music.saturn.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Structured block representation of GitHub release Markdown notes. */
internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Bullet(val text: String, val indent: Int = 0) : MarkdownBlock
    data class Numbered(val number: String, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

/**
 * Lightweight parser converting GitHub release note Markdown into structured blocks
 * (headings, bullets, numbered items, dividers, paragraphs). Zero external dependencies.
 */
internal object ReleaseNotesMarkdown {
    private val headingRegex = Regex("^(#{1,4})\\s+(.+)$")
    private val bulletRegex = Regex("^(\\s*)[-*•]\\s+(.+)$")
    private val numberedRegex = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val dividerRegex = Regex("^\\s*([-*_]){3,}\\s*$")

    fun parseBlocks(raw: String): List<MarkdownBlock> {
        val out = mutableListOf<MarkdownBlock>()
        val paraBuf = StringBuilder()

        fun flushParagraph() {
            val text = paraBuf.toString().trim()
            if (text.isNotEmpty()) {
                out += MarkdownBlock.Paragraph(text)
            }
            paraBuf.clear()
        }

        for (rawLine in raw.replace("\r\n", "\n").split('\n')) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }
            if (dividerRegex.matches(trimmed)) {
                flushParagraph()
                out += MarkdownBlock.Divider
                continue
            }
            headingRegex.matchEntire(trimmed)?.let { m ->
                flushParagraph()
                out += MarkdownBlock.Heading(
                    level = m.groupValues[1].length,
                    text = m.groupValues[2].trim(),
                )
                return@let
            }?.also { continue }

            bulletRegex.matchEntire(rawLine)?.let { m ->
                flushParagraph()
                val indent = (m.groupValues[1].length / 2).coerceAtMost(2)
                out += MarkdownBlock.Bullet(text = m.groupValues[2].trim(), indent = indent)
                return@let
            }?.also { continue }

            numberedRegex.matchEntire(rawLine)?.let { m ->
                flushParagraph()
                out += MarkdownBlock.Numbered(number = m.groupValues[1], text = m.groupValues[2].trim())
                return@let
            }?.also { continue }

            if (paraBuf.isNotEmpty()) paraBuf.append(' ')
            paraBuf.append(trimmed)
        }
        flushParagraph()
        return out
    }

    /** Parses inline `**bold**`, `__bold__`, `*italic*`, and `` `code` `` spans cleanly. */
    fun parseInline(
        text: String,
        boldColor: Color = Color.Unspecified,
        codeBg: Color = Color.Unspecified,
        codeColor: Color = Color.Unspecified,
        codeFontSize: TextUnit = TextUnit.Unspecified,
    ): AnnotatedString = buildAnnotatedString {
        var i = 0
        val n = text.length
        while (i < n) {
            when {
                // Inline code: `code`
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val content = text.substring(i + 1, end)
                        val startIdx = length
                        append(content)
                        addStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                fontSize = codeFontSize,
                                color = codeColor,
                                background = codeBg,
                            ),
                            startIdx,
                            length,
                        )
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                // Bold: **text** or __text__
                (text.startsWith("**", i) || text.startsWith("__", i)) -> {
                    val delim = text.substring(i, i + 2)
                    val end = text.indexOf(delim, i + 2)
                    if (end > i + 2) {
                        val content = text.substring(i + 2, end)
                        val startIdx = length
                        append(parseInline(content, boldColor, codeBg, codeColor, codeFontSize))
                        addStyle(
                            SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor),
                            startIdx,
                            length,
                        )
                        i = end + 2
                    } else {
                        append(delim)
                        i += 2
                    }
                }
                // Italic: *text* (only when not followed immediately by space)
                text[i] == '*' && i + 1 < n && text[i + 1] != ' ' && text[i + 1] != '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1) {
                        val content = text.substring(i + 1, end)
                        val startIdx = length
                        append(parseInline(content, boldColor, codeBg, codeColor, codeFontSize))
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), startIdx, length)
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}

/**
 * Shared styled Markdown release-notes renderer used by both [UpdateAvailableDialog]
 * and [UpdatesScreen]. Renders headings, bold, italic, inline code, bullet lists,
 * numbered lists, dividers, and clean vertical spacing — zero raw Markdown characters.
 */
@Composable
fun ReleaseNotesText(
    markdown: String,
    headingColor: Color,
    bodyColor: Color,
    dividerColor: Color,
    codeBgColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { ReleaseNotesMarkdown.parseBlocks(markdown) }
    val baseSize = if (compact) 12.8.sp else 13.5.sp
    val baseLine = if (compact) 18.5.sp else 20.5.sp
    val codeSize = if (compact) 11.8.sp else 12.3.sp
    val blockGap = if (compact) 6.dp else 8.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(blockGap),
    ) {
        blocks.forEachIndexed { idx, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    if (idx > 0) Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
                    val size = when (block.level) {
                        1 -> if (compact) 15.sp else 16.5.sp
                        2 -> if (compact) 14.sp else 15.5.sp
                        else -> if (compact) 13.2.sp else 14.5.sp
                    }
                    val rendered = remember(block.text, headingColor, codeBgColor) {
                        ReleaseNotesMarkdown.parseInline(
                            text = block.text,
                            boldColor = headingColor,
                            codeBg = codeBgColor,
                            codeColor = headingColor,
                            codeFontSize = codeSize,
                        )
                    }
                    Text(
                        text = rendered,
                        fontSize = size,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        lineHeight = size * 1.32f,
                        color = headingColor,
                    )
                }
                is MarkdownBlock.Bullet -> {
                    val rendered = remember(block.text, headingColor, codeBgColor) {
                        ReleaseNotesMarkdown.parseInline(
                            text = block.text,
                            boldColor = headingColor,
                            codeBg = codeBgColor,
                            codeColor = headingColor,
                            codeFontSize = codeSize,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 14).dp),
                    ) {
                        Text(
                            text = "•",
                            fontSize = baseSize,
                            fontWeight = FontWeight.Bold,
                            lineHeight = baseLine,
                            color = headingColor.copy(alpha = 0.72f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = rendered,
                            fontSize = baseSize,
                            lineHeight = baseLine,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MarkdownBlock.Numbered -> {
                    val rendered = remember(block.text, headingColor, codeBgColor) {
                        ReleaseNotesMarkdown.parseInline(
                            text = block.text,
                            boldColor = headingColor,
                            codeBg = codeBgColor,
                            codeColor = headingColor,
                            codeFontSize = codeSize,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${block.number}.",
                            fontSize = baseSize,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = baseLine,
                            color = headingColor.copy(alpha = 0.78f),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = rendered,
                            fontSize = baseSize,
                            lineHeight = baseLine,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    val rendered = remember(block.text, headingColor, codeBgColor) {
                        ReleaseNotesMarkdown.parseInline(
                            text = block.text,
                            boldColor = headingColor,
                            codeBg = codeBgColor,
                            codeColor = headingColor,
                            codeFontSize = codeSize,
                        )
                    }
                    Text(
                        text = rendered,
                        fontSize = baseSize,
                        lineHeight = baseLine,
                        color = bodyColor,
                    )
                }
                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        thickness = 0.5.dp,
                        color = dividerColor,
                    )
                }
            }
        }
    }
}
