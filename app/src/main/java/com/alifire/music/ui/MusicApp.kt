package com.alifire.music.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.alifire.music.model.Track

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
    var selectedPlaylist by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selectedPlaylistName by remember { mutableStateOf("") }
    val appContext = LocalContext.current
    val prefs = remember { appContext.getSharedPreferences("alifire_music", android.content.Context.MODE_PRIVATE) }
    var playlists by remember {
        mutableStateOf(loadPlaylists(prefs.getString("playlists", null), tracks))
    }
    var pendingTrack by remember { mutableStateOf<Track?>(null) }\n    var managingTrack by remember { mutableStateOf<Track?>(null) }\n    var renameValue by remember { mutableStateOf("") }\n    var confirmDelete by remember { mutableStateOf<Track?>(null) }

    fun persistPlaylists(updated: Map<String, List<Track>>) {
        playlists = updated
        val json = JSONArray()
        updated.forEach { (name, items) ->
            val row = JSONObject()
            row.put("name", name)
            val ids = JSONArray()
            items.forEach { ids.put(it.id) }
            row.put("ids", ids)
            json.put(row)
        }
        prefs.edit().putString("playlists", json.toString()).apply()
    }
    var playlistName by remember { mutableStateOf("") }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    LaunchedEffect(tracks) {
        playlists = loadPlaylists(prefs.getString("playlists", null), tracks)
    }

    val searchResults = remember(tracks, query) {
        if (query.isBlank()) tracks else tracks.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
    }

    fun startQueue(
        items: List<Track>,
        selected: Track,
        context: String,
        shuffleOverride: Boolean = shuffle
    ) {
        if (items.isEmpty()) return
        activeContext = context
        activeQueue = items
        val index = items.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
        controller?.setMediaItems(items.map { it.toMediaItem() }, index, 0L)
        controller?.shuffleModeEnabled = shuffleOverride
        controller?.repeatMode = repeat
        controller?.prepare()
        controller?.play()
        tab = "player"
    }

    fun applyShuffleToCurrentContext(enabled: Boolean) {
        shuffle = enabled
        controller?.shuffleModeEnabled = enabled
        // The queue is deliberately the current source context:
        // search results, selected playlist, or the complete library.
    }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface, contentColor = TextMain) {
                NavigationBarItem(selected = tab == "library", onClick = {
                    if (activeContext == "search" && tracks.isNotEmpty()) {
                        val currentId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
                        val current = tracks.firstOrNull { it.id == currentId } ?: tracks.first()
                        startQueue(tracks, current, "library")
                    }
                    tab = "library"
                    activeContext = "library"
                }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Library") })
                NavigationBarItem(selected = tab == "search", onClick = { tab = "search" },
                    icon = { Icon(Icons.Default.Search, null) }, label = { Text("Search") })
                NavigationBarItem(selected = tab == "playlists", onClick = { tab = "playlists" },
                    icon = { Icon(Icons.Default.QueueMusic, null) }, label = { Text("Playlists") })
                NavigationBarItem(selected = tab == "player", onClick = { tab = "player" },
                    icon = { Icon(Icons.Default.GraphicEq, null) }, label = { Text("Player") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(
            Brush.verticalGradient(listOf(Color(0xFF211008), Bg, Bg))
        ).padding(horizontal = 18.dp)) {
            Header()
            when (tab) {
                "library" -> {
                    SectionTitle("All songs", "${tracks.size} tracks")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionChip("Player تصادفی", shuffle, Icons.Default.Shuffle) {
                            val next = !shuffle
                            applyShuffleToCurrentContext(next)
                            if (controller?.mediaItemCount == 0) {
                                tracks.firstOrNull()?.let { startQueue(tracks, it, "library", next) }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onRescan) { Text("Rescan") }
                    }
                    TrackList(tracks, controller, onAdd = { pendingTrack = it }, onManage = { managingTrack = it }) { track -> startQueue(tracks, track, "library") }
                }
                "search" -> {
                    SectionTitle("Search", "${searchResults.size} results")
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("نام tracks، خواننده یا آلبوم") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextMain, unfocusedTextColor = TextMain,
                            focusedBorderColor = Ember, unfocusedBorderColor = Muted,
                            cursorColor = Ember
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionChip("Shuffle نتایج", shuffle, Icons.Default.Shuffle) {
                            val next = !shuffle
                            applyShuffleToCurrentContext(next)
                        }
                        Text("  ترتیب تصادفی فقط بین نتایج Search", color = Muted, fontSize = 11.sp)
                    }
                    TrackList(searchResults, controller, onAdd = { pendingTrack = it }, onManage = { managingTrack = it }) { track -> startQueue(searchResults, track, "search") }
                }
                "playlists" -> {
                    SectionTitle("Playlists‌ها", "${playlists.size} lists")
                    OutlinedButton(onClick = { showCreatePlaylist = true }) { Text("Create Playlists +") }
                    playlists.forEach { (name, list) ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable {
                                selectedPlaylist = list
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
                                    Text("${list.size} tracks", color = Muted)
                                }
                                IconButton(onClick = { startQueue(list, list.firstOrNull() ?: return@IconButton, "playlist:$name") }) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Gold)
                                }
                            }
                        }
                    }
                }
                "playlist_detail" -> {
                    SectionTitle("محتوای Playlists", "${selectedPlaylist.size} tracks")
                    Row {
                        ActionChip("Shuffle Playlists", shuffle, Icons.Default.Shuffle) {
                            val next = !shuffle
                            applyShuffleToCurrentContext(next)
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { tab = "playlists" }) { Text("Back") }
                    }
                    TrackList(selectedPlaylist, controller, onAdd = { pendingTrack = it }, onManage = { managingTrack = it }) { track ->
                        startQueue(selectedPlaylist, track, "playlist:$selectedPlaylistName")
                    }
                }
                "player" -> PlayerScreen(controller, shuffle, repeat,
                    onShuffle = { applyShuffleToCurrentContext(!shuffle) },
                    onRepeat = {
                        repeat = when (repeat) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                        controller?.repeatMode = repeat
                    },
                    onBackToLibrary = {
                        tab = "library"
                        activeContext = "library"
                    })
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("Playlists جدید", color = TextMain) },
            text = {
                Column {
                    OutlinedTextField(value = playlistName, onValueChange = { playlistName = it },
                        label = { Text("نام Playlists") })
                    Text("بعد از Create، از دکمه + کنار هر tracks آن را به این Playlists اضافه کن.", color = Muted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (playlistName.isNotBlank() && !playlists.containsKey(playlistName.trim())) persistPlaylists(playlists + (playlistName.trim() to emptyList()))
                    playlistName = ""
                    showCreatePlaylist = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") } },
            containerColor = Surface
        )
    }

    pendingTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingTrack = null },
            title = { Text("افزودن به Playlists", color = TextMain) },
            text = {
                if (playlists.isEmpty()) {
                    Text("ابتدا یک Playlists بساز.", color = Muted)
                } else {
                    Column {
                        playlists.forEach { (name, items) ->
                            TextButton(
                                onClick = {
                                    if (items.none { it.id == track.id }) {
                                        persistPlaylists(playlists + (name to (items + track)))
                                    }
                                    pendingTrack = null
                                }
                            ) {
                                Text("$name  ·  ${items.size} tracks", color = TextMain)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingTrack = null }) { Text("Close") }
            },
            containerColor = Surface
        )
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("◆", color = Gold, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Text("AliFire", fontSize = 22.sp, fontWeight = FontWeight.Black,
            color = Gold)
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
    controller: MediaController?,
    onAdd: (Track) -> Unit,
    onPlay: (Track) -> Unit
) {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 90.dp)) {
        items(tracks, key = { it.id }) { track ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(Surface, RoundedCornerShape(8.dp))
                    .combinedClickable(onClick = { onPlay(track) }, onLongClick = { onManage(track) }).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (track.artworkUri != null) {
                    AsyncImage(
                        model = track.artworkUri,
                        contentDescription = "Artwork: ${track.title}",
                        modifier = Modifier.size(44.dp).background(Surface2, RoundedCornerShape(6.dp))
                    )
                } else {
                    Box(Modifier.size(44.dp).background(Surface2, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, null, tint = Ember)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold)
                    Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
                }
                IconButton(onClick = { onAdd(track) }) {
                    Icon(Icons.Default.Add, null, tint = Muted)
                }
                IconButton(onClick = { onPlay(track) }) {
                    Icon(Icons.Default.PlayArrow, null, tint = Gold)
                }
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector,
                       onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Ember.copy(alpha = .2f),
            selectedLabelColor = Gold,
            labelColor = TextMain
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
    var title by remember { mutableStateOf("چیزی در حال Player نیست") }
    var artist by remember { mutableStateOf("یک tracks انتخاب کن") }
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
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(controller, playing) {
        while (true) {
            position = controller?.currentPosition ?: 0L
            duration = controller?.duration?.takeIf { it > 0 } ?: 0L
            kotlinx.coroutines.delay(if (playing) 250 else 1000)
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SectionTitle("اکنون در حال Player", "NOW PLAYING")
        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(18.dp)
            .background(Brush.linearGradient(listOf(Ember, Surface2, Color(0xFF100A06))),
                RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = "Artwork: tracks در حال Player",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.GraphicEq, null, tint = Gold, modifier = Modifier.size(100.dp))
            }
        }
        Text(title, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(artist, color = Muted)
        Slider(
            value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { position = it.toLong() },
            onValueChangeFinished = { controller?.seekTo(position) },
            valueRange = 0f..(duration.coerceAtLeast(1L).toFloat()),
            colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Ember)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), color = Muted, fontSize = 11.sp)
            Text(formatTime(duration), color = Muted, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = onShuffle) {
                Icon(Icons.Default.Shuffle, null, tint = if (shuffle) Gold else Muted)
            }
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
        TextButton(onClick = onBackToLibrary) { Text("Back به All songs") }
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
                val items = buildList {
                    for (j in 0 until ids.length()) {
                        byId[ids.getLong(j)]?.let { add(it) }
                    }
                }
                put(name, items)
            }
        }
    } catch (_: Exception) {
        emptyMap()
    }
}
