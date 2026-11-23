package com.alifire.music

import android.Manifest
import android.content.ComponentName
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.alifire.music.data.AudioLibrary
import com.alifire.music.model.Track
import com.alifire.music.playback.PlaybackService
import com.alifire.music.ui.MusicApp
import com.alifire.music.ui.theme.AliFireTheme
import com.google.common.util.concurrent.MoreExecutors

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var tracks by mutableStateOf<List<Track>>(emptyList())
    private var pendingMediaChange: (() -> Unit)? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) refreshLibrary()
        requestNotificationPermission()
    }
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Android owns the notification permission result. */ }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    private val mediaChangePermission = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) pendingMediaChange?.invoke()
        pendingMediaChange = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectPlayer()
        val readPermission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, readPermission) == PackageManager.PERMISSION_GRANTED) {
            refreshLibrary()
            requestNotificationPermission()
        } else permission.launch(readPermission)

        setContent {
            AliFireTheme {
                MusicApp(
                    tracks = tracks,
                    controller = controller,
                    onRescan = ::refreshLibrary,
                    onRenameTrack = ::renameTrack,
                    onDeleteTrack = ::deleteTrack
                )
            }
        }
    }

    private fun refreshLibrary() {
        tracks = AudioLibrary.scan(this)
    }

    private fun renameTrack(track: Track, requestedName: String) {
        if (Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Renaming requires Android 11 or newer.", Toast.LENGTH_LONG).show()
            return
        }
        val name = requestedName.trim()
        if (name.isEmpty()) return
        val request = MediaStore.createWriteRequest(contentResolver, listOf(track.uri))
        pendingMediaChange = {
            val oldName = contentResolver.query(
                track.uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            val extension = oldName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
            val displayName = if (extension == null) name else "$name.$extension"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.TITLE, name)
            }
            contentResolver.update(track.uri, values, null, null)
            refreshLibrary()
        }
        mediaChangePermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private fun deleteTrack(track: Track) {
        if (Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Deleting files requires Android 11 or newer in this version.", Toast.LENGTH_LONG).show()
            return
        }
        val request = MediaStore.createDeleteRequest(contentResolver, listOf(track.uri))
        pendingMediaChange = { contentResolver.delete(track.uri, null, null); refreshLibrary() }
        mediaChangePermission.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener({ controller = future.get() }, MoreExecutors.directExecutor())
    }

    override fun onDestroy() {
        controller?.release()
        super.onDestroy()
    }
}
