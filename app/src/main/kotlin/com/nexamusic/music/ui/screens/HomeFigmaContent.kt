/**
 * NexaMusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nexamusic.music.ui.screens

import com.nexamusic.music.ui.utils.plusStart
import com.nexamusic.music.ui.utils.bleedStart
import com.nexamusic.music.ui.component.sf
import com.nexamusic.music.ui.component.SymbolIcon
import com.nexamusic.music.ui.icons.NexaMusicIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFMusicNote
import com.composables.sfsymbols.monochrome.SFXmark
import com.nexamusic.music.R
import com.nexamusic.music.models.MediaMetadata
import com.nexamusic.music.ui.component.LocalItemPrefs
import com.nexamusic.music.ui.component.NavigationTitle
import com.nexamusic.music.ui.component.YouTubeGridItem
import com.nexamusic.music.ui.component.shapes.ContinuousRoundedRectangle
import com.nexamusic.music.ui.ios.compat.AppTheme
import com.nexamusic.music.ui.ios.compat.Icon
import com.nexamusic.music.ui.ios.compat.Text
import com.nexamusic.music.ui.ios.foundation.IosTheme
import com.nexamusic.music.ui.screens.library.apple.Cover
import com.nexamusic.music.ui.theme.LocalPageMetrics
import com.nexamusic.music.ui.utils.rememberGridSpacing
import com.nexamusic.music.ui.utils.sharedArtworkSource
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem

/** Builds the home feed with its header and music recommendation rails. */
internal fun LazyListScope.figmaHomeContent(
    deps: HomeSectionDeps,
    mediaMetadata: State<MediaMetadata?>,
    isPlaying: State<Boolean>,
    topPicks: List<YTItem>,
    topPicksTitle: String,
    newReleaseAlbums: List<AlbumItem>,
    newReleaseTitle: String,
    trending: List<YTItem>,
    trendingTitle: String,
) {
    figmaRail(
        deps = deps,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        key = "top_picks",
        title = topPicksTitle,
        route = "charts_screen",
        items = topPicks,
        hero = true,
    )
    figmaRail(
        deps = deps,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        key = "new_albums",
        title = newReleaseTitle,
        route = "new_release",
        items = newReleaseAlbums,
    )
    figmaRail(
        deps = deps,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        key = "trending",
        title = trendingTitle,
        route = "charts_screen",
        items = trending,
    )
}

