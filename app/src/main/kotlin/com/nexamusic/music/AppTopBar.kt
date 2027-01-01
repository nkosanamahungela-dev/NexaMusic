/**
 * NexaMusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nexamusic.music

import com.nexamusic.music.ui.component.sf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.navigation.NavHostController
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFChartBar
import com.composables.sfsymbols.monochrome.SFClock
import com.composables.sfsymbols.monochrome.SFPlus
import com.nexamusic.music.R
import com.nexamusic.music.ui.component.AccountAvatar
import com.nexamusic.music.ui.component.NexaMusicLogo
import com.nexamusic.music.ui.component.CreatePlaylistDialog
import com.nexamusic.music.ui.component.FrostedTopBar
import com.nexamusic.music.ui.component.GlassCircleButton
import com.nexamusic.music.ui.component.TopFadeBlur
import com.nexamusic.music.ui.component.rememberAppBackgroundTint
import com.nexamusic.music.ui.component.backdrop.Backdrop
import com.nexamusic.music.ui.ios.component.IosGlyph
import com.nexamusic.music.ui.ios.compat.DropdownMenu
import com.nexamusic.music.ui.ios.compat.DropdownMenuItem
import com.nexamusic.music.ui.ios.compat.IosMenuDivider
import com.nexamusic.music.ui.ios.compat.AppTheme
import com.nexamusic.music.ui.ios.compat.Text
import com.nexamusic.music.ui.ios.compat.menuTrigger
import com.nexamusic.music.ui.ios.foundation.IosGlassSpec
import com.nexamusic.music.ui.ios.foundation.iosGlass
import com.nexamusic.music.ui.screens.Screens
import com.nexamusic.music.ui.theme.LocalAccentTextColor
import com.nexamusic.music.ui.theme.SfProFontFamily
import com.nexamusic.music.ui.theme.isHueless
import dev.chrisbanes.haze.HazeState

/** The persistent top bar: edge blur plus the large title and the library/profile actions. */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun AppTopBar(
    visible: Boolean,
    showRail: Boolean,
    startInset: Dp,
    hazeState: HazeState,
    backdrop: Backdrop?,
    cutoutInsets: WindowInsets,
    statusBarTop: Dp,
    effectiveRoute: String?,
    titleRes: Int?,
    accountImageUrl: String?,
    accountName: String,
    navController: NavHostController,
    onAccountClick: () -> Unit,
    chromeVisible: Boolean = visible,
) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(durationMillis = 300)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200))
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Keep the blur fixed during scrolling; route visibility controls when it hides.
                TopFadeBlur(
                    hazeState = hazeState,
                    pageColor = rememberAppBackgroundTint(
                        AppTheme.colorScheme.background
                    ),
                    backdrop = backdrop,
                    startFade = if (showRail) startInset else 0.dp,
                )
                // Titles/wordmark stay neutral per theme; only hero-tinted
                // screens keep the artwork-derived accent text.
                val topBarAmbient = LocalAmbientBackgroundColor.current.value
                val topBarTitleColor = if (topBarAmbient.isSpecified && !topBarAmbient.isHueless()) {
                    LocalAccentTextColor.current
                } else {
                    AppTheme.colorScheme.onSurface
                }
                if (chromeVisible) FrostedTopBar(
                    // The blur above spans the full width; only the content clears the side bar and cutouts.
                    modifier = Modifier
                        .windowInsetsPadding(cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End))
                        .padding(start = startInset)
                        .padding(top = if (showRail) 0.dp else {
                            val titleTop = when (effectiveRoute) { Screens.Library.route -> 61.dp; Screens.Home.route -> 8.dp; else -> 62.dp }
                            maxOf(statusBarTop, titleTop) - statusBarTop
                        }),
                    leadingInset = if (showRail) 12.dp else 16.dp,
                    largeTitle = !showRail && effectiveRoute != Screens.Home.route,
                    leading = {
                        if (effectiveRoute == Screens.Home.route) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexaMusicLogo(size = 38.dp)
                                Spacer(Modifier.width(14.dp))
                                ReplayYearAnimatedBadge()
                            }
                        } else {
                            // SF Pro Text is wider than Apple's Display face at this size.
                            Text(
                                text = titleRes?.let { stringResource(it) } ?: "",
                                style = AppTheme.typography.titleLarge.copy(
                                    fontFamily = SfProFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 34.sp,
                                    lineHeight = 41.sp,
                                    letterSpacing = (-0.6).sp,
                                ),
                                color = topBarTitleColor,
                                maxLines = 1,
                                modifier = if (showRail) Modifier else Modifier.height(41.dp),
                            )
                        }
                    },
                    actions = {
                        if (effectiveRoute == Screens.Library.route) {
                            LibraryTopBarActions(navController)
                        } else {
                            GlassCircleButton(size = 44.dp, applyAdditiveChrome = false, forceFlat = true, onClick = onAccountClick) {
                                BadgedBox(badge = {}) {
                                    AccountAvatar(
                                        accountImageUrl, accountName,
                                        description = stringResource(R.string.account),
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
}

@Composable
private fun LibraryTopBarActions(navController: NavHostController) {
    var menuExpanded by remember {
        mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .iosGlass(shape = CircleShape, spec = IosGlassSpec.Control, interactive = true)
                .menuTrigger { menuExpanded = true },
        ) {
            IosGlyph(
                symbol = sf("ellipsis"),
                tint = AppTheme.colorScheme.onSurface,
                box = 22.dp,
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_playlist_ellipsis)) },
                leadingIcon = {
                    IosGlyph(sf("SFPlus"), AppTheme.colorScheme.onSurface, 19.dp, enterOnly = true)
                },
                onClick = {
                    menuExpanded = false
                    showCreatePlaylist = true
                },
            )
            IosMenuDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history)) },
                leadingIcon = {
                    IosGlyph(sf("SFClock"), AppTheme.colorScheme.onSurface, 19.dp, enterOnly = true)
                },
                onClick = {
                    menuExpanded = false
                    navController.navigate("history")
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.stats)) },
                leadingIcon = {
                    IosGlyph(sf("SFChartBar"), AppTheme.colorScheme.onSurface, 19.dp, enterOnly = true)
                },
                onClick = {
                    menuExpanded = false
                    navController.navigate("stats")
                },
            )
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(onDismiss = { showCreatePlaylist = false })
    }

    Spacer(Modifier.width(8.dp))
}


