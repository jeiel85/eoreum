package com.jeiel85.eoreum.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The field is so wide and high; time goes in ticks. */
const val WIDE = 100f
const val HIGH = 180f
const val TICKS = 120
/** The ice lies in so many columns and rows, each block so wide and high, from so far down; nothing goes higher than the ceiling. */
const val COLS = 8
const val ROWS = 7
const val BLOCK_W = WIDE / COLS
const val BLOCK_H = 6.5f
const val CEILING = 8f
const val ICE_TOP = 18f
/** The snowball's size; where the plank is, half its width and its thickness. */
const val BALL = 2.2f
const val PLANK_Y = 160f
const val PLANK = 12f
const val THICK = 2.4f
/** How fast the snowball goes at first, how much faster with every sheet of ice cleared, and its fastest. */
const val SPEED = 78f
const val FASTER = 5f
const val FASTEST = 108f
/** Of its speed, at least this part is always up or down: it never goes to and fro across for long. */
const val STEEP = .28f
const val BALLS = 3
/** How fast a fish falls, and how near the middle of the plank it must come down to be caught. */
const val FISH_FALL = 40f
const val FISH_REACH = PLANK + 2.5f

/** What a tick did. */
const val WALL = 1
const val PLANKED = 2
const val BROKE = 4
const val CRACKED = 8
const val FISH_OUT = 16
const val FISH_GOT = 32
const val FISH_LOST = 64
const val DROPPED = 128
const val CLEARED = 256
const val OVER = 512

/** The sheets of ice, one after another and then again from the first: `o` a block, `O` a thick one that takes two knocks, `f` one with a fish in it, `.` none. */
val SHEETS = listOf(
    listOf("........", "oooooooo", "oofoofoo", "oooooooo", "........", "........", "........"),
    listOf("o.oooo.o", "oOooooOo", "ofo..ofo", "oOooooOo", "o.oooo.o", "........", "........"),
    listOf("..oooo..", ".oOffOo.", "ooOooOoo", ".oOooOo.", "..oooo..", "...oo...", "........"),
    listOf("OoOoOoOo", "oOoOoOoO", "f......f", "OoOoOoOo", "oOoOoOoO", "........", "........"),
    listOf("oooooooo", "oOOOOOOo", "oOffffOo", "oOOOOOOo", "oooooooo", "........", "........"),
    listOf("O.O.O.O.", ".o.o.o.o", "OfO.OfO.", ".o.o.o.o", "O.O.O.O.", ".o.o.o.o", "........"),
)

class Fish(val x: Float, var y: Float)

/** A game: a snowball knocked up at the ice with a plank, sheet after sheet, until three snowballs are dropped. */
class Game(seed: Int) {
    private val rng = Random(seed)
    /** Ticks gone by, and at which of them a block was last knocked. */
    private var age = 0
    private var knocked = -99
    /** How many sheets are cleared, and for each place of the ice how many knocks it still takes (0: no ice) and whether a fish is in it. */
    var sheet = 0; private set
    val ice = IntArray(COLS * ROWS)
    val fishy = BooleanArray(COLS * ROWS)
    var x = WIDE / 2; private set
    var y = PLANK_Y - THICK / 2 - BALL; private set
    var vx = 0f; private set
    var vy = 0f; private set
    var plank = WIDE / 2; private set
    /** Whether the snowball lies on the plank, waiting to be sent off. */
    var resting = true; private set
    val fish = ArrayList<Fish>()
    var balls = BALLS; private set
    var score = 0; private set
    var caught = 0; private set
    var cleared = false; private set
    /** The block struck last (its place in `ice`), or -1. */
    var struck = -1; private set
    var over = false; private set
    val speed get() = min(FASTEST, SPEED + FASTER * sheet)
    val left get() = ice.count { it > 0 }

    init { lay() }

    private fun lay() {
        val rows = SHEETS[sheet % SHEETS.size]
        for (r in 0 until ROWS) for (c in 0 until COLS) { val ch = rows[r][c]; ice[r * COLS + c] = when (ch) { 'O' -> 2; 'o', 'f' -> 1; else -> 0 }; fishy[r * COLS + c] = ch == 'f' }
        fish.clear(); cleared = false; rest()
    }
    private fun rest() { resting = true; vx = 0f; vy = 0f; x = plank; y = PLANK_Y - THICK / 2 - BALL }

    /** Sends the resting snowball off, up and a little to one side. */
    fun send() { if (!resting || over || cleared) return; resting = false; val a = (if (rng.nextBoolean()) 1 else -1) * (.2f + rng.nextFloat() * .25f); vx = speed * sin(a); vy = -speed * cos(a) }
    /** After a sheet is cleared: the next one, a snowball given back if one was dropped. */
    fun next() { if (!cleared || over) return; sheet++; balls = min(BALLS, balls + 1); lay() }

    /** Keeps the speed what it should be, and steep enough. */
    private fun trim() {
        val s = speed; val least = s * STEEP
        if (abs(vy) < least) vy = if (vy < 0f) -least else least
        val across = sqrt(max(0f, s * s - vy * vy)); vx = if (vx < 0f) -across else across
        val now = sqrt(vx * vx + vy * vy); if (now > 0f) { vx *= s / now; vy *= s / now }
    }

    /** The plank put at a place across (NaN: left where it is), a resting snowball with it. No time goes by. */
    fun move(to: Float) { if (over) return; if (!to.isNaN()) plank = to.coerceIn(PLANK, WIDE - PLANK); if (resting) x = plank }

