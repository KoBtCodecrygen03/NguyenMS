// the page frame every library screen shares, a collapsing title, the search pill and the list below, and the search that runs inside it

package com.nguyenms.music.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.nguyenms.music.R
import com.nguyenms.music.db.entities.Album
import com.nguyenms.music.db.entities.Artist
import com.nguyenms.music.db.entities.Playlist
import com.nguyenms.music.db.entities.Song
import com.nguyenms.music.extensions.toMediaItem
import com.nguyenms.music.models.toMediaMetadata
import com.nguyenms.music.playback.queues.ListQueue
import com.nguyenms.music.playback.queues.YouTubeQueue
import com.nguyenms.music.ui.component.GlassState
import com.nguyenms.music.ui.component.glassRoot
import com.nguyenms.music.ui.screens.search.SearchColors
import com.nguyenms.music.ui.screens.search.SearchField
import com.nguyenms.music.ui.screens.search.SearchGlassTopBar
import com.nguyenms.music.ui.screens.search.SearchHorizontalPadding
import com.nguyenms.music.ui.screens.search.searchTopBarHeight
import com.nguyenms.music.viewmodels.ShelfAlbum
import com.nguyenms.music.module.catalog.AlbumItem
import com.nguyenms.music.module.catalog.CatalogArtistRef as InnertubeArtist
import com.nguyenms.music.module.catalog.ArtistItem
import com.nguyenms.music.module.catalog.PlaylistItem
import com.nguyenms.music.module.catalog.SongItem
import com.nguyenms.music.module.catalog.CatalogItem

// shared page frame for every library screen with a collapsing title and subtitle, a pinned search pill and the caller's content below, each screen's search only covers its own contents so the field lives in the scaffold
@Composable
fun LibraryScaffold(
    title: String,
    subtitle: String?,
    searchPlaceholder: String,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    listState: LazyListState,
    glassState: GlassState,
    collapseProvider: () -> Float,
    pureBlack: Boolean,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SearchColors.page(pureBlack)),
    ) {
        // only the list is recorded, the top bar draws this recording as its glass so recording the bar too made the node draw itself and crashed natively when a scroll settled with the title collapsed, and it's recorded while scrolling so the blur stays up
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassRoot(glassState, isActive = { collapseProvider() > 0.01f }),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = searchTopBarHeight(
                        withTitle = true,
                        titleBlockHeight = if (subtitle != null) LibraryTitleBlockHeight else 62.dp,
                    ),
                    bottom = bottomInset + 24.dp,
                ),
                content = content,
            )
        }

        SearchGlassTopBar(
            glassState = glassState,
            progressProvider = collapseProvider,
            pureBlack = pureBlack,
            title = title,
            subtitle = subtitle,
            titleBlockHeight = if (subtitle != null) LibraryTitleBlockHeight else 62.dp,
            trailing = trailing,
        ) {
            SearchField(
                value = query,
                onValueChange = onQueryChange,
                onSearch = {},
                placeholder = searchPlaceholder,
            )
        }
    }
}

// search within the library

internal fun androidx.compose.foundation.lazy.LazyListScope.librarySearchResults(
    results: List<CatalogItem>,
    query: String,
    onOpen: (CatalogItem) -> Unit,
) {
    if (results.isEmpty()) {
        item(key = "no_results") {
            Text(
                text = stringResource(R.string.lib_no_results, query),
                color = SearchColors.Secondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = SearchHorizontalPadding, vertical = 24.dp),
            )
        }
        return
    }
    items(results, key = { it.id }) { item ->
        val subtitle = when (item) {
            is SongItem -> item.artists.joinToString { it.name }
            is AlbumItem -> stringResource(R.string.lib_album)
            is ArtistItem -> stringResource(R.string.lib_artist)
            is PlaylistItem -> stringResource(R.string.lib_playlist)
        }
        LibraryListRow(
            title = item.title,
            subtitle = subtitle,
            thumbnailUrl = item.thumbnail,
            onClick = { onOpen(item) },
            onLongClick = { onOpen(item) },
            round = item is ArtistItem,
            songId = (item as? SongItem)?.id,
            // albums and playlists open growing out of their cover, as from Home
            sharedElementKey = com.nguyenms.music.ui.component.coverTransitionKey(item),
        )
    }
}

