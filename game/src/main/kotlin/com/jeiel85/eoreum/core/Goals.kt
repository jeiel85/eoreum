package com.jeiel85.eoreum.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Ice broken or brought down. */ BREAK_100(Sort.ALL, 100, 20), /** Cells that came down at once. */ FALL_12(Sort.ONCE, 12, 20), /** Glaciers got through. */ STAGE_1(Sort.RUN, 1, 20),
    FISH_10(Sort.ALL, 10, 25), /** Stomps. */ STOMP_2(Sort.ALL, 2, 25), STAGE_2(Sort.RUN, 2, 25),
    /** Snowballs found. */ PLUS_3(Sort.ALL, 3, 30), /** The thieving gull. */ GULL_1(Sort.ALL, 1, 30), FALL_25(Sort.ONCE, 25, 30),
    /** Glaciers got through in a few throws. */ QUICK_1(Sort.ALL, 1, 35), STAGE_4(Sort.RUN, 4, 35), /** Dynamite. */ BOMB_5(Sort.ALL, 5, 35),
    /** Finds of different kinds. */ FIND_6(Sort.ONCE, 6, 40), /** Broken in one throw. */ COMBO_80(Sort.ONCE, 80, 40), SCORE_20(Sort.RUN, 20_000, 40),
    STAGE_6(Sort.RUN, 6, 50), FISH_80(Sort.ALL, 80, 50), /** Two cards made into one. */ FUSE_1(Sort.ALL, 1, 50),
    GULL_5(Sort.ALL, 5, 60), QUICK_3(Sort.RUN, 3, 60), FALL_40(Sort.ONCE, 40, 60), STAGE_8(Sort.RUN, 8, 70),
    /** Levels of one card. */ CARD_6(Sort.ONCE, 6, 70), FIND_12(Sort.ONCE, 12, 80), COMBO_200(Sort.ONCE, 200, 80), STAGE_10(Sort.RUN, 10, 90),
    SCORE_100(Sort.RUN, 100_000, 100), FUSE_2(Sort.RUN, 2, 100), STAGE_13(Sort.RUN, 13, 130), /** All there are. */ FIND_18(Sort.ONCE, FINDS, 150)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. */
class Watch(private val goals: Goals, private val run: Run) {
    fun see(e: Event) {
        when (e) {
            is Event.Break -> { broke(1); goals.top(Goal.COMBO_80, e.combo); goals.top(Goal.COMBO_200, e.combo); if (e.item == Item.BOMB) goals.add(Goal.BOMB_5) }
            is Event.Crash -> { broke(e.cells); for (g in listOf(Goal.FALL_12, Goal.FALL_25, Goal.FALL_40)) goals.top(g, e.cells); goals.top(Goal.COMBO_80, run.combo); goals.top(Goal.COMBO_200, run.combo) }
            is Event.Fish -> { goals.add(Goal.FISH_10, e.count); goals.add(Goal.FISH_80, e.count) }
            is Event.Plus -> goals.add(Goal.PLUS_3)
            is Event.Stomp -> goals.add(Goal.STOMP_2)
            is Event.Caught -> { goals.add(Goal.GULL_1); goals.add(Goal.GULL_5); if (e.snow > 0) goals.add(Goal.PLUS_3, e.snow) }
            is Event.Clear -> { for (g in listOf(Goal.STAGE_1, Goal.STAGE_2, Goal.STAGE_4, Goal.STAGE_6, Goal.STAGE_8, Goal.STAGE_10, Goal.STAGE_13)) goals.top(g, e.stage); if (e.throws <= FEW) { goals.add(Goal.QUICK_1); goals.add(Goal.QUICK_3) }; scored() }
            is Event.Down -> scored()
            else -> Unit
        }
    }
    private fun broke(n: Int) = goals.add(Goal.BREAK_100, n)
    private fun scored() { goals.top(Goal.SCORE_20, run.score); goals.top(Goal.SCORE_100, run.score) }
    /** A card was taken. */
    fun took(p: Pick) { if (p is Pick.Fuse) { goals.add(Goal.FUSE_1); goals.add(Goal.FUSE_2) }; goals.top(Goal.CARD_6, Card.entries.filter { it != Card.MORE }.maxOf { run.deck[it] }) }
    fun found(kinds: Int) { for (g in listOf(Goal.FIND_6, Goal.FIND_12, Goal.FIND_18)) goals.top(g, kinds) }
    companion object { /** So many throws are few for a glacier. */ const val FEW = 5 }
}