/**
 * Replay badge adapted from BitChord's ReplayYearButton motion.
 * NexaMusic keeps its existing badge colours and navigation action.
 */
@Composable
private fun ReplayYearAnimatedBadge() {
    val glyphs = "REPLAY'26"
    val rollIn = remember { Animatable(0f) }
    val rollOut = remember { Animatable(0f) }
    val inEnd = glyphs.length * REPLAY_GLYPH_STAGGER + REPLAY_GLYPH_MS + REPLAY_PLAY_MS
    val outEnd = glyphs.length * REPLAY_OUT_STAGGER + REPLAY_OUT_MS

    androidx.compose.runtime.LaunchedEffect(glyphs) {
        rollOut.snapTo(0f)
        rollIn.snapTo(0f)
        rollIn.animateTo(inEnd, tween(inEnd.toInt(), easing = LinearEasing))
        while (true) {
            delay(REPLAY_LOOP_PAUSE_MS)
            rollOut.animateTo(outEnd, tween(outEnd.toInt(), easing = LinearEasing))
            rollIn.snapTo(0f)
            rollOut.snapTo(0f)
            rollIn.animateTo(inEnd, tween(inEnd.toInt(), easing = LinearEasing))
        }
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF3431A5))
            .clipToBounds()
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        glyphs.forEachIndexed { index, character ->
            val from = if (index % 2 == 0) -1f else 1f
            Text(
                text = character.toString(),
                style = AppTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val span = size.height + 4.dp.toPx()
                    val p = replayWindow(rollIn.value, index * REPLAY_GLYPH_STAGGER, REPLAY_GLYPH_MS)
                    val q = replayWindow(rollOut.value, index * REPLAY_OUT_STAGGER, REPLAY_OUT_MS)
                    translationY = from * span * (1f - replayBackOut(p)) - from * span * q * q
                },
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = "›",
            style = AppTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer {
                val p = replayWindow(
                    rollIn.value,
                    glyphs.length * REPLAY_GLYPH_STAGGER + REPLAY_GLYPH_MS / 2f,
                    REPLAY_PLAY_MS,
                )
                val q = replayWindow(rollOut.value, 0f, REPLAY_OUT_MS)
                val scale = (0.6f + 0.4f * replayBackOut(p)) * (1f - q)
                scaleX = scale
                scaleY = scale
                alpha = (p * 2f).coerceAtMost(1f) * (1f - q)
            },
        )
    }
}

private fun replayWindow(time: Float, start: Float, duration: Float): Float =
    ((time - start) / duration).coerceIn(0f, 1f)

private fun replayBackOut(value: Float): Float {
    val c1 = 1.9f
    val c3 = c1 + 1f
    val shifted = value - 1f
    return 1f + c3 * shifted * shifted * shifted + c1 * shifted * shifted
}

private const val REPLAY_GLYPH_STAGGER = 45f
private const val REPLAY_GLYPH_MS = 380f
private const val REPLAY_PLAY_MS = 300f
private const val REPLAY_OUT_STAGGER = 30f
private const val REPLAY_OUT_MS = 240f
private const val REPLAY_LOOP_PAUSE_MS = 5_000L
