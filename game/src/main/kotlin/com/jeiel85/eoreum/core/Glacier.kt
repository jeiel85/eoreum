package com.jeiel85.eoreum.core

import com.jeiel85.eoreum.core.Rules.COLS
import kotlin.random.Random

/** A glacier: rows of cells hanging from row 0, which is part of the mountain. */
class Glacier(val rows: Int) {
    val kind = Array(rows * COLS) { Kind.NONE }
    val hp = FloatArray(rows * COLS)
    val full = FloatArray(rows * COLS)
    val item = Array(rows * COLS) { Item.NONE }

    fun at(c: Int, r: Int) = r * COLS + c
    fun solid(c: Int, r: Int) = c in 0 until COLS && r in 0 until rows && kind[at(c, r)] != Kind.NONE
    fun put(c: Int, r: Int, k: Kind, stage: Int) { val i = at(c, r); kind[i] = k; hp[i] = Rules.hp(stage, k); full[i] = hp[i] }
    fun clear(i: Int) { kind[i] = Kind.NONE; item[i] = Item.NONE; hp[i] = 0f; full[i] = 0f }

    fun copy() = Glacier(rows).also { kind.copyInto(it.kind); hp.copyInto(it.hp); full.copyInto(it.full); item.copyInto(it.item) }

    /** The cells that hang on nothing any more, piece by piece. */
    fun loose(): List<IntArray> {
        val seen = BooleanArray(kind.size)
        val queue = IntArray(kind.size)
        fun flood(from: Int, start: Int): Int {
            var head = start; var tail = start
            queue[tail++] = from; seen[from] = true
            while (head < tail) {
                val i = queue[head++]; val c = i % COLS; val r = i / COLS
                if (c > 0 && !seen[i - 1] && kind[i - 1] != Kind.NONE) { seen[i - 1] = true; queue[tail++] = i - 1 }
                if (c < COLS - 1 && !seen[i + 1] && kind[i + 1] != Kind.NONE) { seen[i + 1] = true; queue[tail++] = i + 1 }
                if (r > 0 && !seen[i - COLS] && kind[i - COLS] != Kind.NONE) { seen[i - COLS] = true; queue[tail++] = i - COLS }
                if (r < rows - 1 && !seen[i + COLS] && kind[i + COLS] != Kind.NONE) { seen[i + COLS] = true; queue[tail++] = i + COLS }
            }
            return tail
        }
        for (c in 0 until COLS) if (kind[c] != Kind.NONE && !seen[c]) flood(c, 0)
        val pieces = ArrayList<IntArray>()
        for (i in kind.indices) if (kind[i] != Kind.NONE && !seen[i]) { val end = flood(i, 0); pieces += queue.copyOf(end) }
        return pieces
    }
}

/** What kind of glacier it is. `picks` is how many cards it is worth. */
enum class Mood(val picks: Int) {
    PLAIN(1), /** Full of dynamite. */ BOMBS(1), /** Full of fish. */ FISH(1), /** Hard old ice, worth two cards. */ OLD(2), /** Five lumps one under another, worth two cards: every fifth glacier. */ LONG(2);
    companion object { fun of(stage: Int, rng: Random) = if (stage % 5 == 0) LONG else if (stage < 3 || rng.nextInt(5) > 1) PLAIN else listOf(BOMBS, FISH, OLD)[rng.nextInt(3)] }
}

/**
 * Carves the glacier of a stage: lumps hung one under another on narrow necks. A lump leaves room at one side at least,
 * so that a banked throw can get behind it and at the neck. The find of the stage is frozen into the lump at the top.
 */
