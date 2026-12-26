package com.music.saturn.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Exact icon geometry imported directly from BitChord's `BitChordIcons.kt` —
 * matching Apple Music / BitChord stroke weight, round caps, and optical tab bar sizing.
 */
object SaturnBitChordIcons {
    private const val STROKE = 2.2f
    private const val PLAYER_TOP_STROKE = 1.6f
    private val ink = SolidColor(Color.Black)

    val Home: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_home",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = ink,
                stroke = ink,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.05f)
                lineTo(19.75f, 11.35f)
                lineTo(19.75f, 19.65f)
                lineTo(14.95f, 19.65f)
                lineTo(14.95f, 15.6f)
                lineTo(9.05f, 15.6f)
                lineTo(9.05f, 19.65f)
                lineTo(4.25f, 19.65f)
                lineTo(4.25f, 11.35f)
                close()
            }
        }.build()
    }

    val TabSearch: ImageVector by lazy {
        fontGlyph(
            "bc_tab_search",
            "M219 374.24Q151 374.24 102.5 325.74Q54 277.24 54 209.24Q54 141.24 102.5 92.74Q151 44.24 219 44.24Q287 44.24 335.5 92.74Q384 141.24 384 209.24Q384 264.24 350 309.24L451 410.24Q458 417.24 458 427.24Q458 438.24 451 445.24Q444 452.24 434 452.24Q423 452.24 416 445.24L315 343.24Q271 374.24 219 374.24Z" +
                "M128 300.24Q166 338.24 219 338.24Q272 338.24 310 300.24Q348 262.24 348 209.24Q348 156.24 310 118.24Q272 80.24 219 80.24Q166 80.24 128 118.24Q90 156.24 90 209.24Q90 262.24 128 300.24Z",
        )
    }

    val TabLibrary: ImageVector by lazy {
        fontGlyph(
            "bc_tab_library",
            "M154 27.24Q156 0.24 185 0.24H322Q352 0.24 353 27.24Z" +
                "M116 87.24Q121 56.24 150 56.24H356Q385 56.24 390 87.24Z" +
                "M133 500.24Q66 500.24 66 434.24V187.24Q66 121.24 133 121.24H378Q446 121.24 446 187.24V434.24Q446 500.24 385 500.24Z",
        )
    }

    val Queue: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_queue", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                for (y in listOf(6f, 12f, 18f)) {
                    moveTo(8f, y)
                    lineTo(21f, y)
                }
            }
            path(fill = ink) {
                for (y in listOf(6f, 12f, 18f)) {
                    moveTo(4.35f, y)
                    arcToRelative(1.25f, 1.25f, 0f, true, true, -2.5f, 0f)
                    arcToRelative(1.25f, 1.25f, 0f, true, true, 2.5f, 0f)
                    close()
                }
            }
        }.build()
    }

    val LyricsQuote: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_lyrics_quote", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink, strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 3.5f)
                lineTo(18f, 3.5f)
                quadTo(21f, 3.5f, 21f, 6.5f)
                lineTo(21f, 15f)
                quadTo(21f, 18f, 18f, 18f)
                lineTo(10f, 18f)
                lineTo(6f, 21f)
                lineTo(6f, 18f)
                quadTo(3f, 18f, 3f, 15f)
                lineTo(3f, 6.5f)
                quadTo(3f, 3.5f, 6f, 3.5f)
                close()
            }
            path(fill = ink) {
                for (x in listOf(7.6f, 12.8f)) {
                    moveTo(x, 8f)
                    lineTo(x + 3f, 8f)
                    lineTo(x + 3f, 11.1f)
                    quadTo(x + 3f, 13.2f, x + 0.5f, 13.7f)
                    lineTo(x + 0.5f, 12.3f)
                    quadTo(x + 1.7f, 12f, x + 1.7f, 11f)
                    lineTo(x, 11f)
                    close()
                }
            }
        }.build()
    }

    val Star: ImageVector by lazy { star("bc_star", filled = false) }
    val StarFilled: ImageVector by lazy { star("bc_star_filled", filled = true) }

    private fun star(name: String, filled: Boolean): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = PLAYER_TOP_STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                fill = if (filled) ink else null,
            ) {
                moveTo(12f, 3.86f)
                lineTo(14.33f, 9.66f)
                lineTo(20.56f, 10.08f)
                lineTo(15.77f, 14.08f)
                lineTo(17.29f, 20.14f)
                lineTo(12f, 16.82f)
                lineTo(6.71f, 20.14f)
                lineTo(8.23f, 14.08f)
                lineTo(3.44f, 10.08f)
                lineTo(9.67f, 9.66f)
                close()
            }
        }.build()

    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_play",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                fill = ink,
            ) {
                moveTo(6.8f, 4.8f)
                lineTo(19.2f, 12f)
                lineTo(6.8f, 19.2f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_pause",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = ink,
                stroke = ink,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.4f, 5.2f); lineTo(9.6f, 5.2f); lineTo(9.6f, 18.8f); lineTo(6.4f, 18.8f); close()
                moveTo(14.4f, 5.2f); lineTo(17.6f, 5.2f); lineTo(17.6f, 18.8f); lineTo(14.4f, 18.8f); close()
            }
        }.build()
    }

    /** Apple Music double-triangle forward skip glyph. */
    val SkipNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_skip_next",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = ink,
                stroke = ink,
                strokeLineWidth = 1.4f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.2f, 6.4f); lineTo(12.2f, 12f); lineTo(3.2f, 17.6f); close()
                moveTo(12.4f, 6.4f); lineTo(21.4f, 12f); lineTo(12.4f, 17.6f); close()
            }
        }.build()
    }

    /** Apple Music double-triangle rewind/previous glyph. */
    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_skip_prev",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = ink,
                stroke = ink,
                strokeLineWidth = 1.4f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.8f, 6.4f); lineTo(11.8f, 12f); lineTo(20.8f, 17.6f); close()
                moveTo(11.6f, 6.4f); lineTo(2.6f, 12f); lineTo(11.6f, 17.6f); close()
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_share",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = PLAYER_TOP_STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 9.2f)
                lineTo(7.6f, 9.2f)
                curveTo(6.3f, 9.2f, 5.3f, 10.2f, 5.3f, 11.5f)
                lineTo(5.3f, 18.4f)
                curveTo(5.3f, 19.7f, 6.3f, 20.7f, 7.6f, 20.7f)
                lineTo(16.4f, 20.7f)
                curveTo(17.7f, 20.7f, 18.7f, 19.7f, 18.7f, 18.4f)
                lineTo(18.7f, 11.5f)
                curveTo(18.7f, 10.2f, 17.7f, 9.2f, 16.4f, 9.2f)
                lineTo(15f, 9.2f)
                moveTo(12f, 14.6f)
                lineTo(12f, 3.6f)
                moveTo(8.9f, 6.7f)
                lineTo(12f, 3.6f)
                lineTo(15.1f, 6.7f)
            }
        }.build()
    }

    val MoreHoriz: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_more_horiz",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(fill = ink, pathFillType = PathFillType.NonZero) {
                for (x in listOf(6f, 12f, 18f)) {
                    moveTo(x + 1.6f, 12f)
                    arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
                    arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f)
                    close()
                }
            }
        }.build()
    }

    val Shuffle: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_queue_shuffle",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink, strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8.4f); lineTo(7.4f, 8.4f); lineTo(15.6f, 15.6f); lineTo(20f, 15.6f)
                moveTo(17.9f, 13.5f); lineTo(20f, 15.6f); lineTo(17.9f, 17.7f)
                moveTo(4f, 15.6f); lineTo(7.4f, 15.6f); lineTo(9.9f, 13.4f)
                moveTo(13.1f, 10.6f); lineTo(15.6f, 8.4f); lineTo(20f, 8.4f)
                moveTo(17.9f, 6.3f); lineTo(20f, 8.4f); lineTo(17.9f, 10.5f)
            }
        }.build()
    }

    val Repeat: ImageVector by lazy { queueRepeatGlyph("bc_queue_repeat", one = false) }
    val RepeatOne: ImageVector by lazy { queueRepeatGlyph("bc_queue_repeat_one", one = true) }

    private fun queueRepeatGlyph(name: String, one: Boolean): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            val upperTip = if (one) 15.6f else 19.5f
            val upperShoulder = upperTip - 2.2f
            path(
                stroke = ink, strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 11.2f)
                curveTo(4.5f, 9.4f, 5.9f, 8f, 7.7f, 8f)
                lineTo(upperTip, 8f)
                moveTo(upperShoulder, 5.8f); lineTo(upperTip, 8f); lineTo(upperShoulder, 10.2f)
                moveTo(19.5f, 12.8f)
                curveTo(19.5f, 14.6f, 18.1f, 16f, 16.3f, 16f)
                lineTo(4.5f, 16f)
                moveTo(6.7f, 13.8f); lineTo(4.5f, 16f); lineTo(6.7f, 18.2f)
            }
            if (one) {
                path(stroke = ink, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(18.1f, 6.6f); lineTo(19.6f, 5.6f); lineTo(19.6f, 10.4f)
                }
            }
        }.build()

    val Infinity: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_infinity",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink, strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 12f)
                curveTo(10.1f, 9.1f, 8.7f, 8f, 7.1f, 8f)
                arcToRelative(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 0f, 8f)
                curveTo(8.7f, 16f, 10.1f, 14.9f, 12f, 12f)
                curveTo(13.9f, 9.1f, 15.3f, 8f, 16.9f, 8f)
                arcToRelative(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 0f, 8f)
                curveTo(15.3f, 16f, 13.9f, 14.9f, 12f, 12f)
            }
        }.build()
    }

    /** Crisp 3-line rounded drag handle matching Apple Music Queue. */
    val DragLines: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_drag_lines",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                for (y in listOf(7f, 12f, 17f)) {
                    moveTo(4f, y); lineTo(20f, y)
                }
            }
        }.build()
    }

    /** AirPlay broadcast mark (3 open rings over rounded triangle). */
    val AirPlay: ImageVector by lazy {
        ImageVector.Builder(
            name = "bc_airplay",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 28f, viewportHeight = 28f,
        ).apply {
            path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                moveTo(5.5f, 19.5f); arcToRelative(10f, 10f, 0f, true, true, 17f, 0f)
                moveTo(8.5f, 17.5f); arcToRelative(6.5f, 6.5f, 0f, true, true, 11f, 0f)
                moveTo(11.3f, 15.6f); arcToRelative(3.2f, 3.2f, 0f, true, true, 5.4f, 0f)
            }
            path(fill = ink, stroke = ink, strokeLineWidth = 1.2f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(14f, 16.5f); lineTo(19.2f, 23.2f); lineTo(8.8f, 23.2f); close()
            }
        }.build()
    }

    /** Crisp thin right chevron matching Apple Music list rows & section headers. */
    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_chevron_right",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 5.5f)
                lineTo(15.5f, 12f)
                lineTo(9f, 18.5f)
            }
        }.build()
    }

    /** Crisp thin checkmark for Apple Music / iOS selection rows. */
    val Check: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_check",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12.5f)
                lineTo(10f, 17.5f)
                lineTo(19f, 6.5f)
            }
        }.build()
    }

    /** Apple-style stacked playlists glyph. */
    val Playlists: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_playlists",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f); lineTo(15f, 6.5f)
                moveTo(4f, 11.5f); lineTo(12f, 11.5f)
                moveTo(4f, 16.5f); lineTo(10f, 16.5f)
                moveTo(16f, 16.5f); lineTo(16f, 8f); lineTo(20.5f, 6.8f); lineTo(20.5f, 14.5f)
            }
            path(fill = ink) {
                moveTo(16.2f, 17.2f)
                arcToRelative(2.1f, 1.8f, 0f, true, true, -4.2f, 0f)
                arcToRelative(2.1f, 1.8f, 0f, true, true, 4.2f, 0f)
                close()
                moveTo(20.7f, 15.2f)
                arcToRelative(2.1f, 1.8f, 0f, true, true, -4.2f, 0f)
                arcToRelative(2.1f, 1.8f, 0f, true, true, 4.2f, 0f)
                close()
            }
        }.build()
    }

    /** Apple-style artist / microphone glyph. */
    val ArtistMic: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_artist",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f)
                arcToRelative(3.6f, 3.6f, 0f, true, true, 0f, 7.2f)
                arcToRelative(3.6f, 3.6f, 0f, true, true, 0f, -7.2f)
                moveTo(5.2f, 19.8f)
                curveTo(5.6f, 15.6f, 8.4f, 13.6f, 12f, 13.6f)
                curveTo(15.6f, 13.6f, 18.4f, 15.6f, 18.8f, 19.8f)
            }
        }.build()
    }

    /** Apple-style stacked album sleeves glyph. */
    val AlbumsStack: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_albums",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.5f, 4.2f); lineTo(16.5f, 4.2f)
                moveTo(5.5f, 7.4f); lineTo(18.5f, 7.4f)
                moveTo(5.5f, 10.6f)
                lineTo(18.5f, 10.6f)
                quadTo(20.5f, 10.6f, 20.5f, 12.6f)
                lineTo(20.5f, 18.2f)
                quadTo(20.5f, 20.2f, 18.5f, 20.2f)
                lineTo(5.5f, 20.2f)
                quadTo(3.5f, 20.2f, 3.5f, 18.2f)
                lineTo(3.5f, 12.6f)
                quadTo(3.5f, 10.6f, 5.5f, 10.6f)
                close()
            }
        }.build()
    }

    /** Apple-style settings gear glyph. */
    val Gear: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_gear",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 8.6f)
                arcToRelative(3.4f, 3.4f, 0f, true, true, 0f, 6.8f)
                arcToRelative(3.4f, 3.4f, 0f, true, true, 0f, -6.8f)
                moveTo(19.4f, 13.5f)
                lineTo(21f, 12.3f); lineTo(21f, 11.7f); lineTo(19.4f, 10.5f)
                lineTo(18.6f, 8.6f); lineTo(19.2f, 6.7f); lineTo(17.3f, 4.8f); lineTo(15.4f, 5.4f)
                lineTo(13.5f, 4.6f); lineTo(12.3f, 3f); lineTo(11.7f, 3f); lineTo(10.5f, 4.6f)
                lineTo(8.6f, 5.4f); lineTo(6.7f, 4.8f); lineTo(4.8f, 6.7f); lineTo(5.4f, 8.6f)
                lineTo(4.6f, 10.5f); lineTo(3f, 11.7f); lineTo(3f, 12.3f); lineTo(4.6f, 13.5f)
                lineTo(5.4f, 15.4f); lineTo(4.8f, 17.3f); lineTo(6.7f, 19.2f); lineTo(8.6f, 18.6f)
                lineTo(10.5f, 19.4f); lineTo(11.7f, 21f); lineTo(12.3f, 21f); lineTo(13.5f, 19.4f)
                lineTo(15.4f, 18.6f); lineTo(17.3f, 19.2f); lineTo(19.2f, 17.3f); lineTo(18.6f, 15.4f)
                close()
            }
        }.build()
    }

    /** Crisp 5-bar Apple Music audio waveform icon. */
    val Waveform: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_waveform",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 10.5f); lineTo(4f, 13.5f)
                moveTo(8f, 7f); lineTo(8f, 17f)
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(16f, 7.5f); lineTo(16f, 16.5f)
                moveTo(20f, 10.5f); lineTo(20f, 13.5f)
            }
        }.build()
    }

    /** Crisp search magnifier matching Apple Music Search bar & header. */
    val SearchOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_search_outline",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(10.8f, 4.2f)
                arcToRelative(6.6f, 6.6f, 0f, true, true, 0f, 13.2f)
                arcToRelative(6.6f, 6.6f, 0f, true, true, 0f, -13.2f)
                moveTo(15.6f, 15.6f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    /** Clean musical note glyph for Songs rows in Library. */
    val MusicNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "saturn_music_note",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = ink,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.5f, 17.5f); lineTo(9.5f, 6.2f); lineTo(19f, 4.2f); lineTo(19f, 15.5f)
            }
            path(fill = ink) {
                moveTo(9.8f, 17.8f)
                arcToRelative(2.8f, 2.3f, 0f, true, true, -5.6f, 0f)
                arcToRelative(2.8f, 2.3f, 0f, true, true, 5.6f, 0f)
                close()
                moveTo(19.3f, 15.8f)
                arcToRelative(2.8f, 2.3f, 0f, true, true, -5.6f, 0f)
                arcToRelative(2.8f, 2.3f, 0f, true, true, 5.6f, 0f)
                close()
            }
        }.build()
    }

    private fun fontGlyph(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 512f, viewportHeight = 512f,
        ).addPath(pathData = addPathNodes(pathData), fill = ink).build()
}
