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
import com.jeiel85.eoreum.core.Rules
import com.jeiel85.eoreum.view.Bare
import com.jeiel85.eoreum.view.Game
import com.jeiel85.eoreum.view.Over
import java.util.zip.Deflater

private val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
private val WIDE = SIZE[0]
private val TALL = SIZE[1]

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [stage]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each (or as large as SIZE=1080x1920 in the environment says).
 * "monkey <seed> <minutes>": everything is pressed at random, to see whether something breaks (Monkey.kt).
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("얼음 깨기")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), config); return }
    if (args[0] == "monkey") { monkey(args[1].toInt(), args[2].toFloat(), "2;48210;9;6;99999;3,2,1,0,1;2,1,1,0,3,0,1,0,0,1,0,0,0,0,0,0,0,0", WIDE, TALL, config); return } else if (args[0] == "pages") { pages(args[1], config); return }
    val out = args[1]; val from = args[3].toFloat(); val until = args[4].toFloat(); val every = args[5].toFloat(); val stage = args.getOrNull(6)?.toInt() ?: 1
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    val game = Game(Bare()).also { it.seed = args[2].toInt(); it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            System.getenv("GRAIN")?.let { game.kit.grain = it.toFloat() }; game.start(); val field = game.field!!; val run = field.run
            repeat(stage - 1) { run.deck.take(run.offer().first()); run.next() }
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var t = 0f; var next = from; var held = 0f; var n = 0; var best = 0f
            while (t < until) {
                // A hand that looks before it throws.
                if (run.phase == Phase.AIM && run.top == run.goal) {
                    if (held == 0f) best = look(run)
                    held += 1f / 60; val f = (held / .6f).coerceAtMost(1f); val a = best * f + (1 - f) * -best * .4f
                    field.touch(run.stand + kotlin.math.sin(a) * 8, kotlin.math.cos(a) * 8); if (held > .9f) { field.lift(); held = 0f }
                }
                if (run.ready && run.phase == Phase.FLY) field.touch(field.buttonX, field.buttonY)
                buffer.begin(); game.render()
                if (t >= next) { next += every; val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); PixmapIO.writePNG(FileHandle("$out/%03d.png".format(n++)), p, Deflater.BEST_SPEED, true); p.dispose() }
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

/** "pages <folder>": every screen once, as after some runs. */
private fun pages(out: String, config: Lwjgl3ApplicationConfiguration) {
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    val host = Bare("0.3.0").also { it.write("save", "2;48210;9;6;512;3,2,1,0,1;2,1,1,0,3,0,1,0,0,1,0,0,0,0,0,0,0,0"); it.write("goals", "1;1,1,1,1,1,0,1,0,0" + ",0".repeat(21) + ";5,7,8;1,0,18") }
    val game = Game(host).also { it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.seed = 11 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0
            fun wait(s: Float) { var t = 0f; buffer.begin(); while (t < s) { game.render(); t += 1f / 60 }; buffer.end() }
            fun shot(name: String, after: Float = 1f) { wait(after); buffer.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); buffer.end(); PixmapIO.writePNG(FileHandle("$out/%02d-$name.png".format(n++)), p, Deflater.BEST_SPEED, true); p.dispose() }
            shot("logo", .7f); wait(1.5f); shot("title")
            for (o in listOf(Over.GOALS, Over.CAMP, Over.MUSEUM, Over.SETTINGS, Over.HOW, Over.CREDITS)) { game.show(o); shot(o.name.lowercase(), .3f) }
            game.show(Over.NONE); game.ui.tap("게임 시작"); wait(.3f); game.start(); val run = game.field!!.run; val f = game.field!!
            fun throwing(until: Phase): Boolean { var k = 0; while (run.phase != until && k++ < 60) { while (run.phase == Phase.AIM && run.top != run.goal) wait(.02f); if (run.phase == Phase.AIM) { val a = if (until == Phase.CLEAR) look(run) else 1.4f; f.touch(run.stand + kotlin.math.sin(a) * 8, kotlin.math.cos(a) * 8); f.lift() }; var t = 0f; while ((run.phase == Phase.FLY || run.phase == Phase.FREED) && t < 20f) { wait(.05f); t += .05f }; if (game.over == Over.CARDS || game.over == Over.CRUSHED) break }; return run.phase == until }
            throwing(Phase.CLEAR); shot("cards", 2.4f); game.ui.tap(game.ui.places.split("|").map { it.substringBefore(":") }.first { it != "멈춤" }); wait(1f); game.show(Over.PAUSE); shot("pause", .3f); game.show(Over.NONE)
            throwing(Phase.CRUSHED); shot("crushed", 2f); game.ui.tap("끝내기"); shot("result", 1.4f)
            // The gull with its bag, and hit.
            game.seed = 0; do { game.seed++; game.start(); val r = game.field!!.run; r.next(); r.fire(1.2f); while (r.phase == Phase.FLY) r.step(1f / 60) } while (game.field!!.run.gull == null && game.seed < 99); shot("gull", .9f)
            val q = game.field!!.run; var k = 0; while (q.gull != null && k++ < 400) { q.gull!!.let { b -> if (b.x in 2f..Rules.COLS - 2f && q.phase == Phase.AIM && q.top == q.goal) q.fire(kotlin.math.atan2(b.x + b.way * Rules.GULL * .45f - q.stand, Rules.FLOOR - b.y)) }; wait(.02f) }; shot("caught", .25f); println("$n pages"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
