package com.salirezam.somnia.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.io.File

/**
 * Async client bridging Compose / [com.salirezam.somnia.MainActivity] with [SomniaPlaybackService]
 * via AndroidX Media3 [MediaController].
 */
class SomniaPlaybackClient(
    private val context: Context,
    private val onPlaybackEnded: () -> Unit,
    private val onDurationKnown: (Int) -> Unit
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var activeFilePath: String? = null
    private var pendingPlayRequest: PlayRequest? = null

    private data class PlayRequest(
        val filePath: String,
        val title: String,
        val artist: String,
        val artworkPath: String?
    )

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = controller ?: return
            if (playbackState == Player.STATE_READY) {
                val durMs = ctrl.duration
                if (durMs > 0L) {
                    onDurationKnown((durMs / 1000L).toInt().coerceAtLeast(1))
                }
            } else if (playbackState == Player.STATE_ENDED) {
                activeFilePath = null
                onPlaybackEnded()
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val appCtx = context.applicationContext
        val token = SessionToken(appCtx, ComponentName(appCtx, SomniaPlaybackService::class.java))
        val future = MediaController.Builder(appCtx, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val ctrl = future.get()
                    controller = ctrl
                    ctrl.addListener(playerListener)
                    pendingPlayRequest?.let { req ->
                        pendingPlayRequest = null
                        playOrResumeLocalFile(req.filePath, req.title, req.artist, req.artworkPath)
                    }
                }
            },
            ContextCompat.getMainExecutor(appCtx)
        )
    }

    fun playOrResumeLocalFile(
        filePath: String,
        title: String,
        artist: String,
        artworkPath: String?
    ) {
        val ctrl = controller
        if (ctrl == null) {
            pendingPlayRequest = PlayRequest(filePath, title, artist, artworkPath)
            connect()
            return
        }
        if (activeFilePath == filePath && ctrl.mediaItemCount > 0) {
            if (!ctrl.isPlaying) {
                ctrl.play()
            }
            return
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
        if (!artworkPath.isNullOrBlank() && File(artworkPath).exists()) {
            metadataBuilder.setArtworkUri(Uri.fromFile(File(artworkPath)))
        }
        val item = MediaItem.Builder()
            .setUri(Uri.fromFile(File(filePath)))
            .setMediaMetadata(metadataBuilder.build())
            .build()
        activeFilePath = filePath
        ctrl.setMediaItem(item)
        ctrl.prepare()
        ctrl.play()
    }

    fun pause() {
        pendingPlayRequest = null
        controller?.pause()
    }

    fun stopAndClear() {
        pendingPlayRequest = null
        activeFilePath = null
        controller?.stop()
        controller?.clearMediaItems()
    }

    fun seekToMs(targetMs: Long) {
        val ctrl = controller ?: return
        val dur = ctrl.duration
        if (dur > 0L) {
            ctrl.seekTo(targetMs.coerceIn(0L, dur))
        }
    }

    fun setVolume(volume: Float) {
        controller?.volume = volume.coerceIn(0f, 1f)
    }

    val isPlaying: Boolean
        get() = controller?.isPlaying == true

    val currentPositionMs: Long
        get() = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L

    val durationMs: Long
        get() = controller?.duration?.takeIf { it > 0L } ?: 0L

    fun release() {
        pendingPlayRequest = null
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}
