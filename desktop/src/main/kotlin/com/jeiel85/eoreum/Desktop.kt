package com.jeiel85.eoreum

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.eoreum.core.Phase
import com.jeiel85.eoreum.view.Game
import java.util.zip.Deflater

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [stage]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each.
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("얼음 깨기")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(), config); return }
    val out = args[1]; val seed = args[2].toInt(); val from = args[3].toFloat(); val until = args[4].toFloat(); val every = args[5].toFloat(); val stage = args.getOrNull(6)?.toInt() ?: 1
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    val game = Game().also { it.tick = 1f / 60; it.wide = 540; it.tall = 1200 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            game.begin(seed); val run = game.field.run
            repeat(stage - 1) { run.deck.take(run.offer().first()); run.next() }
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, 540, 1200, false); var t = 0f; var next = from; var held = 0f; var n = 0; var best = 0f
            while (t < until) {
                // A hand that looks before it throws.
                if (run.phase == Phase.AIM && run.top == run.goal) {
                    if (held == 0f) best = look(run)
                    held += 1f / 60; val f = (held / .6f).coerceAtMost(1f); val a = best * f + (1 - f) * -best * .4f
                    game.field.drag(run.stand + kotlin.math.sin(a) * 8, kotlin.math.cos(a) * 8); if (held > .9f) { game.field.lift(); held = 0f }
                }
                if (run.ready && run.phase == Phase.FLY) game.field.touch(game.field.buttonX, game.field.buttonY)
                buffer.begin(); game.render()
                if (t >= next) { next += every; val p = Pixmap.createFromFrameBuffer(0, 0, 540, 1200); PixmapIO.writePNG(FileHandle("$out/%03d.png".format(n++)), p, Deflater.BEST_SPEED, true); p.dispose() }
                buffer.end(); t += 1f / 60
            }
            println("$n pictures, stage ${run.stage}, score ${run.score}, ${run.phase}, biggest ${run.bestDrop}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}

private fun look(run: com.jeiel85.eoreum.core.Run): Float {
    var best = 0f; var top = -1e9f
    for (k in 0..40) { val a = -1.35f + k * 2.7f / 40; val c = run.copy(); val b = c.broken; c.fire(a); var t = 0f; while ((c.phase == Phase.FLY || c.phase == Phase.FREED) && t < 12f) { c.step(1f / 120); c.events.clear(); t += 1f / 120 }; val w = (c.broken - b) - c.low * 3 + (if (c.phase == Phase.CLEAR) 1000 else 0); if (w > top) { top = w; best = a } }
    return best
}
