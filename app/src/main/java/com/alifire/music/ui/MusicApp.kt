package com.alifire.music.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.alifire.music.model.Track
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private val Bg = Color(0xFF0F0A07)
private val Surface = Color(0xFF1C120B)
private val Surface2 = Color(0xFF241708)
private val TextMain = Color(0xFFF5EBE0)
private val Muted = Color(0xFFB7A290)
private val Ember = Color(0xFFFF5A1F)
private val Gold = Color(0xFFFFB238)

@Composable
fun MusicApp(
    tracks: List<Track>,
    controller: MediaController?,
    onRescan: () -> Unit,
    onRenameTrack: (Track, String) -> Unit,
    onDeleteTrack: (Track) -> Unit
) {
    var tab by remember { mutableStateOf("library") }
    var query by remember { mutableStateOf("") }
    var shuffle by remember { mutableStateOf(false) }
    var repeat by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var activeContext by remember { mutableStateOf("library") }
    var activeQueue by remember { mutableStateOf<List<Track>>(emptyList()) }
    var activeSource by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selectedPlaylist by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selectedPlaylistName by remember { mutableStateOf("") }
    var pendingAdd by remember { mutableStateOf<Track?>(null) }
    var managingTrack by remember { mutableStateOf<Track?>(null) }
    var renamingTrack by remember { mutableStateOf<Track?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deletingTrack by remember { mutableStateOf<Track?>(null) }
    var playlistName by remember { mutableStateOf("") }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    val prefs = androidx.compose.ui.platform.LocalContext.current
        .getSharedPreferences("alifire_music", android.content.Context.MODE_PRIVATE)
    var playlists by remember { mutableStateOf(loadPlaylists(prefs.getString("playlists", null), tracks)) }

    fun persistPlaylists(updated: Map<String, List<Track>>) {
        playlists = updated
        val json = JSONArray()
        updated.forEach { (name, songs) ->
            val row = JSONObject()
            row.put("name", name)
            val ids = JSONArray()
            songs.forEach { ids.put(it.id) }
            row.put("ids", ids)
            json.put(row)
        }
        prefs.edit().putString("playlists", json.toString()).apply()
    }

    LaunchedEffect(tracks) {
        playlists = loadPlaylists(prefs.getString("playlists", null), tracks)
    }

    val searchResults = remember(tracks, query) {
        if (query.isBlank()) tracks else tracks.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
    }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffle = shuffleModeEnabled
            }
            override fun onRepeatModeChanged(repeatMode: Int) {
                repeat = repeatMode
            }
        }
        controller?.addListener(listener)
        controller?.let {
            shuffle = it.shuffleModeEnabled
            repeat = it.repeatMode
        }
        onDispose { controller?.removeListener(listener) }
    }

    fun startQueue(
        items: List<Track>,
        selected: Track,
        context: String,
        randomize: Boolean = shuffle && activeContext == context,
        startPositionMs: Long = 0L
    ) {
        if (items.isEmpty()) return
        // Keep the context queue in its original order and let ExoPlayer own
        // shuffle traversal so next/previous and system controls share one order.
        val queue = items.distinctBy { it.id }
        val selectedIndex = queue.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
        shuffle = randomize
        activeContext = context
        activeSource = queue
        activeQueue = queue
        controller?.setMediaItems(queue.map { it.toMediaItem() }, selectedIndex, startPositionMs)
        controller?.shuffleModeEnabled = randomize
        controller?.repeatMode = repeat
        controller?.prepare()
        controller?.play()
        tab = "player"
    }

    fun applyShuffleToCurrentContext(enabled: Boolean, source: List<Track> = activeSource, context: String = activeContext) {
        if (source.isEmpty()) {
            shuffle = enabled
            controller?.shuffleModeEnabled = enabled
            return
        }
        val currentId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
        val current = source.firstOrNull { it.id == currentId }
        val selected = current ?: if (enabled) source.shuffled().first() else source.first()
        // Toggling shuffle must not restart the current song from the beginning.
        val position = if (current != null) controller?.currentPosition ?: 0L else 0L
        startQueue(source, selected, context, enabled, position)
    }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface, contentColor = TextMain) {
                NavigationBarItem(tab == "library", {
                    if (activeContext == "search" && tracks.isNotEmpty()) {
                        val current = controller?.currentMediaItem?.mediaId?.toLongOrNull()
                            ?.let { id -> tracks.firstOrNull { it.id == id } }
                            ?: tracks.first()
                        startQueue(tracks, current, "library", shuffle)
                    }
                    tab = "library"
                }, { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Library") })
                NavigationBarItem(tab == "search", { tab = "search" }, { Icon(Icons.Default.Search, null) }, label = { Text("Search") })
                NavigationBarItem(tab == "playlists", { tab = "playlists" }, { Icon(Icons.Default.QueueMusic, null) }, label = { Text("Playlists") })
                NavigationBarItem(tab == "player", { tab = "player" }, { Icon(Icons.Default.GraphicEq, null) }, label = { Text("Player") })
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .background(Brush.verticalGradient(listOf(Color(0xFF211008), Bg, Bg)))
                .padding(horizontal = 18.dp)
        ) {
            Header()
            when (tab) {
                "library" -> {
                    SectionTitle("All songs", "${tracks.size} tracks")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionChip("Shuffle library", shuffle && activeContext == "library", Icons.Default.Shuffle) {
                            applyShuffleToCurrentContext(!(shuffle && activeContext == "library"), tracks, "library")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onRescan) { Text("Rescan") }
                    }
                    TrackList(tracks, onAdd = { pendingAdd = it }, onManage = { managingTrack = it }) {
                        startQueue(tracks, it, "library")
                    }
                }
                "search" -> {
                    SectionTitle("Search", "${searchResults.size} results")
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search songs, artists or albums") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextMain, unfocusedTextColor = TextMain,
                            focusedBorderColor = Ember, unfocusedBorderColor = Muted, cursorColor = Ember
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionChip("Shuffle results", shuffle && activeContext == "search", Icons.Default.Shuffle) {
                            applyShuffleToCurrentContext(!(shuffle && activeContext == "search"), searchResults, "search")
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Only plays tracks in these results", color = Muted, fontSize = 11.sp)
                    }
                    TrackList(searchResults, onAdd = { pendingAdd = it }, onManage = { managingTrack = it }) {
                        startQueue(searchResults, it, "search")
                    }
                }
                "playlists" -> {
                    SectionTitle("Playlists", "${playlists.size} playlists")
                    OutlinedButton(onClick = { showCreatePlaylist = true }) { Text("New playlist +") }
                    playlists.forEach { (name, songs) ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable {
                                selectedPlaylist = songs
                                selectedPlaylistName = name
                                tab = "playlist_detail"
                            },
                            colors = CardDefaults.cardColors(containerColor = Surface)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.QueueMusic, null, tint = Ember)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, color = TextMain, fontWeight = FontWeight.Bold)
                                    Text("${songs.size} tracks", color = Muted)
                                }
                                IconButton(onClick = { songs.firstOrNull()?.let { startQueue(songs, it, "playlist:$name") } }) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Gold)
                                }
                                IconButton(onClick = { applyShuffleToCurrentContext(true, songs, "playlist:$name") }) {
                                    Icon(Icons.Default.Shuffle, null, tint = Muted)
                                }
                            }
                        }
                    }
                }
                "playlist_detail" -> {
                    SectionTitle(selectedPlaylistName, "${selectedPlaylist.size} tracks")
                    Row {
                        ActionChip("Shuffle playlist", shuffle && activeContext == "playlist:$selectedPlaylistName", Icons.Default.Shuffle) {
                            applyShuffleToCurrentContext(!(shuffle && activeContext == "playlist:$selectedPlaylistName"), selectedPlaylist, "playlist:$selectedPlaylistName")
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { tab = "playlists" }) { Text("Back") }
                    }
                    TrackList(selectedPlaylist, onAdd = { pendingAdd = it }, onManage = { managingTrack = it }) {
                        startQueue(selectedPlaylist, it, "playlist:$selectedPlaylistName")
                    }
                }
                "player" -> PlayerScreen(
                    controller, shuffle, repeat,
                    onShuffle = { applyShuffleToCurrentContext(!shuffle) },
                    onRepeat = {
                        repeat = when (repeat) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                        controller?.repeatMode = repeat
                    },
                    onBackToLibrary = { tab = "library" }
                )
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("New playlist", color = TextMain) },
            text = {
                OutlinedTextField(
                    value = playlistName, onValueChange = { playlistName = it },
                    label = { Text("Playlist name") }, singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = playlistName.trim()
                    if (name.isNotEmpty() && !playlists.containsKey(name)) persistPlaylists(playlists + (name to emptyList()))
                    playlistName = ""
                    showCreatePlaylist = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") } },
            containerColor = Surface
        )
    }

    pendingAdd?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingAdd = null },
            title = { Text("Add to playlist", color = TextMain) },
            text = {
                if (playlists.isEmpty()) Text("Create a playlist first.", color = Muted)
                else Column {
                    playlists.forEach { (name, songs) ->
                        TextButton(onClick = {
                            if (songs.none { it.id == track.id }) persistPlaylists(playlists + (name to (songs + track)))
                            pendingAdd = null
                        }) { Text("$name  ·  ${songs.size} tracks", color = TextMain) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pendingAdd = null }) { Text("Close") } },
            containerColor = Surface
        )
    }

    managingTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { managingTrack = null },
            title = { Text(track.title, color = TextMain) },
            text = { Text("Manage this audio file.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    renameValue = track.title
                    renamingTrack = track
                    managingTrack = null
                }) { Text("Rename") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { deletingTrack = track; managingTrack = null }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { managingTrack = null }) { Text("Close") }
                }
            },
            containerColor = Surface
        )
    }

    renamingTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { renamingTrack = null },
            title = { Text("Rename track", color = TextMain) },
            text = {
                OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameTrack(track, renameValue)
                    renamingTrack = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renamingTrack = null }) { Text("Cancel") } },
            containerColor = Surface
        )
    }

    deletingTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { deletingTrack = null },
            title = { Text("Delete audio file?", color = TextMain) },
            text = { Text("\"${track.title}\" will be deleted from your device after Android confirmation.", color = Muted) },
            confirmButton = {
                TextButton(onClick = { onDeleteTrack(track); deletingTrack = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deletingTrack = null }) { Text("Cancel") } },
            containerColor = Surface
        )
    }
}

