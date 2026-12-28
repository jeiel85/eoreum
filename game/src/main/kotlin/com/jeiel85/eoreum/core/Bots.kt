package com.jeiel85.eoreum.core

import kotlin.random.Random

/** Plays by itself, to see how hard the game is and whether aiming matters. */
enum class Bot(val looks: Int) { /** Throws anywhere. */ MASH(1), /** Looks at a few throws and takes the best. */ CASUAL(4), /** Looks at many. */ SKILLED(24) }

private const val DT = 1f / 120

class Played(val stages: Int, val throwsEach: Double, val seconds: Double, val drops: Double, val best: Int, val balls: Int, val score: Int)

private fun fly(run: Run, most: Float = 30f): Float { var t = 0f; while ((run.phase == Phase.FLY || run.phase == Phase.FREED) && t < most) { run.step(DT); t += DT; run.events.clear() }; return t }
private fun worth(r: Run, before: Int): Float = when (r.phase) { Phase.CRUSHED -> -1e6f; Phase.CLEAR -> 1e6f; else -> 0f } + (r.broken - before) - (r.low * 3f)

fun play(bot: Bot, seed: Int, most: Int = 40, took: (Run, Pick) -> Unit = { _, _ -> }, see: (Run, Event) -> Unit = { _, _ -> }): Played {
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
                for (e in run.events) { see(run, e); if (e is Event.Crash) drops += e.cells }
                run.events.clear()
                if (run.ready && in0 > (if (bot == Bot.MASH) 0f else 1.5f)) run.stomp()
                if (in0 > 40f) error("a volley that does not end: stage ${run.stage} seed $seed")
            }
        }
        if (run.phase == Phase.CRUSHED) break
        cleared++
        repeat(run.mood.picks) { val p = run.offer().let { o -> o.firstOrNull { it is Pick.Fuse } ?: o[rng.nextInt(o.size)] }; run.deck.take(p); took(run, p); t += 2.5f }
        run.next()
    }
    return Played(cleared, throws.toDouble() / (cleared + 1), t.toDouble(), drops.average().takeIf { !it.isNaN() } ?: 0.0, run.bestDrop, run.count, run.score)
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double {
    goals.begin(); goals.top(Goal.FIND_6, save.found); goals.top(Goal.FIND_12, save.found); goals.top(Goal.FIND_18, save.found); var watch: Watch? = null
    fun of(r: Run) = watch ?: Watch(goals, r).also { watch = it }
    val p = play(bot, seed, 14, took = { r, c -> of(r).took(c) }) { r, e -> of(r).see(e); if (e is Event.Clear) { save.dig(save.next(r.seed, r.stage)); of(r).found(save.found) } }
    save.note(p.score, p.stages); return p.seconds + 12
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
    val far = args.getOrNull(1)?.toInt() ?: return; pace(far, 3, listOf(Bot.MASH to far, Bot.CASUAL to far, Bot.SKILLED to far / 4))
}