/** Adds a titled horizontal rail; Top Picks can use the larger hero layout. */
internal fun LazyListScope.figmaRail(
    deps: HomeSectionDeps,
    mediaMetadata: State<MediaMetadata?>,
    isPlaying: State<Boolean>,
    key: String,
    title: String,
    route: String,
    items: List<YTItem>,
    hero: Boolean = false,
) {
    if (items.isEmpty()) return
    if (!hero && items.isSongShelf()) {
        item(key = "${key}_title", contentType = "section_title") {
            NavigationTitle(
                title = title,
                modifier = Modifier.animateItem(),
                onClick = { deps.navController.navigate(route) },
            )
        }
        shelfList(key = "${key}_list", deps = deps, entries = items.distinctBy { it.id }.map { it.toShelfEntry(deps) })
        return
    }
    if (!hero) {
        item(key = "${key}_title", contentType = "section_title") {
            NavigationTitle(
                title = title,
                modifier = Modifier.animateItem(),
                onClick = { deps.navController.navigate(route) },
            )
        }
    }
    item(key = "${key}_list", contentType = if (hero) "hero_rail" else "rail") {
        // Compensate for tile padding so covers keep their intended size, gap, and edge inset.
        val gs = rememberGridSpacing()
        val prefs = LocalItemPrefs.current
        val railState = rememberLazyListState()
        Column(Modifier.animateItem()) {
        if (hero) {
            // Keep the hero title close to the cards without regular section spacing.
            CompositionLocalProvider(
                LocalPageMetrics provides LocalPageMetrics.current.copy(gutter = 16.dp, headerTop = 0.dp, headerBottom = 4.dp),
            ) {
                NavigationTitle(
                    title = title,
                    onClick = { deps.navController.navigate(route) },
                )
            }
        }
        // Add the tile's horizontal padding to keep the cover itself 154.dp wide.
        CompositionLocalProvider(LocalItemPrefs provides prefs.copy(gridCardHeightOverrideDp = (154.dp + gs).value.toInt())) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Match Windows Top Picks: portrait cards occupy 60% of the available
                // rail width, capped at 280dp, with a 3:4 artwork ratio.
                val topPickCardWidth = minOf(maxWidth * 0.60f, 280.dp)
                LazyRow(
                    state = railState,
                    contentPadding = PaddingValues(
                        horizontal = if (hero) 16.dp else (20.dp - gs / 2).coerceAtLeast(0.dp),
                    ).plusStart(deps.sideInset),
                    horizontalArrangement = Arrangement.spacedBy(if (hero) 14.dp else (14.dp - gs).coerceAtLeast(0.dp)),
                    modifier = Modifier.fillMaxWidth().bleedStart(deps.sideInset),
                ) {
                    items(items, key = { it.id }, contentType = { if (hero) "figma_hero" else "figma_card" }) { item ->
                        HomePopMenu(
                            pop = HomePop.Yt(item),
                            deps = deps,
                            thumbnailUrl = item.thumbnail,
                            title = item.title,
                            subtitle = item.shelfSubtitle(),
                            onClick = { deps.openYtItem(item) },
                            modifier = Modifier.animateItem(),
                        ) {
                            if (hero) {
                                FigmaTopPickCard(item = item, modifier = Modifier.width(topPickCardWidth))
                            } else {
                                YouTubeGridItem(
                                    item = item,
                                    isActive = item.id == mediaMetadata.value?.id,
                                    isPlaying = isPlaying.value && item.id == mediaMetadata.value?.id,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Apple Music Home's "Transfer music" card: 16dp from the edges, 20dp continuous
 * corners on secondarySystemBackground, red glyph + 15sp body, a 24dp grey close
 * disc top-right and a full-width tinted "Get Started" capsule underneath.
 */
@Composable
internal fun HomeSignInCard(onGetStarted: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = IosTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(ContinuousRoundedRectangle(20.dp))
            .background(colors.secondarySystemBackground)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(imageVector = NexaMusicIcons.MusicNote, contentDescription = null, tint = colors.systemRed, modifier = Modifier.padding(top = 8.dp).padding(6.dp).size(44.dp))
            Text(
                text = stringResource(R.string.home_sign_in_card_body),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                letterSpacing = (-0.23).sp,
                fontWeight = FontWeight.Medium,
                color = colors.label,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, top = 8.dp, end = 8.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.tertiarySystemFill)
                    .clickable(onClick = onDismiss),
            ) {
                SymbolIcon(symbol = sf("SFXmark"), contentDescription = stringResource(R.string.dismiss), size = 10.dp, tint = colors.secondaryLabel)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(end = 4.dp)
                .fillMaxWidth()
                .height(44.dp)
                .clip(ContinuousRoundedRectangle(12.dp))
                .background(colors.accent.copy(alpha = 0.12f))
                .clickable(onClick = onGetStarted),
        ) {
            Text(
                text = stringResource(R.string.get_started),
                fontSize = 15.sp,
                letterSpacing = (-0.23).sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
            )
        }
    }
}

/**
 * Top Picks card with artwork reflected in a frosted footer and centered overlay text.
 */
@Composable
internal fun FigmaTopPickCard(
    item: YTItem,
    modifier: Modifier = Modifier,
) {
    FigmaTopPickCard(
        thumbnail = item.thumbnail,
        title = item.title,
        label = when (item) {
            is SongItem -> item.artists.firstOrNull()?.name
            is AlbumItem -> item.artists?.firstOrNull()?.name
            is PlaylistItem -> item.author?.name
            is ArtistItem -> null
        },
        detail = when (item) {
            is AlbumItem -> item.year?.toString()
            is SongItem -> item.album?.name
            else -> null
        },
        // A song opens its album, so it claims the album's id for the cover flight.
        artworkKey = if (item is SongItem) item.album?.id else item.id,
        modifier = modifier,
    )
}

@Composable
internal fun FigmaTopPickCard(
    thumbnail: String?,
    title: String,
    label: String?,
    detail: String?,
    artworkKey: String?,
    modifier: Modifier = Modifier,
) {
    // Windows Top Picks uses a 12dp Android card corner, not the older oversized Figma radius.
    val shape = RoundedCornerShape(12.dp)
    val context = LocalContext.current
    val request = remember(thumbnail) {
        ImageRequest.Builder(context).data(thumbnail).crossfade(false).build()
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.16f),
                )
                .clip(shape),
        ) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.thumbnail_fallback),
                error = painterResource(R.drawable.thumbnail_fallback),
                modifier = Modifier
                    .sharedArtworkSource(artworkKey, thumbnail)
                    .fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.42f to Color.Transparent,
                            0.72f to Color.Black.copy(alpha = 0.48f),
                            1f to Color.Black.copy(alpha = 0.84f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!label.isNullOrBlank()) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        letterSpacing = (-0.08).sp,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = title,
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    letterSpacing = (-0.23).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        letterSpacing = (-0.08).sp,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
