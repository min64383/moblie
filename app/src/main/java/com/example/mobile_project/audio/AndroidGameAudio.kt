package com.example.mobile_project.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.example.mobile_project.R

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val effectsEnabled: Boolean = true,
    val musicVolume: Float = 0.20f,
    val effectsVolume: Float = 0.65f
)

/** Activity-owned player: music survives screen changes; no audio outlives the Activity. */
class AndroidGameAudio(context: Context) : GameAudio {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("pooang_audio", Context.MODE_PRIVATE)
    var settings by mutableStateOf(AudioSettings(
        preferences.getBoolean("music_enabled", true),
        preferences.getBoolean("effects_enabled", true),
        preferences.getFloat("music_volume", 0.20f).coerceIn(0f, 1f),
        preferences.getFloat("effects_volume", 0.65f).coerceIn(0f, 1f)
    ))
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private var foreground = false
    private var released = false
    private var focused = false
    private var focusRequested = false
    private var focusInterrupted = false
    private var systemDucked = false
    private var music: MediaPlayer? = null
    private var musicPrepared = false
    private val soundIds = mutableMapOf<GameSound, Int>()
    private val loaded = mutableSetOf<Int>()
    private val lastPlayed = mutableMapOf<GameSound, Long>()
    private var pending: Pair<GameSound, Long>? = null
    private data class Active(val sound: GameSound, val finish: Runnable)
    private val active = mutableMapOf<Int, Active>()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener({ change ->
            if (!released) when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focused = true
                    systemDucked = false
                    focusInterrupted = false
                    syncMusic()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    systemDucked = true
                    updateMusicVolume()
                }
                AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    focused = false
                    focusInterrupted = true
                    if (change == AudioManager.AUDIOFOCUS_LOSS) focusRequested = false
                    pausePlayback()
                }
            }
        }, handler)
        .build()

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                focusInterrupted = true
                pausePlayback()
                abandonFocus()
            }
        }
    }

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (!released && status == 0) {
                loaded.add(id)
                val waiting = pending
                if (waiting != null && soundIds[waiting.first] == id) {
                    pending = null
                    if (SystemClock.elapsedRealtime() - waiting.second <= 500) play(waiting.first)
                }
            }
        }
        GameSound.values().forEach { sound ->
            soundIds[sound] = pool.load(app, resource(sound), 1)
        }
        ContextCompat.registerReceiver(app, noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun resume() {
        if (released) return
        foreground = true
        focusInterrupted = false
        syncMusic()
    }

    fun pause() {
        foreground = false
        pausePlayback()
        abandonFocus()
    }

    fun updateSettings(value: AudioSettings) {
        if (released) return
        settings = value.copy(
            musicVolume = value.musicVolume.coerceIn(0f, 1f),
            effectsVolume = value.effectsVolume.coerceIn(0f, 1f)
        )
        preferences.edit()
            .putBoolean("music_enabled", settings.musicEnabled)
            .putBoolean("effects_enabled", settings.effectsEnabled)
            .putFloat("music_volume", settings.musicVolume)
            .putFloat("effects_volume", settings.effectsVolume)
            .apply()
        if (!settings.effectsEnabled || settings.effectsVolume == 0f) stopEffects()
        active.forEach { (id, effect) ->
            val volume = effectVolume(effect.sound)
            pool.setVolume(id, volume, volume)
        }
        focusInterrupted = false // A deliberate settings change can resume after unplugging.
        if (!hasAudibleSettings()) {
            pausePlayback()
            abandonFocus()
        } else syncMusic()
    }

    override fun play(sound: GameSound) {
        if (released || !foreground || !settings.effectsEnabled || settings.effectsVolume <= 0f) return
        if (!ensureFocus()) return
        val now = SystemClock.elapsedRealtime()
        val cooldown = if (sound == GameSound.TAP || sound == GameSound.SELECT) 65L else 180L
        if (now - (lastPlayed[sound] ?: -10_000L) < cooldown) return
        val id = soundIds[sound] ?: return
        if (id !in loaded) {
            // Never queue a burst of clicks or play an old result after returning to the app.
            if (pending == null || sound !in setOf(GameSound.TAP, GameSound.SELECT)) pending = sound to now
            return
        }
        // Replace the same cue during rapid taps instead of stacking copies.
        active.filterValues { it.sound == sound }.keys.toList().forEach(::stopStream)
        val volume = effectVolume(sound)
        val stream = pool.play(id, volume, volume, if (isResult(sound)) 2 else 1, 0, 1f)
        if (stream == 0) return
        lastPlayed[sound] = now
        val finish = Runnable {
            active.remove(stream)
            updateMusicVolume()
        }
        active[stream] = Active(sound, finish)
        handler.postDelayed(finish, durationMs(sound))
        updateMusicVolume()
    }

    fun release() {
        if (released) return
        pause()
        released = true
        handler.removeCallbacksAndMessages(null)
        app.unregisterReceiver(noisyReceiver)
        pool.setOnLoadCompleteListener(null)
        pool.release()
        music?.setOnPreparedListener(null)
        music?.setOnErrorListener(null)
        music?.release()
        music = null
    }

    private fun hasAudibleSettings() =
        (settings.musicEnabled && settings.musicVolume > 0f) ||
            (settings.effectsEnabled && settings.effectsVolume > 0f)

    private fun ensureFocus(): Boolean {
        if (!foreground || focusInterrupted || released) return false
        if (!focused) {
            focused = manager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            focusRequested = focused
        }
        return focused
    }

    private fun abandonFocus() {
        if (focusRequested) manager.abandonAudioFocusRequest(focusRequest)
        focusRequested = false
        focused = false
        systemDucked = false
    }

    private fun syncMusic() {
        if (released) return
        if (!foreground || !settings.musicEnabled || settings.musicVolume <= 0f || !ensureFocus()) {
            if (musicPrepared) music?.pause()
            return
        }
        if (music == null) {
            val player = MediaPlayer()
            music = player
            try {
                player.setAudioAttributes(attributes)
                app.resources.openRawResourceFd(R.raw.bgm_main).use { fd ->
                    player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
                player.isLooping = true
                player.setOnPreparedListener {
                    if (!released && music === it) {
                        musicPrepared = true
                        syncMusic()
                    }
                }
                player.setOnErrorListener { failed, what, extra ->
                    Log.w("PooangAudio", "Music unavailable ($what/$extra)")
                    if (music === failed) { music = null; musicPrepared = false }
                    failed.release()
                    true
                }
                player.prepareAsync()
            } catch (error: Exception) {
                Log.w("PooangAudio", "Cannot prepare music", error)
                player.release()
                music = null
                musicPrepared = false
            }
        } else if (musicPrepared) {
            updateMusicVolume()
            if (music?.isPlaying == false) music?.start()
        }
    }

    private fun updateMusicVolume() {
        if (!musicPrepared || released) return
        val duck = if (systemDucked || active.values.any { isResult(it.sound) }) 0.25f else 1f
        val volume = if (settings.musicEnabled) settings.musicVolume * duck else 0f
        music?.setVolume(volume, volume)
    }

    private fun pausePlayback() {
        pending = null
        lastPlayed.clear()
        if (musicPrepared) music?.pause()
        stopEffects()
    }

    private fun stopEffects() {
        active.keys.toList().forEach(::stopStream)
        updateMusicVolume()
    }

    private fun stopStream(id: Int) {
        active.remove(id)?.let { handler.removeCallbacks(it.finish) }
        pool.stop(id)
    }

    private fun effectVolume(sound: GameSound) = settings.effectsVolume * when (sound) {
        GameSound.TAP -> 0.42f
        GameSound.SELECT -> 0.50f
        GameSound.POP -> 0.60f
        GameSound.CELEBRATE -> 0.55f
        else -> 0.80f
    }

    private fun isResult(sound: GameSound) = sound in setOf(
        GameSound.COMPLETE, GameSound.SUCCESS, GameSound.FAILURE, GameSound.CELEBRATE
    )

    private fun durationMs(sound: GameSound): Long = when (sound) {
        GameSound.TAP, GameSound.SELECT -> 250
        GameSound.POP -> 400
        GameSound.COMPLETE -> 800
        GameSound.SUCCESS -> 1650
        GameSound.CELEBRATE -> 3550
        GameSound.FAILURE -> 1300
        GameSound.DENIED -> 800
        GameSound.NOTICE -> 500
        GameSound.DAY_END -> 1500
    }

    private fun resource(sound: GameSound): Int = when (sound) {
        GameSound.TAP -> R.raw.sfx_tap
        GameSound.SELECT -> R.raw.sfx_select
        GameSound.POP -> R.raw.sfx_pop
        GameSound.COMPLETE -> R.raw.sfx_complete
        GameSound.SUCCESS -> R.raw.sfx_success
        GameSound.CELEBRATE -> R.raw.sfx_celebrate
        GameSound.FAILURE -> R.raw.sfx_failure
        GameSound.DENIED -> R.raw.sfx_denied
        GameSound.NOTICE -> R.raw.sfx_notice
        GameSound.DAY_END -> R.raw.sfx_day_end
    }
}
