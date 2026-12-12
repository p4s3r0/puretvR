package com.puretv.twitch.desktop.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import com.puretv.twitch.desktop.ui.components.AnimatedReveal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.puretv.twitch.core.model.StreamInfo
import com.puretv.twitch.core.playback.FlipOrigin
import com.puretv.twitch.core.vod.WatchProgress
import com.puretv.twitch.desktop.data.WatchProgressStore
import com.puretv.twitch.desktop.ui.FollowCardState
import com.puretv.twitch.desktop.ui.HomeViewModel
import com.puretv.twitch.desktop.ui.VodLaunch
import com.puretv.twitch.desktop.ui.components.Avatar
import com.puretv.twitch.desktop.ui.components.CoverImage
import com.puretv.twitch.desktop.ui.components.EditorialEmptyState
import com.puretv.twitch.desktop.ui.components.ExpressiveButton
import com.puretv.twitch.desktop.ui.components.ExpressiveButtonSize
import com.puretv.twitch.desktop.ui.components.ExpressiveCard
import com.puretv.twitch.desktop.ui.components.ExpressiveIcons
import com.puretv.twitch.desktop.ui.components.FollowButton
import com.puretv.twitch.desktop.ui.components.FollowControl
import com.puretv.twitch.desktop.ui.components.LivePill
import com.puretv.twitch.desktop.ui.components.SectionHeading
import com.puretv.twitch.desktop.ui.components.StreamCardSkeleton
import com.puretv.twitch.desktop.ui.components.expressiveClickable
import com.puretv.twitch.desktop.ui.components.formatViewerCount
import com.puretv.twitch.desktop.ui.components.prewarmStreamOnHover
import com.puretv.twitch.desktop.ui.components.rememberFollowControl
import com.puretv.twitch.desktop.ui.rememberDesktopViewModel
import com.puretv.twitch.desktop.ui.components.channelWindowMenu
import com.puretv.twitch.desktop.ui.theme.PureTvMotion
import com.puretv.twitch.desktop.ui.theme.PureTvTheme
import com.puretv.twitch.desktop.ui.theme.StaggerLedger
import com.puretv.twitch.desktop.ui.theme.staggerIn
import com.puretv.twitch.desktop.ui.theme.PureTvType
import org.koin.core.Koin