// opens what a search result or pinned tile stands for, library songs is where a song result is looked up first since a file imported from the device has no youtube id to start a radio from and plays from its file
internal fun openLibraryItem(
    item: CatalogItem,
    navController: NavController,
    playerConnection: com.nguyenms.music.playback.PlayerConnection?,
    librarySongs: List<Song> = emptyList(),
) {
    when (item) {
        is SongItem -> {
            val file = librarySongs.firstOrNull { it.id == item.id }?.takeIf { it.song.isLocal }
            if (file != null) {
                playerConnection?.playQueue(ListQueue(title = file.title, items = listOf(file.toMediaItem())))
            } else {
                playerConnection?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
            }
        }
        is AlbumItem -> navController.navigate("album/${item.browseId}")
        is ArtistItem -> navController.navigate("artist/${item.id}")
        // the Library's own playlists have local ids; only YouTube ones open as online playlists
        is PlaylistItem -> navController.navigate(
            if (item.id.startsWith("LP")) "local_playlist/${item.id}" else "online_playlist/${item.id}"
        )
    }
}

internal fun searchLibrary(
    query: String,
    songs: List<Song>,
    artists: List<Artist>,
    albums: List<Album>,
    playlists: List<Playlist>,
): List<CatalogItem> {
    val q = query.lowercase()
    val results = ArrayList<CatalogItem>()
    songs.filter { it.song.title.lowercase().contains(q) }.take(8).forEach {
        results += SongItem(
            id = it.id,
            title = it.title,
            artists = it.artists.map { a -> InnertubeArtist(name = a.name, id = a.id) },
            thumbnail = it.song.thumbnailUrl ?: "",
            explicit = it.song.explicit,
        )
    }
    artists.filter { it.artist.name.lowercase().contains(q) }.take(6).forEach {
        results += ArtistItem(
            id = it.id,
            title = it.title,
            thumbnail = it.artist.thumbnailUrl,
            shuffleEndpoint = null,
            radioEndpoint = null,
        )
    }
    albums.filter { it.album.title.lowercase().contains(q) }.take(6).forEach {
        results += AlbumItem(
            browseId = it.id,
            playlistId = it.album.playlistId ?: "",
            title = it.title,
            artists = it.artists.map { a -> InnertubeArtist(name = a.name, id = a.id) },
            thumbnail = it.album.thumbnailUrl ?: "",
            explicit = it.album.explicit,
        )
    }
    playlists.filter { it.playlist.name.lowercase().contains(q) }.take(6).forEach {
        results += PlaylistItem(
            id = it.id,
            title = it.title,
            author = null,
            songCountText = null,
            thumbnail = it.thumbnails.firstOrNull(),
            playEndpoint = null,
            shuffleEndpoint = null,
            radioEndpoint = null,
        )
    }
    return results
}

// the library search over one shelf's things only, an album whose only trace is a file's tag has no page to open so its songs are the results instead
internal fun searchShelf(
    query: String,
    songs: List<Song>,
    artists: List<Artist>,
    albums: List<ShelfAlbum>,
    playlists: List<Playlist>,
): List<CatalogItem> {
    val q = query.lowercase()
    val albumHits = albums
        .filter { it.albumId != null && it.title.lowercase().contains(q) }
        .take(6)
        .map {
            AlbumItem(
                browseId = it.albumId!!,
                playlistId = "",
                title = it.title,
                artists = null,
                thumbnail = it.thumbnailUrl ?: "",
            )
        }
    // the same order as the Library's search: songs, artists, albums, playlists
    return searchLibrary(query, songs, artists, emptyList(), emptyList()) +
        albumHits +
        searchLibrary(query, emptyList(), emptyList(), emptyList(), playlists)
}
