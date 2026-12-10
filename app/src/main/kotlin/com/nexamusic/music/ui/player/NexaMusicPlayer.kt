/*
 * NexaMusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Player presentation adapted from the visual structure and motion principles
 * of BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0.
 * Playback, queue, metadata and lyric sources remain NexaMusic-owned.
 */
package com.nexamusic.music.ui.player

import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.room.withTransaction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nexamusic.music.LocalDatabase
import com.nexamusic.music.LocalPlayerConnection
import com.nexamusic.music.ui.component.BottomSheetState
import com.nexamusic.music.ui.component.Lyrics
import com.nexamusic.music.lyrics.LyricsUtils
import com.nexamusic.music.db.entities.LyricsEntity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

@Composable
fun NexaMusicPlayer(
    navController: NavController,
    sheetState: BottomSheetState,
    modifier: Modifier = Modifier,
) {
    val connection = LocalPlayerConnection.current ?: return
    val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
    val currentLyrics by connection.currentLyrics.collectAsState(initial = null)
    val currentSong by connection.currentSong.collectAsState(initial = null)
    val isLiked = currentSong?.song?.takeIf { it.id == metadata?.id }?.liked == true
    val queueWindows by connection.queueWindows.collectAsStateWithLifecycle()
    val currentWindowIndex by connection.currentWindowIndex.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val database = LocalDatabase.current.get()
    var lyricsRequestTrackId by remember { mutableStateOf<String?>(null) }

    // Fetch through NexaMusic's existing lyrics provider when the current track
    // has no usable cached lyrics. Retry a cached NOT_FOUND once per track.
    LaunchedEffect(metadata?.id, currentLyrics) {
        val track = metadata ?: return@LaunchedEffect
        val cachedForTrack = currentLyrics?.takeIf { it.id == track.id }
        val needsLookup = cachedForTrack == null ||
            cachedForTrack.lyrics == LyricsEntity.LYRICS_NOT_FOUND
        if (!needsLookup || lyricsRequestTrackId == track.id) return@LaunchedEffect
        lyricsRequestTrackId = track.id
        delay(500)
        withContext(Dispatchers.IO) {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    com.nexamusic.music.di.LyricsHelperEntryPoint::class.java,
                )
                val fetched = entryPoint.lyricsHelper().getLyrics(track)
                database.withTransaction {
                    val cached = lyrics(track.id).first()
                    if (cached == null || cached.lyrics == LyricsEntity.LYRICS_NOT_FOUND) {
                        upsert(LyricsEntity(track.id, fetched.lyrics, fetched.provider))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A lyrics-provider failure must never interrupt playback or the player UI.
            }
        }
    }

    var position by remember { mutableLongStateOf(connection.player.currentPosition.coerceAtLeast(0L)) }
    var isPlaying by remember { mutableStateOf(connection.player.isPlaying) }
    val playPauseMotion = rememberPlayerPlayPauseMotion(isPlaying = isPlaying, active = true, reduceMotion = reduceMotion)
    val previousSkipMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceMotion)
    val nextSkipMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceMotion)
    var duration by remember { mutableLongStateOf(0L) }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    BackHandler(enabled = showLyrics || showQueue) {
        showLyrics = false
        showQueue = false
    }
    var dragging by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(metadata?.id, sheetState.isCollapsed) {
        if (sheetState.isCollapsed) return@LaunchedEffect
        while (true) {
            val playerDuration = connection.player.duration
            duration = if (playerDuration > 0L && playerDuration != androidx.media3.common.C.TIME_UNSET) {
                playerDuration
            } else {
                (metadata?.duration?.coerceAtLeast(0)?.toLong() ?: 0L) * 1000L
            }
            isPlaying = connection.player.isPlaying
            if (!dragging) {
                position = connection.player.currentPosition.coerceAtLeast(0L)
                scrubValue = position.toFloat()
            }
            delay(if (isPlaying) 120L else 350L)
        }
    }

    val lyricsText = remember(currentLyrics) { currentLyrics?.lyrics?.trim().orEmpty() }
    val lyricLines = remember(lyricsText) {
        if (lyricsText.isBlank() || lyricsText == LyricsEntity.LYRICS_NOT_FOUND) {
            emptyList()
        } else {
            runCatching { LyricsUtils.parseLyrics(lyricsText) }.getOrDefault(emptyList())
        }
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.965f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "nexamusicArtworkScale",
    )
    val artwork = metadata?.thumbnailUrl

    var volume by remember { mutableFloatStateOf(connection.player.volume.coerceIn(0f, 1f)) }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        // BitChord's full-bleed artwork treatment: the cover fills the player,
        // while a separate blurred layer gives the controls readable contrast.
        AnimatedContent(
            targetState = artwork,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                } else {
                    (fadeIn(tween(520)) + scaleIn(
                        initialScale = 1.08f,
                        animationSpec = tween(720, easing = FastOutSlowInEasing),
                    )) togetherWith
                        (fadeOut(tween(420)) + scaleOut(
                            targetScale = 0.94f,
                            animationSpec = tween(620, easing = FastOutSlowInEasing),
                        ))
                }
            },
            label = "bitChordArtworkTrackMix",
        ) { targetArtwork ->
            if (targetArtwork != null) {
                AsyncImage(
                    model = targetArtwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.06f * artworkScale
                            scaleY = 1.06f * artworkScale
                            alpha = 1f
                        },
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x44000000),
                    0.36f to Color(0x33000000),
                    0.62f to Color(0xA6000000),
                    1f to Color(0xF5000000),
                ),
            ),
        )

        if (showLyrics) {
            Box(Modifier.fillMaxSize()) {
                Lyrics(
                    sliderPositionProvider = { position },
                    modifier = Modifier.fillMaxSize(),
                    showLyrics = true,
                )
                IconButton(
                    onClick = { showLyrics = false },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 28.dp, start = 18.dp),
                ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Back to player", tint = Color.White)
                }
            }
        } else if (showQueue) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(WindowInsets.systemBars.asPaddingValues())
                    .padding(horizontal = 22.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showQueue = false }) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Back to player", tint = Color.White)
                    }
                    Text(
                        "UP NEXT",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                    )
                }
                if (queueWindows.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Your queue is empty", color = Color.White.copy(alpha = 0.72f))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = queueWindows,
                            key = { index, window -> "$index-${window.mediaItem.mediaId}" },
                        ) { index, window ->
                            val itemMetadata = window.mediaItem.mediaMetadata
                            val selected = index == currentWindowIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        connection.player.seekTo(index, 0L)
                                        connection.play()
                                        showQueue = false
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = itemMetadata.artworkUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(9.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        itemMetadata.title?.toString().orEmpty().ifBlank { "Unknown title" },
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        itemMetadata.artist?.toString().orEmpty(),
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(WindowInsets.systemBars.asPaddingValues())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                // Compact grabber and source label, matching BitChord's immersive player header.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { sheetState.collapseSoft() }
                        .padding(top = 8.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.82f)),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Playing from NexaMusic",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.weight(1f))

                // Track identity and like action stay anchored above the lyric strip.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Crossfade(
                            targetState = metadata?.id to metadata?.title,
                            animationSpec = tween(260),
                            label = "nexamusicTrackTitle",
                        ) { target ->
                            Text(
                                text = target.second ?: "Unknown title",
                                color = Color.White,
                                fontSize = 23.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(iterations = Int.MAX_VALUE)
                                    .clickable {
                                        metadata?.album?.id?.let { id -> navController.navigate("album/$id") }
                                    },
                            )
                        }
                        Text(
                            text = metadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .basicMarquee(iterations = Int.MAX_VALUE)
                                .clickable {
                                    metadata?.artists?.firstOrNull()?.id?.let { id -> navController.navigate("artist/$id") }
                                },
                        )
                    }
                    IconButton(onClick = connection::toggleLike) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike song" else "Like song",
                            tint = if (isLiked) Color(0xFFFF6B81) else Color.White,
                            modifier = Modifier.size(29.dp),
                        )
                    }
                }

                // BitChord-derived karaoke preview: the shared lyric renderer
                // highlights timestamped words on the frame clock without
                // forcing the full player to recompose on every lyric tick.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clickable { showLyrics = true }
                        .padding(top = 8.dp, bottom = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    PlayerLyricLine(
                        modifier = Modifier.fillMaxWidth(),
                        positionProvider = { position },
                        onOpenLyrics = { showLyrics = true },
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        textColor = Color.White.copy(alpha = 0.94f),
                        isVisible = true,
                        enabledOverride = true,
                    )
                }

                BitChordThinSlider(
                    value = (scrubValue / duration.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                    onValueChange = {
                        dragging = true
                        scrubValue = it * duration.coerceAtLeast(1L).toFloat()
                    },
                    onValueChangeFinished = {
                        val target = scrubValue.roundToLong().coerceAtLeast(0L)
                        connection.seekTo(target)
                        position = target
                        dragging = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        formatNexaPlayerTime(if (dragging) scrubValue.roundToLong() else position),
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 12.sp,
                    )
                    Text(
                        "-${formatNexaPlayerTime((duration - if (dragging) scrubValue.roundToLong() else position).coerceAtLeast(0L))}",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 12.sp,
                    )
                }

                Spacer(Modifier.height(30.dp))
                // BitChord's three-control transport: skip, oversized morphing
                // play/pause, skip. The NexaMusic playback engine remains in charge.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { previousSkipMotion.onTap(); connection.seekToPrevious() }, modifier = Modifier.size(72.dp)) {
                        PlayerSkipGlyph(motion = previousSkipMotion, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(48.dp), previous = true)
                    }
                    IconButton(
                        onClick = {
                            playPauseMotion.onTap()
                            connection.togglePlayPause()
                        },
                        modifier = Modifier.size(82.dp),
                    ) {
                        PlayerPlayPauseGlyph(
                            motion = playPauseMotion,
                            play = Icons.Rounded.PlayArrow,
                            pause = Icons.Rounded.Pause,
                            playPainter = rememberVectorPainter(Icons.Rounded.PlayArrow),
                            pausePainter = rememberVectorPainter(Icons.Rounded.Pause),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(62.dp),
                        )
                    }
                    IconButton(onClick = { nextSkipMotion.onTap(); connection.seekToNext() }, modifier = Modifier.size(72.dp)) {
                        PlayerSkipGlyph(motion = nextSkipMotion, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(48.dp))
                    }
                }

                Spacer(Modifier.height(38.dp))
                // BitChord-style speaker / thin capsule volume row, wired directly
                // to Media3's existing local output volume.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.VolumeDown,
                        contentDescription = "Lower volume",
                        tint = Color.White.copy(alpha = 0.58f),
                        modifier = Modifier.size(20.dp).clickable {
                            volume = (volume - 0.05f).coerceAtLeast(0f)
                            connection.player.volume = volume
                        },
                    )
                    Spacer(Modifier.width(12.dp))
                    BitChordThinSlider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            connection.player.volume = it
                        },
                        modifier = Modifier.weight(1f),
                        activeColor = Color.White.copy(alpha = 0.94f),
                        inactiveColor = Color.White.copy(alpha = 0.28f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        Icons.Rounded.VolumeUp,
                        contentDescription = "Raise volume",
                        tint = Color.White.copy(alpha = 0.58f),
                        modifier = Modifier.size(20.dp).clickable {
                            volume = (volume + 0.05f).coerceAtMost(1f)
                            connection.player.volume = volume
                        },
                    )
                }

                // The bottom action rail mirrors BitChord's lyrics / output /
                // queue placement. Cast opens Android's output picker settings.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showLyrics = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = "Open lyrics",
                            tint = if (lyricLines.isNotEmpty()) Color(0xFFFFA05A) else Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(27.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                            }
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Rounded.Cast, contentDescription = "Audio output settings", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(27.dp))
                    }
                    IconButton(onClick = { showQueue = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.QueueMusic, contentDescription = "Open queue", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(27.dp))
                    }
                }
                Text(
                    "This phone",
                    color = Color.White.copy(alpha = 0.46f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

private fun formatNexaPlayerTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
