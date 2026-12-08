/**
 * NexaMusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors.
 *
 * Adapted for NexaMusic from the BitChord now-playing lyric-strip approach.
 * BitChord is licensed under GPL-3.0; this adaptation keeps the same license.
 */
package com.nexamusic.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexamusic.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.nexamusic.music.lyrics.LyricsEntry
import com.nexamusic.music.lyrics.LyricsUtils

/**
 * A compact, live lyric line below the artist credits.
 *
 * Timed LRC and word-synced lyrics follow the same millisecond playhead as the
 * seek bar. Untimed lyrics remain a useful, static preview instead of pretending
 * that unsynchronised lines have accurate timestamps.
 */
@Composable
internal fun BitChordLyricPreview(
    lyrics: String?,
    trackKey: String?,
    positionMs: Long,
    textColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = remember(trackKey, lyrics) {
        val source = lyrics?.trim().orEmpty()
        when {
            source.isBlank() || source == LYRICS_NOT_FOUND -> emptyList()
            source.startsWith("[") -> LyricsUtils.parseLyrics(source)
            else -> source.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { index, line -> LyricsEntry(index * 100L, line) }
                .toList()
        }
    }
    if (lines.isEmpty()) return

    val hasTimestamps = remember(lyrics) { lyrics?.trim()?.startsWith("[") == true }
    val activeIndex = remember(lines, positionMs, hasTimestamps) {
        if (!hasTimestamps) 0
        else lines.indexOfLast { it.time <= positionMs }.coerceAtLeast(0)
    }
    val activeLine = lines.getOrNull(activeIndex) ?: return

    AnimatedContent(
        targetState = activeLine,
        transitionSpec = {
            (fadeIn(tween(190)) + slideInVertically(tween(220)) { it / 3 })
                .togetherWith(fadeOut(tween(130)) + slideOutVertically(tween(180)) { -it / 3 })
        },
        label = "bitchordCurrentLyric",
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) { line ->
        val lyricText = remember(line, positionMs, textColor, accentColor) {
            val words = line.words.orEmpty()
            if (words.isEmpty()) {
                buildAnnotatedString {
                    pushStyle(SpanStyle(color = textColor, fontWeight = FontWeight.Medium))
                    append(line.text)
                    pop()
                }
            } else {
                buildAnnotatedString {
                    words.forEachIndexed { index, word ->
                        if (index > 0) append(" ")
                        val startMs = (word.startTime * 1000.0).toLong()
                        val endMs = (word.endTime * 1000.0).toLong().coerceAtLeast(startMs + 1L)
                        val progress = when {
                            positionMs <= startMs -> 0f
                            positionMs >= endMs -> 1f
                            else -> ((positionMs - startMs).toFloat() / (endMs - startMs))
                                .coerceIn(0f, 1f)
                        }
                        withStyle(
                            SpanStyle(
                                color = lerp(textColor.copy(alpha = 0.62f), accentColor, progress),
                                fontWeight = if (progress > 0f) FontWeight.Bold else FontWeight.Medium,
                            )
                        ) {
                            append(word.text)
                        }
                    }
                }
            }
        }
        Text(
            text = lyricText,
            color = textColor,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