/** The featured stream and live directory share one lazy grid with the optional shelves. */
@Composable
fun HomeContent(
    koin: Koin,
    onOpenChannel: (String) -> Unit,
    onWatchLive: (String) -> Unit,
    onResumeVod: (VodLaunch) -> Unit,
    onOpenCategory: (gameId: String, gameName: String) -> Unit,
    onOpenBrowse: () -> Unit,
) {
    val viewModel = rememberDesktopViewModel { koin.get<HomeViewModel>() }
    val state by viewModel.state.collectAsState()

    val flipOrigin = remember { koin.get<FlipOrigin>() }
    val watchStore = remember { koin.get<WatchProgressStore>() }
    val progressMap by watchStore.progress.collectAsState()
    val continueItems = remember(progressMap) { watchStore.continueWatching() }

    val stagger = remember { StaggerLedger() }
    val categories = remember(state.topStreams) { state.topStreams.map { it.gameName }.filter { it.isNotBlank() }.distinct().take(6) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val category = selectedCategory?.takeIf { it in categories }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(218.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "home_heading", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Home", style = MaterialTheme.typography.titleLarge)
                if (categories.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(listOf<String?>(null) + categories) { name ->
                            HomeCategory(name ?: "All", category == name) { selectedCategory = name }
                        }
                    }
                }
            }
        }
        // Every section is keyed and animated as a lazy item, so loading → content is a
        // cross-fade: the skeletons fade out where they stood while the sections fade in,
        // and a shelf that turns up later (continue watching, follows) eases the rest down
        // instead of shoving it.
        when {
            state.isLoading -> {
                item(key = "loading_heading", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeading(title = "Live now", modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = PureTvMotion.itemFadeOut()))
                }
                gridItems(List(8) { it }, key = { "skeleton_$it" }) {
                    StreamCardSkeleton(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = PureTvMotion.itemFadeOut()))
                }
            }

            else -> {
                val hero = if (category == null) featuredStream(state.following, state.topStreams) else null
                if (hero != null) {
                    item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                        // A new spotlight (a follow went live, the top stream changed) cross-fades
                        // in place rather than swapping under the cursor.
                        AnimatedContent(
                            targetState = hero,
                            contentKey = { it.login },
                            transitionSpec = { PureTvMotion.contentSwap() },
                            label = "homeHero",
                            modifier = sectionMotion(),
                        ) { shown ->
                            // The same follow state the channel page and stream header use.
                            val follow = rememberFollowControl(koin, shown.userId, shown.login, shown.userName)
                            HomeHero(
                                hero = shown,
                                follow = follow,
                                onWatch = {
                                    flipOrigin.record(emptyList()) // flips use the live follows
                                    onWatchLive(shown.login)
                                },
                            )
                        }
                    }
                }

                val liveStreams = state.topStreams.filter { stream ->
                    stream.userLogin != hero?.login && (category == null || stream.gameName == category)
                }
                if (liveStreams.isNotEmpty()) {
                    item(key = "live_heading", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            if (hero == null) "Live channels" else "More live channels",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = sectionMotion(),
                        )
                    }
                    gridItemsIndexed(liveStreams, key = { _, it -> "live_${it.id}" }) { index, stream ->
                        StreamGridCard(
                            channelName = stream.userName,
                            avatarUrl = null,
                            isLive = true,
                            thumbnailUrl = sizedThumbUrl(stream.thumbnailUrl, 440, 248),
                            viewerCount = stream.viewerCount,
                            game = stream.gameName,
                            title = stream.title,
                            onClick = {
                                // PageUp/PageDown in the player flip through this row.
                                flipOrigin.record(liveStreams.map { it.userLogin })
                                onWatchLive(stream.userLogin)
                            },
                            // staggerIn owns the entrance; the item's own fade-in would fade it twice.
                            modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = PureTvMotion.itemPlacement(), fadeOutSpec = PureTvMotion.itemFadeOut())
                                .staggerIn(index, stream.id, stagger).prewarmStreamOnHover(stream.userLogin).channelWindowMenu(stream.userLogin, true),
                        )
                    }
                } else if (hero == null && state.following.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Box(sectionMotion()) {
                            when {
                                state.isLoggedIn -> EditorialEmptyState(
                                    kicker = "Nothing live",
                                    title = "No live streams right now",
                                    message = "Your session may have expired. Try signing in again from the Account tab.",
                                )
                                state.loadFailed -> EditorialEmptyState(
                                    kicker = "Live now",
                                    title = "Couldn't load live channels",
                                    message = "Check your connection and try again.",
                                    actionLabel = "Retry",
                                    onAction = { viewModel.refresh() },
                                )
                                else -> EditorialEmptyState(
                                    kicker = "Nothing live",
                                    title = "No live streams right now",
                                    message = "Check back in a moment.",
                                    actionLabel = "Refresh",
                                    onAction = { viewModel.refresh() },
                                )
                            }
                        }
                    }
                }

                if (category == null && continueItems.isNotEmpty()) {
                    item(key = "continue", span = { GridItemSpan(maxLineSpan) }) {
                        Column(sectionMotion().padding(top = 4.dp)) {
                            SectionHeading(title = "Continue watching")
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().height(174.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(continueItems, key = { _, p -> p.vodId }) { index, p ->
                                    ContinueWatchingCard(
                                        progress = p,
                                        width = continueCardWidth(index),
                                        onClick = { onResumeVod(VodLaunch(p.vodId, p.channelLogin, p.title, p.thumbnailUrl)) },
                                        onRemove = { watchStore.remove(p.vodId) },
                                        // Removing a card fades it out while the rest slide over.
                                        modifier = Modifier.animateItem(PureTvMotion.itemFadeIn(), PureTvMotion.itemPlacement(), PureTvMotion.itemFadeOut()),
                                    )
                                }
                            }
                        }
                    }
                }

                if (category == null && state.following.isNotEmpty()) {
                    item(key = "following", span = { GridItemSpan(maxLineSpan) }) {
                        Column(sectionMotion().padding(top = 4.dp)) {
                            SectionHeading(title = "From channels you follow")
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.following, key = { "fav_${it.login}" }) { ch ->
                                    StreamGridCard(
                                        channelName = ch.displayName,
                                        avatarUrl = ch.avatarUrl.takeIf { it.isNotBlank() },
                                        isLive = ch.isLive,
                                        thumbnailUrl = if (ch.isLive) sizedThumbUrl(ch.thumbnailUrl, 440, 248) else null,
                                        viewerCount = ch.viewerCount,
                                        game = ch.gameName,
                                        title = ch.title,
                                        onClick = {
                                            flipOrigin.record(emptyList()) // flips use the live follows
                                            if (ch.isLive) onWatchLive(ch.login) else onOpenChannel(ch.login)
                                        },
                                        modifier = Modifier
                                            .animateItem(PureTvMotion.itemFadeIn(), PureTvMotion.itemPlacement(), PureTvMotion.itemFadeOut())
                                            .width(218.dp).prewarmStreamOnHover(ch.login, live = ch.isLive).channelWindowMenu(ch.login, ch.isLive),
                                    )
                                }
                            }
                        }
                    }
                }

                if (category == null && !state.isLoggedIn && state.topGames.isNotEmpty()) {
                    item(key = "games", span = { GridItemSpan(maxLineSpan) }) {
                        Column(sectionMotion().padding(top = 4.dp)) {
                            SectionHeading(title = "Popular categories", actionLabel = "See all", onAction = onOpenBrowse)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.topGames, key = { "game_${it.id}" }) { game ->
                                    GameTile(
                                        name = game.name,
                                        boxArtUrl = game.boxArtUrl,
                                        onClick = { onOpenCategory(game.id, game.name) },
                                        gameId = game.id,
                                        modifier = Modifier.width(110.dp),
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

/** A full-width Home section: fades in when it arrives after the first layout, and eases when others push it. */
private fun LazyGridItemScope.sectionMotion(): Modifier =
    Modifier.animateItem(PureTvMotion.itemFadeIn(), PureTvMotion.itemPlacement(), PureTvMotion.itemFadeOut())

private data class Featured(
    val login: String,
    // Real Twitch channel id: the follow button asks Twitch about it and saves it
    // with a PureTV follow.
    val userId: String,
    val userName: String,
    val title: String,
    val gameName: String,
    val viewerCount: Int,
    val imageUrl: String?,
    val followed: Boolean,
)

/** Prefer the first followed channel that's live; else the top live stream. */
private fun featuredStream(following: List<FollowCardState>, top: List<StreamInfo>): Featured? {
    following.firstOrNull { it.isLive }?.let { f ->
        return Featured(
            login = f.login,
            userId = f.userId,
            userName = f.displayName,
            title = f.title.ifBlank { f.displayName },
            gameName = f.gameName,
            viewerCount = f.viewerCount,
            imageUrl = sizedThumbUrl(f.thumbnailUrl, 1280, 720),
            followed = true,
        )
    }
    top.firstOrNull()?.let { s ->
        return Featured(
            login = s.userLogin,
            userId = s.userId,
            userName = s.userName,
            title = s.title.ifBlank { s.userName },
            gameName = s.gameName,
            viewerCount = s.viewerCount,
            imageUrl = sizedThumbUrl(s.thumbnailUrl, 1280, 720),
            followed = false,
        )
    }
    return null
}

@Composable
private fun HomeCategory(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = PureTvTheme.colors
    val shapes = PureTvTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.expressiveClickable(
            interaction = interaction,
            onClick = onClick,
            restRadius = shapes.sm,
            hoverRadius = shapes.sm,
            color = if (selected) c.secondaryContainer else c.surface,
            hoverColor = if (selected) c.secondaryContainer else c.surfaceHigh,
            borderWidth = 1.dp,
            borderColor = if (selected) c.primary else c.outlineVariant,
        ).height(28.dp).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) c.onSecondaryContainer else c.onSurfaceVariant)
    }
}

@Composable
private fun HomeHero(hero: Featured, follow: FollowControl?, onWatch: () -> Unit) {
    val c = PureTvTheme.colors
    val shapes = PureTvTheme.shapes
    Row(
        Modifier.fillMaxWidth().clip(shapes.heroShape).border(1.dp, c.outlineVariant, shapes.heroShape)
            .background(c.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1.35f).height(160.dp)) {
            CoverImage(hero.imageUrl, hero.userName, hero.title, Modifier.matchParentSize())
            LivePill(modifier = Modifier.align(Alignment.TopStart).padding(7.dp), height = 20.dp)
        }
        Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(hero.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${hero.userName} · ${formatViewerCount(hero.viewerCount)} viewers",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Button(
                        onClick = onWatch,
                        shape = shapes.smShape,
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(ExpressiveIcons.Play, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Watch stream", style = MaterialTheme.typography.labelMedium)
                    }
                }
                item { FollowButton(follow, size = ExpressiveButtonSize.Small) }
            }
            AnimatedReveal(follow?.message) { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

/**
 * A resume card whose [width] tapers by shelf position (see [continueCardWidth]):
 * the widest carries a title, meta line and progress bar; the narrowest is art
 * and a bare progress sliver. The remove affordance stays on every tier so no
 * entry becomes un-removable just because it scrolled into a thin slot.
 */
@Composable
private fun ContinueWatchingCard(
    progress: WatchProgress,
    width: Dp,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = PureTvTheme.colors
    val shapes = PureTvTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    val fraction = (progress.positionMs.toFloat() / progress.durationMs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val showText = width >= 150.dp
    val showMeta = width >= 250.dp
    val wide = width >= 400.dp
    // The tier width follows the card's place on the shelf; when one is removed the next
    // grows into its slot instead of snapping wider. A tween: it feeds layout.
    val shownWidth by animateDpAsState(width, PureTvMotion.resize(), label = "continueWidth")

    Box(
        modifier
            .width(shownWidth)
            .fillMaxHeight()
            .expressiveClickable(
                interaction = interaction,
                onClick = onClick,
                restRadius = shapes.card,
                hoverRadius = shapes.cardMorph,
            ),
    ) {
        CoverImage(vodThumbUrl(progress.thumbnailUrl), progress.channelLogin, progress.title, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(c.cardScrim))

        if (showText) {
            Column(Modifier.align(Alignment.BottomStart).padding(if (wide) 20.dp else 16.dp)) {
                Text(
                    progress.title.ifBlank { "Past broadcast" },
                    style = if (wide) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = if (wide) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showMeta) {
                    Spacer(Modifier.height(6.dp))
                    val remaining = (progress.durationMs - progress.positionMs).coerceAtLeast(0)
                    val meta = listOfNotNull(
                        progress.channelLogin.takeIf { it.isNotBlank() },
                        formatTimeLeft(remaining),
                    ).joinToString(" · ")
                    Text(meta, style = PureTvType.data, color = c.onSurface.copy(alpha = 0.7f))
                }
                Spacer(Modifier.height(if (wide) 14.dp else 12.dp))
                ProgressTrack(fraction, Modifier.fillMaxWidth())
            }
        } else {
            ProgressTrack(fraction, Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp))
        }

        val removeSize = if (showText) 26.dp else 20.dp
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(removeSize)
                .clip(CircleShape)
                .background(c.surfaceLowest.copy(alpha = 0.6f)),
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Remove from Continue watching",
                tint = c.onSurface,
                modifier = Modifier.size(if (showText) 15.dp else 12.dp),
            )
        }
    }
}

