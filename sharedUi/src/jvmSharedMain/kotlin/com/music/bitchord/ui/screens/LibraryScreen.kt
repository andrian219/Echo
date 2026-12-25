package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.AsyncImage
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.RowMoreButton
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.libraryGrid
import com.music.bitchord.ui.components.librarySkeleton

/**
 * The signed-in library, as Spotify draws Your Library: the "Koleksimu"
 * head with search and create beside it, filter pills (Daftar putar /
 * Artis / Album), and one running list of small-cover rows — Liked Songs
 * first, pinned, under its purple heart. Unfiltered, every shelf's rows
 * stand in the one list; a pill narrows it to that kind. The device
 * folders, the Replay entry and the on-device releases close the
 * unfiltered list, so nothing the shelves used to reach is lost.
 *
 * The liked list itself is still only fetched for ratings (see
 * MainViewModel's `likeStatuses`); its row opens the Liked Music page the
 * way every other playlist row opens its page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: (() -> Unit)? = null,
    /** Kept for the caller's grid page; the list itself shows every row. */
    onShowAll: (HomeShelf) -> Unit,
    /**
     * The way in to Replay — the row of Replay cards, their placeholders
     * while the history is read, or nothing at all.
     */
    replay: @Composable () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    /**
     * The device's folders — downloads, local files, the remote libraries this
     * build supports. Built by the app, since which of those exist is the
     * platform's business.
     */
    links: List<LibraryLink>,
    /**
     * The releases kept on this device whole, as rows under the shelves.
     * Left off the page entirely while there are none.
     */
    deviceItems: List<ShelfItem>,
    /** The big "Koleksimu" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
    /** The head's magnifier: over to the search tab. */
    onSearchClick: () -> Unit = {},
    /** Listening history, newest first — ranks the Terakhir diputar order. */
    recentSongs: List<Song> = emptyList(),
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    val onDevice = stringResource(Res.string.on_device)
    // Read here, not in the list's DSL below, which is not a composable scope.
    val artistsLabel = stringResource(Res.string.artists)
    val subscriptionsLabel = stringResource(Res.string.subscriptions)
    val albumsLabel = stringResource(Res.string.albums)
    val podcastsLabel = stringResource(Res.string.podcasts)
    // Null is the whole list; a pill narrows it, and tapping it again clears.
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (showTitle) {
                item(key = "library:head") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = PAGE_GUTTER, end = 4.dp, top = 8.dp, bottom = 6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.your_library),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onSearchClick) {
                            Icon(
                                imageVector = BitChordIcons.Search,
                                contentDescription = stringResource(Res.string.search),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        IconButton(onClick = onNewPlaylist) {
                            Icon(
                                imageVector = BitChordIcons.Plus,
                                contentDescription = stringResource(Res.string.new_playlist),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
            if (signedIn) {
                item(key = "library:pills") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                    ) {
                        item(key = "pill:playlists") {
                            LibraryPill(
                                label = stringResource(Res.string.playlist_label),
                                selected = filter == FILTER_PLAYLISTS,
                                onClick = {
                                    filter = if (filter == FILTER_PLAYLISTS) null else FILTER_PLAYLISTS
                                },
                            )
                        }
                        item(key = "pill:artists") {
                            LibraryPill(
                                label = stringResource(Res.string.artists),
                                selected = filter == FILTER_ARTISTS,
                                onClick = {
                                    filter = if (filter == FILTER_ARTISTS) null else FILTER_ARTISTS
                                },
                            )
                        }
                        item(key = "pill:albums") {
                            LibraryPill(
                                label = stringResource(Res.string.albums),
                                selected = filter == FILTER_ALBUMS,
                                onClick = {
                                    filter = if (filter == FILTER_ALBUMS) null else FILTER_ALBUMS
                                },
                            )
                        }
                        item(key = "pill:songs") {
                            LibraryPill(
                                label = stringResource(Res.string.songs),
                                selected = filter == FILTER_SONGS,
                                onClick = {
                                    filter = if (filter == FILTER_SONGS) null else FILTER_SONGS
                                },
                            )
                        }
                    }
                }
                item(key = "library:sort") {
                    val effective = if (librarySort == LibrarySort.DEFAULT) {
                        LibrarySort.RECENTLY_PLAYED
                    } else {
                        librarySort
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                AppUi.host.setLibrarySort(
                                    when (effective) {
                                        LibrarySort.RECENTLY_PLAYED -> LibrarySort.TITLE_ASC
                                        LibrarySort.TITLE_ASC -> LibrarySort.TITLE_DESC
                                        else -> LibrarySort.RECENTLY_PLAYED
                                    },
                                )
                            }
                            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                when (effective) {
                                    LibrarySort.TITLE_ASC -> Res.string.sort_title_ascending
                                    LibrarySort.TITLE_DESC -> Res.string.sort_title_descending
                                    else -> Res.string.sort_recently_played
                                },
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = stringResource(Res.string.sort_recently_played),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            if (!signedIn) {
                if (links.isNotEmpty()) {
                    item(key = "links") { LibraryLinkList(links = links, onClick = onShelfItemClick) }
                }
                deviceRows(deviceItems, onDevice, onShelfItemClick, onShelfItemLongPress)
                item {
                    MessageState(
                        message = stringResource(Res.string.library_sign_in_description),
                        actionLabel = stringResource(Res.string.sign_in),
                        onAction = onSignIn,
                    )
                }
                item(key = "replay") { replay() }
                return@LazyColumn
            }
            when (state) {
                is UiState.Loading -> librarySkeleton()
                is UiState.Error -> item {
                    MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                }
                is UiState.Success -> {
                    val page = state.data
                    val shelves = page.shelves.filterNot { "podcast" in it.title.lowercase() }
                    val playlists = shelves.firstOrNull { it.title == PLAYLISTS }
                        ?.pinnedFirst(pinnedPlaylists)?.items.orEmpty()
                        .filterNot {
                            it.browseId == YtMusicRepository.LIKED_MUSIC || it.browseId == "LM"
                        }
                        .sortedLibraryItems(librarySort, pinnedPlaylists)
                    val librarySongs = (page.likedSongs + page.librarySongs)
                        .distinctBy { it.videoId }
                        .sortedLibrarySongs(librarySort, recentSongs)
                    if (filter == null || filter == FILTER_PLAYLISTS) {
                        item(key = "library:liked") {
                            val likedTitle = stringResource(Res.string.liked_songs)
                            val count = page.likedSongs.size
                                .takeIf { it > 0 && page.likedContinuation == null }
                            LikedSongsRow(
                                title = likedTitle,
                                subtitle = count?.let {
                                    stringResource(Res.string.card_songs_format, it.toString())
                                } ?: stringResource(Res.string.playlist_label),
                                onClick = {
                                    onShelfItemClick(
                                        ShelfItem(
                                            title = likedTitle,
                                            subtitle = "",
                                            thumbnailUrl = null,
                                            videoId = null,
                                            browseId = YtMusicRepository.LIKED_MUSIC,
                                        ),
                                    )
                                },
                            )
                        }
                        items(playlists, key = { "playlist:${it.browseId ?: it.title}" }) { item ->
                            LibraryRow(
                                item = item,
                                subtitle = item.librarySubtitle(
                                    stringResource(Res.string.playlist_label),
                                ) + if (item.browseId != null && item.browseId in pinnedPlaylists) {
                                    " • " + stringResource(Res.string.pinned)
                                } else {
                                    ""
                                },
                                circular = false,
                                pinned = item.browseId != null && item.browseId in pinnedPlaylists,
                                onClick = { onShelfItemClick(item) },
                                onLongPress = { onShelfItemLongPress(item) },
                            )
                        }
                        item(key = "library:create") {
                            LibraryActionRow(
                                icon = BitChordIcons.Plus,
                                title = stringResource(Res.string.new_playlist),
                                subtitle = stringResource(Res.string.saved_to_youtube_music),
                                onClick = onNewPlaylist,
                            )
                        }
                        if (onImportSpotifyPlaylist != null) {
                            item(key = "library:import") {
                                LibraryActionRow(
                                    icon = BitChordIcons.Download,
                                    title = stringResource(Res.string.import_spotify),
                                    subtitle = stringResource(Res.string.import_spotify_subtitle),
                                    onClick = onImportSpotifyPlaylist,
                                )
                            }
                        }
                    }
                    if (filter == FILTER_SONGS) {
                        if (librarySongs.isEmpty()) {
                            item(key = "library:songs-empty") {
                                MessageState(stringResource(Res.string.library_songs_empty))
                            }
                        }
                        items(librarySongs, key = { "song:${it.videoId}" }) { song ->
                            LibraryRow(
                                item = ShelfItem(
                                    title = song.title,
                                    subtitle = song.artist,
                                    thumbnailUrl = song.thumbnailUrl,
                                    videoId = song.videoId,
                                    browseId = null,
                                ),
                                subtitle = song.artist,
                                circular = false,
                                pinned = false,
                                onClick = {
                                    onShelfItemClick(
                                        ShelfItem(
                                            title = song.title,
                                            subtitle = song.artist,
                                            thumbnailUrl = song.thumbnailUrl,
                                            videoId = song.videoId,
                                            browseId = null,
                                        ),
                                    )
                                },
                                onLongPress = {
                                    onShelfItemLongPress(
                                        ShelfItem(
                                            title = song.title,
                                            subtitle = song.artist,
                                            thumbnailUrl = song.thumbnailUrl,
                                            videoId = song.videoId,
                                            browseId = null,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                    shelves.filter { it.title != PLAYLISTS }.forEach { shelf ->
                        val shelfFilter = when (shelf.title) {
                            "Artists", "Subscriptions" -> FILTER_ARTISTS
                            "Albums" -> FILTER_ALBUMS
                            else -> null
                        }
                        if (filter == null || filter == shelfFilter) {
                            val kind = when (shelf.title) {
                                "Artists" -> artistsLabel
                                "Subscriptions" -> subscriptionsLabel
                                "Albums" -> albumsLabel
                                "Podcasts" -> podcastsLabel
                                else -> shelf.title
                            }
                            val circular = shelfFilter == FILTER_ARTISTS
                            items(
                                shelf.items.sortedLibraryItems(librarySort, emptyList(), recentSongs),
                                key = { "${shelf.title}:${it.browseId ?: it.title}" },
                            ) { item ->
                                LibraryRow(
                                    item = item,
                                    subtitle = item.librarySubtitle(kind, showRest = !circular),
                                    circular = circular,
                                    pinned = false,
                                    onClick = { onShelfItemClick(item) },
                                    onLongPress = { onShelfItemLongPress(item) },
                                )
                            }
                        }
                    }
                    if (filter == null) {
                        deviceRows(deviceItems, onDevice, onShelfItemClick, onShelfItemLongPress)
                        if (links.isNotEmpty()) {
                            item(key = "links") {
                                LibraryLinkList(links = links, onClick = onShelfItemClick)
                            }
                        }
                        item(key = "replay") { replay() }
                    }
                }
            }
        }
    }
}

private const val FILTER_PLAYLISTS = "playlists"
private const val FILTER_ARTISTS = "artists"
private const val FILTER_ALBUMS = "albums"
private const val FILTER_SONGS = "songs"

/** Spotify's filter pill: green with black ink picked, card grey otherwise. */
@Composable
private fun LibraryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

/** The releases kept on this device, as rows under the shelves. */
private fun LazyListScope.deviceRows(
    deviceItems: List<ShelfItem>,
    onDevice: String,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
) {
    items(deviceItems, key = { "device:${it.browseId ?: it.title}" }) { item ->
        LibraryRow(
            item = item,
            subtitle = item.subtitle.ifBlank { onDevice },
            circular = false,
            pinned = false,
            onClick = { onItemClick(item) },
            onLongPress = { onItemLongPress(item) },
        )
    }
}

/**
 * One library row: small cover, title, kind line, and the ⋮ that opens the
 * same menu holding the row does. An artist's cover is a circle.
 */
@Composable
private fun LibraryRow(
    item: ShelfItem,
    subtitle: String,
    circular: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = if (circular) CircleShape else RoundedCornerShape(6.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = PAGE_GUTTER, vertical = 7.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (item.thumbnailUrl == null) {
                Icon(
                    imageVector = BitChordIcons.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = BitChordIcons.Pin,
                        contentDescription = stringResource(Res.string.pinned),
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        RowMoreButton(onClick = onLongPress)
    }
}

/** Liked Songs at the head of the list: the purple gradient heart, pinned. */
@Composable
private fun LikedSongsRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PAGE_GUTTER, vertical = 7.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1DB954), Color(0xFF0E7A38)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = BitChordIcons.HeartFilled,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = BitChordIcons.Pin,
                    contentDescription = stringResource(Res.string.pinned),
                    tint = Color(0xFF1DB954),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** Create / import, as rows in the same list rather than cards. */
@Composable
private fun LibraryActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PAGE_GUTTER, vertical = 7.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF282828)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The kind line under a row's title — "Daftar putar • Riel", "Album •
 * Hindia", plain "Artis" — with YouTube's own kind word taken out of its
 * subtitle so the kind isn't said twice, once in each language.
 */
private fun ShelfItem.librarySubtitle(kind: String, showRest: Boolean = true): String {
    if (!showRest) return kind
    val rest = subtitle.split('•', '·')
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.lowercase() !in LIBRARY_KIND_WORDS }
        .joinToString(" • ")
    return if (rest.isEmpty()) kind else "$kind • $rest"
}

private val LIBRARY_KIND_WORDS = setOf(
    "playlist", "album", "artist", "single", "ep", "podcast", "video", "song",
)


/** One of the Library's folder rows: the page [item] opens, behind [icon]. */
/** [logo], when set, is drawn in place of [icon] — a service's own mark. */
data class LibraryLink(val item: ShelfItem, val icon: ImageVector, val logo: DrawableResource? = null)

/**
 * The folders as a plain list — icon, name, chevron, hairlines between — the
 * way a music app's library has always opened, rather than as cards that all
 * look alike because none of them has artwork.
 */
@Composable
private fun LibraryLinkList(links: List<LibraryLink>, onClick: (ShelfItem) -> Unit) {
    Column(Modifier.padding(top = 4.dp, bottom = 22.dp)) {
        links.forEachIndexed { index, link ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clickable { onClick(link.item) }
                    .padding(horizontal = PAGE_GUTTER),
            ) {
                if (link.logo != null) {
                    // A mark, not a glyph: white on dark, black on light, with
                    // its cut-outs left clear.
                    Icon(
                        painter = painterResource(link.logo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(LINK_ICON_SIZE),
                    )
                } else {
                    Icon(
                        imageVector = link.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(LINK_ICON_SIZE),
                    )
                }
                Spacer(Modifier.width(LINK_ICON_GAP))
                Text(
                    text = link.item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = BitChordIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (index < links.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = PAGE_GUTTER + LINK_ICON_SIZE + LINK_ICON_GAP),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

private val LINK_ICON_SIZE = 24.dp
private val LINK_ICON_GAP = 16.dp

/**
 * One key per card in a shelf row, unique however the cards repeat. A lazy row
 * throws on a key it has seen twice, and two cards can share a browse id (a
 * shelf that lists one twice) or, with none, a title. Prefixed so no card's
 * key can be the row's "leading" or "trailing" card's.
 */
internal fun shelfCardKeys(items: List<ShelfItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val base = "card:" + (item.browseId ?: item.videoId ?: item.title)
        val count = (seen[base] ?: 0) + 1
        seen[base] = count
        if (count == 1) base else "$base#$count"
    }
}

/**
 * Everything a Library shelf's "Show all" opens onto — the same cards, at the
 * same [libraryGrid] width, run down the screen instead of stopping at one row.
 */
@Composable
fun LibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNewPlaylist: (() -> Unit)? = null,
) {
    // Re-read live rather than trusting [shelf] to already be sorted: this page
    // is opened from a snapshot (see `AppRoute.LibraryShowAll`), and a
    // pin toggled from this page's own long-press menu must move the card
    // immediately rather than waiting for the row underneath to be revisited.
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    // Pinning wins over the default order, but an explicit sort is a stronger,
    // more deliberate signal than a pin and is left to reorder the whole grid,
    // pinned cards included.
    val sortedShelf = shelf.pinnedFirst(pinnedPlaylists).sortedForLibrary(librarySort)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = PAGE_GUTTER),
        ) {
            if (onNewPlaylist != null) {
                item(key = "leading") {
                    NewShelfCard(
                        icon = BitChordIcons.Plus,
                        label = stringResource(Res.string.new_playlist),
                        subtitle = stringResource(Res.string.saved_to_youtube_music),
                        onClick = onNewPlaylist,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            items(sortedShelf.items, key = { it.browseId ?: it.title }) { item ->
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    modifier = Modifier.fillMaxWidth(),
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
        }
    }
}

/**
 * Moves whichever of this shelf's cards are in [pinned] to the front, in the
 * order they were pinned, leaving everything else in its existing order behind
 * them.
 *
 * A no-op on any shelf that isn't Playlists: [pinned] only ever holds playlist
 * browse ids, so an album or artist shelf never has a card that matches.
 */
private fun HomeShelf.pinnedFirst(pinned: List<String>): HomeShelf {
    if (pinned.isEmpty()) return this
    val byId = items.filter { it.browseId != null }.associateBy { it.browseId }
    val pinnedItems = pinned.mapNotNull { byId[it] }
    if (pinnedItems.isEmpty()) return this
    val pinnedSet = pinnedItems.toSet()
    return copy(items = pinnedItems + items.filter { it !in pinnedSet })
}

/**
 * A card's title is all a Library shelf carries, so [LibrarySort.DEFAULT] is
 * the only option that isn't alphabetical — everything else sorts on it.
 */
private fun HomeShelf.sortedForLibrary(sort: LibrarySort): HomeShelf = when (sort) {
    LibrarySort.DEFAULT, LibrarySort.RECENTLY_PLAYED -> this
    LibrarySort.TITLE_ASC -> copy(items = items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }))
    LibrarySort.TITLE_DESC -> copy(
        items = items.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }),
    )
}

/** The library feed whose cards are the account's own — see [PlaylistShelf]. */
private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF

/**
 * The main list's order. Pin first always; Terakhir diputar ranks artists and
 * albums by the newest history entry that names them, everything else keeps
 * YouTube's own order behind the ranked rows.
 */
private fun List<ShelfItem>.sortedLibraryItems(
    sort: LibrarySort,
    pinned: List<String>,
    recentSongs: List<Song> = emptyList(),
): List<ShelfItem> {
    val pinnedItems = filter { it.browseId != null && it.browseId in pinned }
    val rest = filterNot { it in pinnedItems }
    val sortedRest = when (sort) {
        LibrarySort.TITLE_ASC ->
            rest.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        LibrarySort.TITLE_DESC ->
            rest.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
        else -> {
            if (recentSongs.isEmpty()) {
                rest
            } else {
                val rank = HashMap<String, Int>()
                recentSongs.forEachIndexed { index, song ->
                    song.artistId?.let { rank.putIfAbsent(it, index) }
                    song.albumId?.let { rank.putIfAbsent(it, index) }
                }
                rest.sortedBy { rank[it.browseId] ?: Int.MAX_VALUE }
            }
        }
    }
    return pinnedItems + sortedRest
}

private fun List<Song>.sortedLibrarySongs(
    sort: LibrarySort,
    recentSongs: List<Song>,
): List<Song> = when (sort) {
    LibrarySort.TITLE_ASC -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    LibrarySort.TITLE_DESC ->
        sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
    else -> {
        if (recentSongs.isEmpty()) {
            this
        } else {
            val rank = recentSongs.mapIndexed { index, song -> song.videoId to index }.toMap()
            sortedBy { rank[it.videoId] ?: Int.MAX_VALUE }
        }
    }
}
