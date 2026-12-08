/**
 * BitChord-inspired current-line preview for NexaMusic's Apple Music player.
 *
 * Keeps the live lyric strip lightweight: only the active line is composed,
 * while word-timed lyrics receive a moving karaoke highlight.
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.nexamusic.music.lyrics.LyricsEntry

@Composable
internal fun BitChordLyricPreview(
    lines: List<LyricsEntry>,
    positionMs: Long,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lines.isEmpty()) return

    val activeLine = remember(lines, positionMs) {
        lines.lastOrNull { it.time <= positionMs } ?: lines.firstOrNull()
    } ?: return

    AnimatedContent(
        targetState = activeLine.time to activeLine.text,
        contentKey = { it.first },
        transitionSpec = {
            (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 4 })
                .togetherWith(fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 5 })
        },
        label = "bitChordCurrentLyric",
        modifier = modifier.fillMaxWidth(),
    ) { target ->
        val line = remember(lines, target.first, target.second) {
            lines.firstOrNull { it.time == target.first && it.text == target.second }
        }
        val lyricText = remember(line, positionMs, activeColor, inactiveColor) {
            val entry = line
            if (entry == null) {
                buildAnnotatedString { append(target.second) }
            } else {
                buildAnnotatedString {
                    val words = entry.words.orEmpty()
                    if (words.isEmpty()) {
                        pushStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.SemiBold))
                        append(entry.text)
                        pop()
                    } else {
                        var cursor = 0
                        var matchedWords = 0
                        words.forEach { word ->
                            val token = word.text.trim()
                            if (token.isEmpty()) return@forEach
                            val start = entry.text.indexOf(token, cursor)
                            if (start < 0) return@forEach

                            append(entry.text.substring(cursor, start))
                            val end = start + token.length
                            val startMs = (word.startTime * 1000.0).toLong()
                            val endMs = (word.endTime * 1000.0).toLong().coerceAtLeast(startMs + 1L)
                            val progress = ((positionMs - startMs).toFloat() / (endMs - startMs))
                                .coerceIn(0f, 1f)
                            val wordColor = when {
                                positionMs >= endMs -> activeColor
                                positionMs <= startMs -> inactiveColor
                                else -> lerp(inactiveColor, activeColor, progress)
                            }
                            pushStyle(
                                SpanStyle(
                                    color = wordColor,
                                    fontWeight = if (progress > 0f) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            )
                            append(token)
                            pop()
                            cursor = end
                            matchedWords++
                        }
                        if (cursor < entry.text.length) append(entry.text.substring(cursor))
                        if (matchedWords == 0) {
                            clear()
                            pushStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.SemiBold))
                            append(entry.text)
                            pop()
                        }
                    }
                }
            }
        }

        Text(
            text = lyricText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        )
    }
}