/** Progress fill in [PureTvTheme.colors.primary] over a translucent track. */
@Composable
private fun ProgressTrack(fraction: Float, modifier: Modifier = Modifier) {
    val c = PureTvTheme.colors
    Box(
        modifier
            .height(6.dp)
            .clip(PureTvTheme.shapes.pillShape)
            .background(c.onSurface.copy(alpha = 0.24f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(PureTvTheme.shapes.pillShape)
                .background(c.primary),
        )
    }
}

@Composable
private fun StreamGridCard(
    channelName: String,
    avatarUrl: String?,
    isLive: Boolean,
    thumbnailUrl: String?,
    viewerCount: Int,
    game: String,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = PureTvTheme.colors
    val shapes = PureTvTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier.expressiveClickable(
            interaction = interaction,
            onClick = onClick,
            restRadius = shapes.card,
            hoverRadius = shapes.card,
            color = Color.Transparent,
            hoverColor = c.surfaceContainer,
        ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shapes.thumbShape)) {
            CoverImage(thumbnailUrl, channelName, title, Modifier.fillMaxSize())
            if (isLive) {
                LivePill(modifier = Modifier.align(Alignment.TopStart).padding(6.dp), height = 20.dp)
                Text(
                    formatViewerCount(viewerCount),
                    style = PureTvType.dataSmall,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp)
                        .clip(shapes.smShape).background(Color.Black.copy(alpha = 0.88f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            } else {
                Avatar(channelName, avatarUrl, size = 38, modifier = Modifier.align(Alignment.Center))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (isLive && title.isNotBlank()) title else channelName,
            style = MaterialTheme.typography.labelLarge,
            color = c.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (!isLive) "Offline" else listOf(channelName, game).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Width by shelf position: 400 / 250 / 150dp, then a constant 88dp sliver. */
private fun continueCardWidth(index: Int): Dp = when (index) {
    0 -> 400.dp
    1 -> 250.dp
    2 -> 150.dp
    else -> 88.dp
}

/** "2:41:12 left" past the hour mark, else "41:12 left". */
private fun formatTimeLeft(remainingMs: Long): String {
    val totalSeconds = remainingMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d left".format(hours, minutes, seconds)
    } else {
        "%d:%02d left".format(minutes, seconds)
    }
}

/** Fill Twitch's stream/game thumbnail template, which uses {width}/{height}. Null when blank. */
private fun sizedThumbUrl(raw: String, width: Int, height: Int): String? =
    raw.takeIf { it.isNotBlank() }
        ?.replace("{width}", width.toString())
        ?.replace("{height}", height.toString())

/**
 * Fill Twitch's VOD thumbnail template, which uses %{width}/%{height} (percent-brace),
 * distinct from stream/game thumbnails which use {width}/{height} (see [sizedThumbUrl]).
 * Null when blank.
 */
private fun vodThumbUrl(raw: String): String? =
    raw.takeIf { it.isNotBlank() }?.replace("%{width}", "320")?.replace("%{height}", "180")