fun carve(stage: Int, rng: Random, mood: Mood = Mood.PLAIN): Glacier {
    val lumps = if (stage == 1) 2 else if (mood == Mood.LONG) 5 else 3
    class Lump(val left: Int, val right: Int, val high: Int, val neck: Int, val neckWide: Int, val neckHigh: Int, val shape: Int)
    val list = ArrayList<Lump>()
    var side = rng.nextInt(2)
    for (n in 0 until lumps) {
        val last = n == 0
        val high = if (last) 5 else 4 + rng.nextInt(2)
        val gap = 1 + rng.nextInt(2)
        val other = if (rng.nextInt(3) == 0) 1 else 0
        val left = if (side == 0) gap else other
        val right = COLS - 1 - if (side == 0) other else gap
        val wide = if (stage < 4) 2 else 2 + rng.nextInt(2)
        // The neck sits away from the open side as often as not: near is easy, far wants two banks.
        val neck = left + rng.nextInt((right - left - wide + 2).coerceAtLeast(1))
        list += Lump(left, right, high, neck, wide, 2, rng.nextInt(4))
        side = 1 - side
    }
    val rows = 2 + list.sumOf { it.high + it.neckHigh }
    val g = Glacier(rows)
    val hard = if (mood == Mood.OLD) .7f else (.1f + stage * .02f).coerceAtMost(.4f)
    for (r in 0..1) for (c in 0 until COLS) if (r == 0 || rng.nextInt(4) > 0) g.put(c, r, Kind.DEEP, stage)
    var r = 2
    for ((n, l) in list.withIndex()) {
        for (k in 0 until l.neckHigh) for (c in l.neck until l.neck + l.neckWide) g.put(c, r + k, Kind.SNOW, stage)
        if (!g.solid(l.neck, r - 1)) g.put(l.neck, r - 1, Kind.ICE, stage)
        r += l.neckHigh
        val from = r
        for (k in 0 until l.high) for (c in l.left..l.right) {
            val x = (c - l.left).toFloat() / (l.right - l.left).coerceAtLeast(1); val y = k.toFloat() / (l.high - 1)
            val inside = when (l.shape) {
                0 -> true
                1 -> kotlin.math.abs(x - .5f) < .5f - .28f * (1 - y)            // wider below
                2 -> kotlin.math.abs(x - .5f) < .5f - .3f * y                   // a wedge
                else -> !(y > .55f && kotlin.math.abs(x - .5f) < .2f)            // two legs
            }
            val underNeck = k == 0 && c in l.neck until l.neck + l.neckWide
            if (!inside && !underNeck && n != 0) continue
            val edge = k == l.high - 1 || k == 0
            val roll = rng.nextFloat()
            val kind = when { roll < hard && !edge -> Kind.DEEP; stage > 3 && roll > .95f -> Kind.ROCK; else -> Kind.ICE }
            g.put(c, r + k, kind, stage)
        }
        // Worn by wind and sun: corners gone, the lower edge ragged, here and there a longer icicle.
        if (n != 0) {
            fun bite(c: Int, k: Int) { if (g.solid(c, r + k) && !(k == 0 && c in l.neck until l.neck + l.neckWide)) g.clear(g.at(c, r + k)) }
            if (rng.nextInt(3) > 0) bite(l.left, 0); if (rng.nextInt(3) > 0) bite(l.right, 0)
            if (rng.nextInt(3) > 0) { bite(l.left, l.high - 1); if (rng.nextBoolean()) bite(l.left, l.high - 2) }
            if (rng.nextInt(3) > 0) { bite(l.right, l.high - 1); if (rng.nextBoolean()) bite(l.right, l.high - 2) }
            for (c in l.left..l.right) if (rng.nextInt(4) == 0) bite(c, l.high - 1)
        }
        r += l.high
        if (n == 0) {
            val w = 4; val h = 3; val x0 = (l.left + l.right - w + 1) / 2
            for (a in 0 until h) for (b in 0 until w) g.put(x0 + b, from + 1 + a, Kind.FIND, stage)
        }
        fun drop(item: Item, times: Int) {
            repeat(times) {
                for (tries in 0 until 20) {
                    val i = g.at(l.left + rng.nextInt(l.right - l.left + 1), from + rng.nextInt(l.high))
                    if (g.kind[i].breaks && g.item[i] == Item.NONE) { g.item[i] = item; if (item != Item.FISH) { g.kind[i] = Kind.ICE; g.hp[i] = Rules.hp(stage, Kind.ICE); g.full[i] = g.hp[i] }; break }
                }
            }
        }
        drop(Item.BOMB, if (stage == 1) 0 else 1 + rng.nextInt(2) + if (mood == Mood.BOMBS) 4 else 0)
        drop(Item.SPLIT, 1 + rng.nextInt(2))
        if (n == lumps / 2) drop(Item.PLUS, 1)
        drop(Item.FISH, 2 + rng.nextInt(3) + if (mood == Mood.FISH) 6 else 0)
        if (stage >= 3) drop(Item.RAY, rng.nextInt(2))
    }
    // Whatever the carving left hanging in the air is not part of the glacier.
    for (piece in g.loose()) for (i in piece) if (g.kind[i] != Kind.FIND) g.clear(i)
    return g
}
