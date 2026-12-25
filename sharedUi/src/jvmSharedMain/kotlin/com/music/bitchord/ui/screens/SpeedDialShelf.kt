package com.music.bitchord.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.shelf_listen_again
import org.jetbrains.compose.resources.stringResource
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.contextClick
import com.music.bitchord.ui.components.longPressMenuClickable

/** Spotify's home grid: two compact columns, three rows in view. */
private const val SPEED_DIAL_COLUMNS = 2
private const val SPEED_DIAL_ROWS = 2

private val SPEED_DIAL_GAP = 8.dp
private val SPEED_DIAL_TILE_SHAPE = RoundedCornerShape(6.dp)
private val SPEED_DIAL_TILE_HEIGHT = 64.dp

/**
 * The shelves Speed dial is drawn from, by the titles YouTube gives them.
 *
 * YouTube Music's apps replaced Listen again with Speed dial: the same picks
 * of what the account plays most — songs, albums, artists, playlists — laid
 * out as a grid. The web feed this app reads still sends that shelf as Listen
 * again, so that is Speed dial's source; a shelf YouTube already calls Speed
 * dial is taken too, should the web feed start sending one. Matched whole and
 * case-blind in the languages they have been seen in, as Home matches its
 * other named shelves: the feed marks them no other way.
 */
private val SPEED_DIAL_SOURCE_TITLES = listOf(
    "Speed dial",
    "Panggilan cepat",
    "Quay số nhanh",
    "スピードダイヤル",
    "스피드 다이얼",
    "Listen again",
    "Nghe lại",
    "もう一度聴く",
    "Dengarkan lagi",
    "Putar ulang",
    "다시 듣기",
)

/** Whether a Home shelf is the one Speed dial is drawn from. */
fun isSpeedDialSource(title: String): Boolean {
    val trimmed = title.trim()
    return SPEED_DIAL_SOURCE_TITLES.any { it.equals(trimmed, ignoreCase = true) }
}

/**
 * Speed dial as Spotify draws its home grid: the account's most-played picks
 * as compact two-column cards — small cover at the left, title beside it —
 * three rows deep, no heading. A song starts a station, as any song card on
 * Home does; an album, artist or playlist opens its page. A hold opens the
 * card's menu.
 */
@Composable
internal fun SpeedDialShelf(
    shelf: HomeShelf,
    /** Kept for the caller's click reporting; the grid itself carries no heading. */
    title: String,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
    currentSong: Song?,
    isPlaying: Boolean,
) {
    val isCurrentItem = shelf.items.playingItemMatcher(currentSong)
    Column(
        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(SPEED_DIAL_GAP),
    ) {
        Text(
            text = stringResource(Res.string.shelf_listen_again),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = androidx.compose.ui.unit.sp(20),
                lineHeight = androidx.compose.ui.unit.sp(26),
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
        shelf.items.take(SPEED_DIAL_COLUMNS * SPEED_DIAL_ROWS)
            .chunked(SPEED_DIAL_COLUMNS)
            .forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(SPEED_DIAL_GAP)) {
                    row.forEach { item ->
                        SpeedDialTile(
                            item = item,
                            onClick = { onItemClick(item) },
                            onLongPress = onItemLongPress?.let { { it(item) } },
                            showPlaying = isCurrentItem(item) && isPlaying,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size < SPEED_DIAL_COLUMNS) Spacer(Modifier.weight(1f))
                }
            }
        Spacer(Modifier.height(10.dp))
    }
}

/** Speed dial's place at the head of Home while the feed loads, to the grid's own metrics. */
fun LazyListScope.speedDialSkeleton() {
    item(key = "skeleton:speed-dial") {
        Column(
            modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(SPEED_DIAL_GAP),
        ) {
            repeat(SPEED_DIAL_ROWS) {
                Row(horizontalArrangement = Arrangement.spacedBy(SPEED_DIAL_GAP)) {
                    repeat(SPEED_DIAL_COLUMNS) {
                        ShimmerBox(
                            Modifier.weight(1f).height(SPEED_DIAL_TILE_HEIGHT),
                            SPEED_DIAL_TILE_SHAPE,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** One compact card: cover at the left, title beside it on a dark surface. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialTile(
    item: ShelfItem,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    showPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(SPEED_DIAL_TILE_HEIGHT)
            .clip(SPEED_DIAL_TILE_SHAPE)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .contextClick(onLongPress),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(SPEED_DIAL_TILE_HEIGHT)) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.surface),
            )
            if (showPlaying) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Column(Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.W700,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = localizeCardSubtitle(item.subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The Speed dial switch in Content Preferences, which the app plugs in at start.
 * Home reads it from here rather than through its caller, the app's root
 * composable, which is already as large as the JVM allows one method to be.
 * Off until then, and on platforms without the setting.
 */
object SpeedDialSetting {
    var enabled: StateFlow<Boolean> = MutableStateFlow(false)
}
