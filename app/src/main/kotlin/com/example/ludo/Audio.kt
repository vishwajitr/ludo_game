package com.example.ludo

import android.content.Context
import android.animation.ValueAnimator
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import ludo.engine.Color

enum class Sfx { ROLL, STEP, CAPTURE, HOME, WIN }

private val PITCH = mapOf(Color.RED to 1f, Color.GREEN to 1.26f, Color.YELLOW to .8f, Color.BLUE to 1.5f, Color.PURPLE to 1.12f, Color.ORANGE to .9f)

class SoundFx(context: Context) {
    var enabled = true
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = mapOf(
        Sfx.ROLL to R.raw.roll, Sfx.STEP to R.raw.step, Sfx.CAPTURE to R.raw.capture, Sfx.HOME to R.raw.home, Sfx.WIN to R.raw.win,
    ).mapValues { (_, res) -> pool.load(context, res, 1) }

    /** Each player gets the same sounds at a different pitch (playback rate), so you can hear whose move it is. */
    fun play(s: Sfx, color: Color? = null) {
        if (enabled) pool.play(ids.getValue(s), 1f, 1f, 1, 0, color?.let { PITCH.getValue(it) } ?: 1f)
    }
    fun release() = pool.release()
}

/** Background tunes to choose from. Saved by name, so don't rename them. */
enum class Track(val label: String, val res: Int) {
    CLASSIC("Classic", R.raw.music_classic), HAPPY("Happy", R.raw.music_happy), DESI("Desi", R.raw.music_desi),
    CHILL("Chill", R.raw.music_chill), NATURE("Nature", R.raw.music_nature),
}

/** Looping background music, created lazily so it costs nothing when switched off. Fades in, so it never starts with a jolt. */
class Music(private val context: Context) {
    private var player: MediaPlayer? = null
    private var track: Track? = null
    private var fade: ValueAnimator? = null
    private var level = 0f

    /** Loudness as chosen in Settings, 0..1. Squared because that is how loudness is heard; even the top is quiet enough to sit behind the game. */
    var volume = .5f
        set(v) { field = v; apply() }

    private fun apply() { val g = .16f * volume * volume * level; player?.setVolume(g, g) }

    fun start(t: Track) {
        if (t != track) release()
        track = t
        if (player == null) player = MediaPlayer.create(context, t.res)?.apply { isLooping = true }
        if (player?.isPlaying == true) return
        level = 0f; apply()
        player?.start()
        fade?.cancel()
        fade = ValueAnimator.ofFloat(0f, 1f).apply { duration = 1500; addUpdateListener { level = it.animatedValue as Float; apply() }; start() }
    }
    fun pause() { fade?.cancel(); player?.takeIf { it.isPlaying }?.pause() }
    fun release() { fade?.cancel(); player?.release(); player = null }
}
