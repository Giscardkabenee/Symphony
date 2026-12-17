package com.symphony.music.playback

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.provider.MediaStore
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Format
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.symphony.music.MainActivity
import com.symphony.music.data.AppSettings
import com.symphony.music.data.ListeningStats
import com.symphony.music.data.Prefs
import com.symphony.music.widget.PlayerWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch

/** Background playback, media notification, lock screen and headset controls. */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var stopOnClose = false
    private var exo: ExoPlayer? = null
    private var preferUsb = false
    private var wantBitPerfect = false
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            applyOutputDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            applyOutputDevice()
        }
    }
    private var virtualizer: Virtualizer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var appliedEffects: List<Int>? = null
    private var fader: ExoPlayer? = null
    private var automix: AutoMix? = null
    private var djVoice: DjVoice? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        // The sample format is fixed when the player is built, so it is read once at start.
        val initial = runBlocking { Prefs(this@PlaybackService).flow.first() }
        PlaybackInfo.floatOutput.value = initial.floatOutput
        val renderers = SymphonyRenderers(this, 0).setEnableAudioFloatOutput(initial.floatOutput)
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(attributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo = player
        SleepTimer.player = player
        PlayerWidget.player = player
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onEvents(player: androidx.media3.common.Player, events: androidx.media3.common.Player.Events) {
                // Keep the home-screen widget in step with the player.
                PlayerWidget.refresh(this@PlaybackService)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Listening time for the "your listening" card.
                if (isPlaying) ListeningStats.begin(player.currentMediaItem?.mediaId?.toLongOrNull(), player.mediaMetadata.artist?.toString())
                else ListeningStats.end()
                // The opening words of a DJ set, once the first song has started.
                if (isPlaying && DjSession.active && DjSession.intro) djVoice?.announce(player.currentMediaItem)
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (player.isPlaying) ListeningStats.begin(mediaItem?.mediaId?.toLongOrNull(), mediaItem?.mediaMetadata?.artist?.toString())
                // A skip during a DJ set gets its own announcement (mixes announce from AutoMix).
                if (DjSession.active && !DjSession.intro && reason == androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_SEEK && player.volume > 0.5f) {
                    djVoice?.announce(mediaItem)
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason == androidx.media3.common.Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    SleepTimer.onTrackEnded()
                }
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                PlaybackInfo.sampleRate.value = format.sampleRate
                applyBitPerfect(format.sampleRate, format.pcmEncoding)
                syncEffects()
                PlaybackInfo.input.value = PlaybackInfo.Input(
                    mime = format.sampleMimeType,
                    sampleRate = format.sampleRate,
                    channels = format.channelCount,
                    bitrate = if (format.averageBitrate > 0) format.averageBitrate else format.bitrate,
                    pcmEncoding = format.pcmEncoding,
                )
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                PlaybackInfo.decoder.value = decoderName
            }

            override fun onAudioTrackInitialized(
                eventTime: AnalyticsListener.EventTime,
                audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig,
            ) {
                PlaybackInfo.output.value = PlaybackInfo.Output(
                    encoding = audioTrackConfig.encoding,
                    sampleRate = audioTrackConfig.sampleRate,
                    channels = Integer.bitCount(audioTrackConfig.channelConfig),
                    offload = audioTrackConfig.offload,
                )
            }
        })
        (getSystemService(AUDIO_SERVICE) as AudioManager).registerAudioDeviceCallback(deviceCallback, null)
        // Stereo widening effect; not every phone provides it.
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val audioSessionId = audioManager.generateAudioSessionId()
        player.audioSessionId = audioSessionId
        virtualizer = try {
            Virtualizer(0, audioSessionId).apply { if (strengthSupported) setStrength(1000) }
        } catch (e: Exception) {
            null
        }
        PlaybackInfo.audioSessionId.value = audioSessionId
        // Second player for AutoMix: same sound path and effects, never takes audio focus.
        val second = ExoPlayer.Builder(this, SymphonyRenderers(this, 1).setEnableAudioFloatOutput(initial.floatOutput))
            .setAudioAttributes(attributes, false)
            .build()
        second.audioSessionId = audioSessionId
        fader = second
        djVoice = DjVoice(this, player)
        Loudness.follow(this, player, 0, scope)
        Loudness.follow(this, second, 1, scope)
        ListeningStats.init(this)
        scope.launch {
            while (true) {
                kotlinx.coroutines.delay(30_000)
                ListeningStats.checkpoint()
            }
        }
        automix = AutoMix(this, player, second, scope) { item -> djVoice?.announce(item) }.also { it.start() }
        equalizer = try { Equalizer(0, audioSessionId) } catch (e: Exception) { null }
        bassBoost = try { BassBoost(0, audioSessionId) } catch (e: Exception) { null }
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // The Symphony bars in the media controls instead of the default play icon.
        setMediaNotificationProvider(
            androidx.media3.session.DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(com.symphony.music.R.drawable.ic_notification)
            }
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(SessionCallback())
            .setCustomLayout(buttons(false, player.shuffleModeEnabled))
            .build()
        // Favourite and shuffle buttons in the notification and the quick-settings player.
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = refreshButtons()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = refreshButtons()
        })
        scope.launch {
            Prefs(this@PlaybackService).flow.collect {
                currentSettings = it
                stopOnClose = it.stopOnClose
                preferUsb = it.usbDac
                wantBitPerfect = it.bitPerfect
                applyOutputDevice()
                automix?.enabled = it.automix
                HeadphoneEq.set(it.headphone, it.headphoneOn)
                Spatial3d.set(it.spatial, it.spatialAmount, it.spatialRoom)
                DjSession.voiceOn = it.djVoice
                DjSession.userName = it.userName
                automix?.fadeMs = it.automixSeconds * 1000L
                favorites = it.favorites.toHashSet()
                refreshButtons()
            }
        }
    }

    private var favorites: Set<Long> = emptySet()
    private var shownButtons: Pair<Boolean, Boolean>? = null

    private fun buttons(favorite: Boolean, shuffle: Boolean): List<androidx.media3.session.CommandButton> = listOf(
        androidx.media3.session.CommandButton.Builder()
            .setDisplayName(getString(if (favorite) com.symphony.music.R.string.remove_favorite else com.symphony.music.R.string.add_favorite))
            .setIconResId(if (favorite) com.symphony.music.R.drawable.ic_n_heart_filled else com.symphony.music.R.drawable.ic_n_heart)
            .setSessionCommand(androidx.media3.session.SessionCommand(CMD_FAVORITE, android.os.Bundle.EMPTY))
            .build(),
        androidx.media3.session.CommandButton.Builder()
            .setDisplayName(getString(com.symphony.music.R.string.shuffle))
            .setIconResId(if (shuffle) com.symphony.music.R.drawable.ic_n_shuffle_on else com.symphony.music.R.drawable.ic_n_shuffle)
            .setSessionCommand(androidx.media3.session.SessionCommand(CMD_SHUFFLE, android.os.Bundle.EMPTY))
            .build(),
    )

    /** Redraws the two buttons when the song, its favourite state or shuffle changes. */
    private fun refreshButtons() {
        val player = exo ?: return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull()
        val state = (id != null && id in favorites) to player.shuffleModeEnabled
        if (state == shownButtons) return
        shownButtons = state
        session?.setCustomLayout(buttons(state.first, state.second))
    }

    /** Equalizer, bass boost and stereo widening, re-applied only when one of them changed. */
    private var currentSettings: AppSettings? = null

    private fun syncEffects() {
        val settings = currentSettings ?: return
        val direct = PlaybackInfo.bitPerfect.value
        exo?.let { Loudness.setEnabled(settings.normalize && !direct, this, it, scope) }
        exo?.skipSilenceEnabled = settings.skipSilence && !direct
        applyEffects(settings, direct)
    }

    private fun applyEffects(settings: AppSettings, direct: Boolean) {
        val wanted = listOf(if (direct) 1 else 0, if (settings.eqEnabled) 1 else 0, if (settings.spatial) 1 else 0, settings.bassBoost, settings.virtualizer) + settings.eqLevels
        if (wanted == appliedEffects) return
        appliedEffects = wanted
        try {
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                val centers = listOf(60, 230, 910, 3600, 14000)
                for (band in 0 until eq.numberOfBands.toInt()) {
                    // Each band of the phone follows the nearest of the five bands on screen.
                    val hz = eq.getCenterFreq(band.toShort()) / 1000
                    val nearest = centers.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(centers[it].toDouble()) - kotlin.math.ln(hz.coerceAtLeast(1).toDouble())) } ?: 0
                    val level = (settings.eqLevels.getOrElse(nearest) { 0 } * 100).coerceIn(range[0].toInt(), range[1].toInt())
                    eq.setBandLevel(band.toShort(), level.toShort())
                }
                eq.enabled = !direct && settings.eqEnabled
            }
        } catch (e: Exception) {
            // Equalizer unavailable on this device.
        }
        try {
            bassBoost?.let { bass ->
                if (bass.strengthSupported) bass.setStrength(settings.bassBoost.toShort())
                bass.enabled = !direct && settings.eqEnabled && settings.bassBoost > 0
            }
        } catch (e: Exception) {
            // Effect unavailable on this device.
        }
        try {
            virtualizer?.let { wide ->
                val slider = !direct && !settings.spatial && settings.eqEnabled && settings.virtualizer > 0
                if (wide.strengthSupported && slider) wide.setStrength(settings.virtualizer.toShort())
                wide.enabled = slider
            }
        } catch (e: Exception) {
            // Effect unavailable on this device.
        }
    }

    /**
     * Bit-perfect USB (Android 14+): asks Android to switch the USB DAC's mixer to the song's own
     * sample rate and pass the samples through untouched. Undone when off or when the DAC is unplugged.
     */
    private fun applyBitPerfect(rate: Int = PlaybackInfo.sampleRate.value, pcm: Int = androidx.media3.common.Format.NO_VALUE) {
        if (android.os.Build.VERSION.SDK_INT < 34) { PlaybackInfo.bitPerfect.value = false; return }
        val manager = getSystemService(AUDIO_SERVICE) as AudioManager
        val usb = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val media = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        try {
            if (!wantBitPerfect || usb == null || rate <= 0) {
                if (usb != null) manager.clearPreferredMixerAttributes(media, usb)
                PlaybackInfo.bitPerfect.value = false
                return
            }
            val options = manager.getSupportedMixerAttributes(usb)
                .filter { it.mixerBehavior == android.media.AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT && it.format.sampleRate == rate }
            // The encoding the player hands over: float when 32-bit output is on, else the file's own.
            val wanted = if (PlaybackInfo.floatOutput.value) android.media.AudioFormat.ENCODING_PCM_FLOAT
                else if (pcm != androidx.media3.common.Format.NO_VALUE) pcm else android.media.AudioFormat.ENCODING_PCM_16BIT
            val choice = options.firstOrNull { it.format.encoding == wanted } ?: options.firstOrNull()
            if (choice != null) {
                PlaybackInfo.bitPerfect.value = manager.setPreferredMixerAttributes(media, usb, choice)
            } else {
                manager.clearPreferredMixerAttributes(media, usb)
                PlaybackInfo.bitPerfect.value = false
            }
        } catch (e: Exception) {
            PlaybackInfo.bitPerfect.value = false
        }
    }

    /** Sends sound to a connected USB DAC or USB headset when the user asked for it. */
    private fun applyOutputDevice() {
        applyBitPerfect()
        syncEffects()
        val player = exo ?: return
        val manager = getSystemService(AUDIO_SERVICE) as AudioManager
        val usb = if (preferUsb || wantBitPerfect) {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
        } else {
            null
        }
        try {
            fader?.setPreferredAudioDevice(usb)
            player.setPreferredAudioDevice(usb)
        } catch (e: Exception) {
            // Routing stays with the system.
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (stopOnClose) {
            player?.stop()
            stopSelf()
            return
        }
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        ListeningStats.end()
        scope.cancel()
        (getSystemService(AUDIO_SERVICE) as AudioManager).unregisterAudioDeviceCallback(deviceCallback)
        exo = null
        PlaybackInfo.bitPerfect.value = false
        automix?.stop()
        automix = null
        djVoice?.release()
        djVoice = null
        fader?.release()
        fader = null
        SleepTimer.cancel()
        SleepTimer.player = null
        PlayerWidget.player = null
        PlayerWidget.refresh(this)
        try {
            virtualizer?.release()
        } catch (e: Exception) {
            // Already released.
        }
        virtualizer = null
        try {
            equalizer?.release()
            bassBoost?.release()
        } catch (e: Exception) {
            // Already released.
        }
        equalizer = null
        bassBoost = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Items sent by the app carry only an id: the playable address is rebuilt here. */
    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val builder = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
            if (controller.isTrusted || controller.uid == applicationInfo.uid) builder
                .add(androidx.media3.session.SessionCommand(CMD_FAVORITE, android.os.Bundle.EMPTY))
                .add(androidx.media3.session.SessionCommand(CMD_SHUFFLE, android.os.Bundle.EMPTY))
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(builder.build()).build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: android.os.Bundle,
        ): ListenableFuture<androidx.media3.session.SessionResult> {
            if (!controller.isTrusted && controller.uid != applicationInfo.uid) {
                return Futures.immediateFuture(androidx.media3.session.SessionResult(
                    androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED))
            }
            val player = session.player
            when (customCommand.customAction) {
                CMD_SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled
                CMD_FAVORITE -> {
                    val id = player.currentMediaItem?.mediaId?.toLongOrNull()
                    if (id != null && id >= 0) {
                        // Shown at once; the saved list follows and confirms it.
                        favorites = if (id in favorites) favorites - id else favorites + id
                        refreshButtons()
                        scope.launch { Prefs(this@PlaybackService).toggleFavorite(id) }
                    }
                }
            }
            return Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val local = controller.uid == applicationInfo.uid
            val resolved = mediaItems.mapNotNull { item ->
                val id = item.mediaId.toLongOrNull()
                when {
                    // External controllers must not turn the service into a file or network proxy.
                    !local && (id == null || id < 0) -> null
                    // Radio streams carry their own address.
                    id == null || id < 0 -> item.buildUpon().setUri(item.requestMetadata.mediaUri).build()
                    else -> item.buildUpon()
                        .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
                        .build()
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }
}

private const val CMD_FAVORITE = "symphony.favorite"
private const val CMD_SHUFFLE = "symphony.shuffle"

/** Standard renderers, with the headphone correction added to the audio path. */
private class SymphonyRenderers(context: android.content.Context, private val role: Int) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: android.content.Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): androidx.media3.exoplayer.audio.AudioSink? =
        androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf<androidx.media3.common.audio.AudioProcessor>(ParametricEqProcessor(role)))
            .build()
}
