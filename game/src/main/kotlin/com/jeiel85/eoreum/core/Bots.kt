package com.jeiel85.eoreum.core

import kotlin.random.Random

/** Plays by itself, to see how hard the game is and whether aiming matters. */
enum class Bot(val looks: Int) { /** Throws anywhere. */ MASH(1), /** Looks at a few throws and takes the best. */ CASUAL(4), /** Looks at many. */ SKILLED(24) }

private const val DT = 1f / 120

class Played(val stages: Int, val throwsEach: Double, val seconds: Double, val drops: Double, val best: Int, val balls: Int, val score: Int)

private fun fly(run: Run, most: Float = 30f): Float { var t = 0f; while ((run.phase == Phase.FLY || run.phase == Phase.FREED) && t < most) { run.step(DT); t += DT; run.events.clear() }; return t }
private fun worth(r: Run, before: Int): Float = when (r.phase) { Phase.CRUSHED -> -1e6f; Phase.CLEAR -> 1e6f; else -> 0f } + (r.broken - before) - (r.low * 3f)

fun play(bot: Bot, seed: Int, most: Int = 40): Played {
    val rng = Random(seed); val run = Run(seed); var throws = 0; var t = 0f; var cleared = 0; val drops = ArrayList<Int>()
    while (cleared < most) {
        while (run.phase == Phase.AIM) {
            while (run.top != run.goal) { run.step(DT); t += DT }
            var at = rng.nextFloat() * 2.6f - 1.3f
            if (bot != Bot.MASH) {
                var top = -1e9f
                repeat(bot.looks) {
                    val a = rng.nextFloat() * 2.8f - 1.4f; val c = run.copy(); val b = c.broken; c.fire(a); fly(c, 14f)
                    val w = worth(c, b); if (w > top) { top = w; at = a }
                }
            }
            run.fire(at); throws++; t += 1.6f
            var in0 = 0f
            while (run.phase == Phase.FLY || run.phase == Phase.FREED) {
                run.step(DT); t += DT; in0 += DT
                for (e in run.events) if (e is Event.Crash) drops += e.cells
                run.events.clear()
                if (run.ready && in0 > (if (bot == Bot.MASH) 0f else 1.5f)) run.stomp()
                if (in0 > 40f) error("a volley that does not end: stage ${run.stage} seed $seed")
            }
        }
        if (run.phase == Phase.CRUSHED) break
        cleared++
        repeat(run.mood.picks) { run.deck.take(run.offer().let { o -> o.firstOrNull { it is Pick.Fuse } ?: o[rng.nextInt(o.size)] }); t += 2.5f }
        run.next()
    }
    return Played(cleared, throws.toDouble() / (cleared + 1), t.toDouble(), drops.average().takeIf { !it.isNaN() } ?: 0.0, run.bestDrop, run.count, run.score)
}

fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 30
    for (bot in Bot.entries) {
        val began = System.nanoTime()
        val all = (1..runs).toList().parallelStream().map { play(bot, it * 7919) }.toList()
        val s = all.map { it.stages }.sorted()
        println("%-8s stages %d %d %d (quarters), best %d | throws a stage %.1f | a run %.0f s, a stage %.0f s | a fall %.1f cells, biggest %d | balls %.0f | %.1f s".format(
            bot, s[s.size / 4], s[s.size / 2], s[s.size * 3 / 4], s.last(), all.map { it.throwsEach }.average(), all.map { it.seconds }.average(), all.map { it.seconds / (it.stages + 1) }.average(),
            all.map { it.drops }.average(), all.maxOf { it.best }, all.map { it.balls }.average(), (System.nanoTime() - began) / 1e9))
    }
}
