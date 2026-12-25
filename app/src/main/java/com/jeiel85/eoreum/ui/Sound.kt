package com.jeiel85.eoreum.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the rink asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** The snowball is struck with the plank. */
    fun plank()
    /** It comes back off a side or the ledge overhead. */
    fun wall()
    /** A thick block is knocked but holds. */
    fun crack()
    /** A block breaks. */
    fun broke()
    /** A fish is caught. */
    fun fish()
    /** A snowball is dropped. */
    fun dropped()
    /** A sheet of ice is cleared. */
    fun cleared()
    /** The game is over. */
    fun end()
}

/** Small sounds made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var wood: Int? = null
    @Volatile private var tick: Int? = null
    @Volatile private var chip: Int? = null
    @Volatile private var glass: Int? = null
    @Volatile private var blip: Int? = null
    @Volatile private var fall: Int? = null
    @Volatile private var chime: Int? = null
    @Volatile private var home: Int? = null
    private var turn = 0

    init {
        // Making the waves takes a moment on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A hiss that is the same every time: a number between -1 and 1 for each sample. */
            fun hiss(t: Double) = (sin((t * RATE).toInt() * 12.9898) * 43758.5453).let { it - Math.floor(it) } * 2 - 1
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-6 * d) * (d / .004).coerceAtMost(1.0) }
            wood = load("wood-v1", .16) { t -> (sin(2 * PI * (230 - 260 * t) * t) * exp(-28 * t) + hiss(t) * exp(-90 * t) * .25) * (t / .002).coerceAtMost(1.0) * .5 }
            tick = load("tick-v1", .08) { t -> sin(2 * PI * 520 * t) * exp(-70 * t) * (t / .002).coerceAtMost(1.0) * .22 }
            chip = load("chip-v1", .14) { t -> (hiss(t) * exp(-45 * t) * .35 + sin(2 * PI * 1700 * t) * exp(-55 * t) * .2) * (t / .001).coerceAtMost(1.0) }
            glass = load("glass-v1", .32) { t -> ((sin(2 * PI * 2093 * t) + .6 * sin(2 * PI * 3136 * t) + .35 * sin(2 * PI * 4186 * t)) * exp(-20 * t) * .16 + hiss(t) * exp(-55 * t) * .22) * (t / .001).coerceAtMost(1.0) }
            blip = load("blip-v1", .4) { t -> (note(t, 0.0, 659.3) + note(t, .08, 987.8)) * .25 }
            fall = load("fall-v1", .45) { t -> sin(2 * PI * (300 - 260 * t) * t) * exp(-7 * t) * (t / .004).coerceAtMost(1.0) * .35 }
            chime = load("chime-v1", .9) { t -> (note(t, 0.0, 523.3) + note(t, .1, 659.3) + note(t, .2, 784.0) + note(t, .3, 1046.5)) * .2 }
            home = load("home-v1", 1.3) { t -> (note(t, 0.0, 392.0) + note(t, .14, 329.6) + note(t, .28, 293.7) + note(t, .42, 261.6)) * .22 }
        }
    }

    override fun plank() = play(wood, .7f)
    override fun wall() = play(tick, .4f)
    override fun crack() = play(chip, .6f)
    /** (Ice breaks a little higher or lower each time.) */
    override fun broke() { if (on) glass?.let { pool.play(it, .6f, .6f, 1, 0, .9f + (turn++ % 5) * .06f) } }
    override fun fish() = play(blip, .6f)
    override fun dropped() = play(fall, .6f)
    override fun cleared() = play(chime, .6f)
    override fun end() = play(home, .6f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Eoreum", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