@Composable
private fun Header() {
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("◆", color = Gold, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Text("AliFire", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Gold)
        Text(" MUSIC", fontSize = 11.sp, color = Ember, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text("LOCAL MUSIC PLAYER", color = Muted, fontSize = 9.sp)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 12.dp)) {
        Text(title, color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    onAdd: (Track) -> Unit,
    onManage: (Track) -> Unit,
    onPlay: (Track) -> Unit
) {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 90.dp)) {
        items(tracks, key = { it.id }) { track ->
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(Surface, RoundedCornerShape(12.dp))
                    .combinedClickable(onClick = { onPlay(track) }, onLongClick = { onManage(track) })
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (track.artworkUri != null) {
                    AsyncImage(
                        model = track.artworkUri, contentDescription = "Artwork: ${track.title}",
                        modifier = Modifier.size(48.dp).background(Surface2, RoundedCornerShape(8.dp))
                    )
                } else {
                    Box(Modifier.size(48.dp).background(Surface2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, null, tint = Ember)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
                }
                IconButton(onClick = { onAdd(track) }) { Icon(Icons.Default.Add, "Add to playlist", tint = Muted) }
                IconButton(onClick = { onPlay(track) }) { Icon(Icons.Default.PlayArrow, "Play", tint = Gold) }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More options", tint = Muted) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onManage(track) })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onManage(track) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected, onClick = onClick,
        label = { Text(label) }, leadingIcon = { Icon(icon, null) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Ember.copy(alpha = .2f),
            selectedLabelColor = Gold, labelColor = TextMain
        )
    )
}

@Composable
private fun PlayerScreen(
    controller: MediaController?,
    shuffle: Boolean,
    repeat: Int,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onBackToLibrary: () -> Unit
) {
    var title by remember { mutableStateOf("Nothing is playing") }
    var artist by remember { mutableStateOf("Choose a track") }
    var artwork by remember { mutableStateOf<android.net.Uri?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onMediaMetadataChanged(metadata: androidx.media3.common.MediaMetadata) {
                title = metadata.title?.toString() ?: "Unknown title"
                artist = metadata.artist?.toString() ?: "Unknown artist"
                artwork = metadata.artworkUri
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(playbackState: Int) {
                duration = controller?.duration?.coerceAtLeast(0L) ?: 0L
            }
        }
        controller?.addListener(listener)
        controller?.currentMediaItem?.mediaMetadata?.let {
            title = it.title?.toString() ?: title
            artist = it.artist?.toString() ?: artist
            artwork = it.artworkUri
        }
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(controller, playing) {
        while (true) {
            position = controller?.currentPosition ?: 0L
            duration = controller?.duration?.takeIf { it > 0 } ?: 0L
            delay(if (playing) 250 else 1000)
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SectionTitle("Now playing", "YOUR MUSIC")
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).padding(18.dp)
                .background(Brush.linearGradient(listOf(Ember, Surface2, Color(0xFF100A06))), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (artwork != null) {
                AsyncImage(model = artwork, contentDescription = "Track artwork", modifier = Modifier.fillMaxSize())
            } else Icon(Icons.Default.GraphicEq, null, tint = Gold, modifier = Modifier.size(100.dp))
        }
        Text(title, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(artist, color = Muted)
        Slider(
            value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { position = it.toLong() },
            onValueChangeFinished = { controller?.seekTo(position) },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Ember)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), color = Muted, fontSize = 11.sp)
            Text(formatTime(duration), color = Muted, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = onShuffle) { Icon(Icons.Default.Shuffle, null, tint = if (shuffle) Gold else Muted) }
            IconButton(onClick = { controller?.seekToPreviousMediaItem() }) {
                Icon(Icons.Default.SkipPrevious, null, tint = TextMain, modifier = Modifier.size(36.dp))
            }
            FilledIconButton(
                onClick = { if (controller?.isPlaying == true) controller.pause() else controller?.play() },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Ember),
                modifier = Modifier.size(64.dp)
            ) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Bg) }
            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                Icon(Icons.Default.SkipNext, null, tint = TextMain, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onRepeat) {
                Icon(
                    if (repeat == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    null, tint = if (repeat != Player.REPEAT_MODE_OFF) Gold else Muted
                )
            }
        }
        TextButton(onClick = onBackToLibrary) { Text("Back to library") }
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun loadPlaylists(raw: String?, tracks: List<Track>): Map<String, List<Track>> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val byId = tracks.associateBy { it.id }
        val array = JSONArray(raw)
        buildMap {
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                val name = row.getString("name")
                val ids = row.getJSONArray("ids")
                val songs = buildList {
                    for (j in 0 until ids.length()) byId[ids.getLong(j)]?.let { add(it) }
                }
                put(name, songs)
            }
        }
    } catch (_: Exception) {
        emptyMap()
    }
}
