package com.quranforwomen.app.data

import com.quranforwomen.app.platform.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaItemPropertyAlbumTitle
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess

actual fun createPlayerEngine(context: PlatformContext, events: PlayerEngine.Events): PlayerEngine = AvEngine(events)

/**
 * AVPlayer behind the same shape as ExoPlayer. AVPlayer reports its state through key-value
 * observing, so a small loop on the main thread watches it a few times a second instead.
 * The lock screen shows the verse, and its buttons step verse by verse.
 */
private class AvEngine(private val events: PlayerEngine.Events) : PlayerEngine {
    private val player = AVPlayer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watch: Job? = null
    private var speed = 1f
    private var wantsPlay = false
    private var wasPlaying = false
    private var wasBuffering = false
    private var title = ""
    private var artist = ""

    init {
        val commands = MPRemoteCommandCenter.sharedCommandCenter()
        commands.playCommand.addTargetWithHandler { play(); MPRemoteCommandHandlerStatusSuccess }
        commands.pauseCommand.addTargetWithHandler { pause(); MPRemoteCommandHandlerStatusSuccess }
        commands.togglePlayPauseCommand.addTargetWithHandler {
            if (wantsPlay) pause() else play()
            MPRemoteCommandHandlerStatusSuccess
        }
        commands.nextTrackCommand.addTargetWithHandler { events.onNext(); MPRemoteCommandHandlerStatusSuccess }
        commands.previousTrackCommand.addTargetWithHandler { events.onPrevious(); MPRemoteCommandHandlerStatusSuccess }
    }

    override var volume: Float
        get() = player.volume
        set(value) { player.volume = value }

    override val hasItem: Boolean get() = player.currentItem != null

    private fun seconds(value: Double): Long = if (value.isNaN() || value.isInfinite()) 0L else (value * 1000).toLong()

    override val duration: Long get() = player.currentItem?.let { seconds(CMTimeGetSeconds(it.duration)) } ?: 0L
    override val currentPosition: Long get() = seconds(CMTimeGetSeconds(player.currentTime()))

    override fun setPlaybackSpeed(speed: Float) {
        this.speed = speed
        if (player.timeControlStatus == AVPlayerTimeControlStatusPlaying) player.rate = speed
    }

    override fun load(source: String, isLocalFile: Boolean, id: String, title: String, artist: String, autoplay: Boolean) {
        val url = if (isLocalFile) NSURL.fileURLWithPath(source) else NSURL.URLWithString(source)
        if (url == null) { events.onError(); return }
        this.title = title
        this.artist = artist
        player.replaceCurrentItemWithPlayerItem(AVPlayerItem(uRL = url))
        wantsPlay = autoplay
        if (autoplay) { player.play(); player.rate = speed }
        startWatching()
        updateNowPlaying()
    }

    override fun play() {
        wantsPlay = true
        player.play()
        player.rate = speed
        startWatching()
    }

    override fun pause() {
        wantsPlay = false
        player.pause()
    }

    override fun seekTo(positionMs: Long) {
        player.seekToTime(CMTimeMakeWithSeconds(positionMs / 1000.0, 600))
    }

    override fun stopAndClear() {
        wantsPlay = false
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        watch?.cancel()
        watch = null
        report(playing = false, buffering = false)
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }

    private fun report(playing: Boolean, buffering: Boolean) {
        if (playing != wasPlaying) { wasPlaying = playing; events.onIsPlayingChanged(playing); updateNowPlaying() }
        if (buffering != wasBuffering) { wasBuffering = buffering; events.onBuffering(buffering) }
    }

    private fun startWatching() {
        if (watch?.isActive == true) return
        watch = scope.launch {
            var ended = false
            var item = player.currentItem
            while (isActive) {
                val current = player.currentItem
                if (current !== item) { item = current; ended = false }
                val status = current?.status
                if (status == AVPlayerItemStatusFailed) {
                    report(playing = false, buffering = false)
                    events.onError()
                    break
                }
                val playing = player.timeControlStatus == AVPlayerTimeControlStatusPlaying
                val waiting = player.timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate ||
                    (wantsPlay && status != AVPlayerItemStatusReadyToPlay)
                report(playing, waiting && !playing)
                val d = duration
                // A repeat seeks back to the start of the same verse.
                if (ended && d > 0 && currentPosition < d - 500) ended = false
                if (!ended && status == AVPlayerItemStatusReadyToPlay && d > 0 && currentPosition >= d - 120 && !playing && wantsPlay) {
                    ended = true
                    report(playing = false, buffering = false)
                    events.onEnded()
                }
                delay(100)
            }
        }
    }

    private fun updateNowPlaying() {
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = mapOf<Any?, Any?>(
            MPMediaItemPropertyTitle to title,
            MPMediaItemPropertyArtist to artist,
            MPMediaItemPropertyAlbumTitle to "Quran for Women",
            MPMediaItemPropertyPlaybackDuration to duration / 1000.0,
            MPNowPlayingInfoPropertyElapsedPlaybackTime to currentPosition / 1000.0,
            MPNowPlayingInfoPropertyPlaybackRate to if (wasPlaying) speed.toDouble() else 0.0,
        )
    }
}
