package com.quranforwomen.app.data

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

actual fun createPlayerEngine(context: Context, events: PlayerEngine.Events): PlayerEngine = ExoEngine(context, events)

/** ExoPlayer, shared with PlaybackService for the lock screen and headphones. */
class ExoEngine(private val context: Context, val events: PlayerEngine.Events) : PlayerEngine {
    val exo: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) = events.onIsPlayingChanged(playing)
                override fun onPlaybackStateChanged(state: Int) {
                    events.onBuffering(state == Player.STATE_BUFFERING)
                    if (state == Player.STATE_ENDED) events.onEnded()
                }
                override fun onPlayerError(error: PlaybackException) = events.onError()
            })
        }

    override var volume: Float
        get() = exo.volume
        set(value) { exo.volume = value }
    override val hasItem: Boolean get() = exo.currentMediaItem != null
    override val duration: Long get() = exo.duration
    override val currentPosition: Long get() = exo.currentPosition
    override fun setPlaybackSpeed(speed: Float) = exo.setPlaybackSpeed(speed)
    override fun play() = exo.play()
    override fun pause() = exo.pause()
    override fun seekTo(positionMs: Long) = exo.seekTo(positionMs)
    override fun stopAndClear() {
        exo.stop()
        exo.clearMediaItems()
    }

    override fun load(source: String, isLocalFile: Boolean, id: String, title: String, artist: String, autoplay: Boolean) {
        ensureService()
        val uri = if (isLocalFile) android.net.Uri.fromFile(java.io.File(source)).toString() else source
        val item = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle("Quran for Women").build(),
            )
            .build()
        exo.setMediaItem(item)
        exo.prepare()
        exo.playWhenReady = autoplay
    }

    private var serviceStarted = false

    /** Connecting a controller starts PlaybackService, which shows the lock screen controls. */
    private fun ensureService() {
        if (serviceStarted) return
        serviceStarted = true
        val token = androidx.media3.session.SessionToken(context, ComponentName(context, PlaybackService::class.java))
        androidx.media3.session.MediaController.Builder(context, token).buildAsync()
    }
}

/** Hosts the media session so recitation keeps going with the screen off, with lock screen controls. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val engine = com.quranforwomen.app.AppGraph.get(this).player.player as ExoEngine
        // The player holds one verse at a time, so the lock screen and headphone buttons for
        // next and previous are routed to the app's own verse by verse steps.
        val forwarding = object : androidx.media3.common.ForwardingPlayer(engine.exo) {
            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT).add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS).add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()

            override fun isCommandAvailable(command: Int): Boolean =
                command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                    command == Player.COMMAND_SEEK_TO_PREVIOUS || command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                    super.isCommandAvailable(command)

            override fun seekToNext() = engine.events.onNext()
            override fun seekToNextMediaItem() = engine.events.onNext()
            override fun seekToPrevious() = engine.events.onPrevious()
            override fun seekToPreviousMediaItem() = engine.events.onPrevious()
        }
        session = MediaSession.Builder(this, forwarding).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run { release() }
        session = null
        super.onDestroy()
    }
}