    /** A tick, the plank wanted at a place across (NaN: where it is). Says what happened, added up. */
    fun tick(to: Float): Int {
        if (over) return 0
        age++; move(to)
        var did = 0
        // Fish fall whether or not the snowball is on its way, and after the last block too.
        val each = fish.iterator()
        while (each.hasNext()) {
            val f = each.next(); f.y += FISH_FALL / TICKS
            if (f.y >= PLANK_Y - THICK && f.y <= PLANK_Y + THICK && abs(f.x - plank) <= FISH_REACH) { each.remove(); score += 50; caught++; did = did or FISH_GOT }
            else if (f.y > HIGH) { each.remove(); did = did or FISH_LOST }
        }
        if (cleared) return did
        if (resting) { x = plank; return did }
        val before = y
        x += vx / TICKS; y += vy / TICKS
        // The walls and the ceiling.
        if (x < BALL) { x = BALL; vx = abs(vx); did = did or WALL } else if (x > WIDE - BALL) { x = WIDE - BALL; vx = -abs(vx); did = did or WALL }
        if (y < CEILING + BALL) { y = CEILING + BALL; vy = abs(vy); did = did or WALL }
        // The plank: only from above, and where it strikes sends it more or less aside.
        val top = PLANK_Y - THICK / 2
        if (vy > 0f && before + BALL <= top + .01f && y + BALL >= top && abs(x - plank) <= PLANK + BALL * .8f) {
            val a = ((x - plank) / (PLANK + BALL)).coerceIn(-1f, 1f) * 1.05f
            y = top - BALL; vx = speed * sin(a); vy = -speed * cos(a); trim(); did = did or PLANKED
        }
        // The ice: the block it is deepest into.
        var hit = -1; var deep = 0f; var nx = 0f; var ny = 0f
        val c0 = ((x - BALL) / BLOCK_W).toInt().coerceIn(0, COLS - 1); val c1 = ((x + BALL) / BLOCK_W).toInt().coerceIn(0, COLS - 1)
        val r0 = ((y - BALL - ICE_TOP) / BLOCK_H).toInt(); val r1 = ((y + BALL - ICE_TOP) / BLOCK_H).toInt()
        for (r in max(0, r0)..min(ROWS - 1, r1)) for (c in c0..c1) {
            if (ice[r * COLS + c] == 0) continue
            val lx = c * BLOCK_W; val uy = ICE_TOP + r * BLOCK_H
            val px = x.coerceIn(lx, lx + BLOCK_W); val py = y.coerceIn(uy, uy + BLOCK_H); val dx = x - px; val dy = y - py; val far = sqrt(dx * dx + dy * dy)
            if (far >= BALL) continue
            val into = BALL - far
            if (into > deep) {
                deep = into; hit = r * COLS + c
                // (Its middle inside the block: out by the nearest side.)
                if (far < .0001f) { val l = x - lx; val rr = lx + BLOCK_W - x; val u = y - uy; val d = uy + BLOCK_H - y; val least = min(min(l, rr), min(u, d)); nx = if (least == l) -1f else if (least == rr) 1f else 0f; ny = if (nx != 0f) 0f else if (least == u) -1f else 1f }
                else { nx = dx / far; ny = dy / far }
            }
        }
        if (hit >= 0) {
            // Turned back from the side or the corner it struck, if it was going into it.
            val into = vx * nx + vy * ny
            x += nx * deep; y += ny * deep
            if (into < 0f) { vx -= 2 * into * nx; vy -= 2 * into * ny; trim() }
        }
        // (One strike is one knock: a block touched again straight after, as can happen at a corner, is not knocked twice.)
        if (hit >= 0 && (hit != struck || age - knocked > 6)) {
            struck = hit; knocked = age
            if (--ice[hit] == 0) {
                score += 10; did = did or BROKE
                if (fishy[hit]) { fishy[hit] = false; fish += Fish((hit % COLS + .5f) * BLOCK_W, ICE_TOP + (hit / COLS + .5f) * BLOCK_H); did = did or FISH_OUT }
                if (ice.all { it == 0 }) { cleared = true; score += 100; did = did or CLEARED }
            } else did = did or CRACKED
        }
        // Past the plank and off the field: a snowball dropped.
        if (y - BALL > HIGH) { balls--; did = did or DROPPED; if (balls == 0) { over = true; did = did or OVER } else rest() }
        return did
    }

    /** Puts the snowball somewhere going some way (for looking at one thing at a time). */
    fun set(x: Float, y: Float, vx: Float, vy: Float) { this.x = x; this.y = y; this.vx = vx; this.vy = vy; resting = false }
}

/** What is remembered between games: the best score, the most sheets cleared in a game, and games played to the end. */
class Best(saved: String = "") {
    var most = 0; private set
    var sheets = 0; private set
    var games = 0; private set

    init {
        val p = saved.split(";").map { it.toIntOrNull() }
        if (p.size == 4 && p[0] == 1 && p.all { it != null && it >= 0 } && p[1]!! <= 9_999_990 && p[1]!! % 10 == 0 && p[2]!! <= 9_999 && p[1]!! >= p[2]!! * 100 && (p[3]!! > 0 || (p[1] == 0 && p[2] == 0))) { most = p[1]!!; sheets = p[2]!!; games = p[3]!! }
    }

    /** Forgets everything. */
    fun wipe() { most = 0; sheets = 0; games = 0 }

    /** Writes a finished game down. Says whether it beat the best score that was there. */
    fun note(score: Int, cleared: Int): Boolean { val beat = games > 0 && score > most; games++; most = max(most, score); sheets = max(sheets, cleared); return beat }

    val log get() = "1;$most;$sheets;$games"
}
