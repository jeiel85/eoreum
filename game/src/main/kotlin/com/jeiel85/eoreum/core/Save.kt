package com.jeiel85.eoreum.core

/** What is made better at the camp with fish, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** More snowballs to begin with. */ POUCH(10, 30, 25),
    /** Every hit counts for more. */ MITTEN(10, 40, 35),
    /** The stomp is partly charged at the start of every stage. */ BOOTS(5, 60, 60),
    /** More fish for every one caught. */ NET(5, 80, 80),
    /** Cards come with higher levels more often. */ MAP(5, 100, 100);
    fun cost(level: Int) = price + dearer * level
}

/** How many different things can be found in the ice. */
const val FINDS = 18

/** What is kept between runs. It is written as one line: `2;best;stage;runs;fish;gear,…;finds,…`, where the last says how often each find was dug out. */
class Save(line: String = "") {
    var best = 0; private set
    /** The furthest glacier reached. */
    var stage = 0; private set
    var runs = 0; private set
    var fish = 0; private set
    val gear = IntArray(Gear.entries.size)
    val finds = IntArray(FINDS)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 7 && p[0] == "2") {
            val whole = p.subList(1, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val f = numbers(p[6], finds.size) { 1_000_000 }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && f != null) { best = whole[0]; stage = whole[1]; runs = whole[2]; fish = whole[3]; g.forEachIndexed { i, v -> gear[i] = v }; f.forEachIndexed { i, v -> finds[i] = v } }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    val line get() = "2;$best;$stage;$runs;$fish;${gear.joinToString(",")};${finds.joinToString(",")}"
    val found get() = finds.count { it > 0 }

    /** Buys the next level, if there is one and enough fish. */
    fun buy(g: Gear): Boolean {
        val l = this[g]; if (l >= g.most || fish < g.cost(l)) return false
        fish -= g.cost(l); gear[g.ordinal]++; return true
    }
    /** Something was dug out. Says whether it is the first of its kind. */
    fun dig(find: Int): Boolean { finds[find]++; return finds[find] == 1 }
    fun earn(fish: Int) { this.fish = (this.fish + fish).coerceAtMost(9_999_999) }
    /** A run is over. Says whether it beat the best score there was. */
    fun note(score: Int, stage: Int): Boolean { val beat = runs > 0 && score > best; runs++; best = maxOf(best, score); this.stage = maxOf(this.stage, stage); return beat }
    fun wipe() { best = 0; stage = 0; runs = 0; fish = 0; gear.fill(0); finds.fill(0) }

    /** The find of a stage: one not found yet while there are any, else any; the same for the same run and stage. */
    fun next(seed: Int, stage: Int): Int {
        val r = kotlin.random.Random(seed * 31 + stage); val left = finds.indices.filter { finds[it] == 0 }
        return if (left.isNotEmpty() && (stage <= 2 || r.nextInt(3) > 0)) left[if (stage <= 2) 0 else r.nextInt(left.size)] else r.nextInt(FINDS)
    }
}
