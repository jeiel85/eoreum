package com.jeiel85.eoreum

import com.jeiel85.eoreum.core.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class CoreTest {
    private fun Game.fast() = sqrt(vx * vx + vy * vy)
    /** Ticks until something of a kind happens (or so many ticks are over). Gives what that tick did. */
    private fun Game.until(what: Int, to: Float = Float.NaN, most: Int = 2000): Int { repeat(most) { val d = tick(to); if (d and what != 0) return d }; return 0 }
    private fun count(sheet: Int) = SHEETS[sheet].sumOf { it.count { c -> c != '.' } }

    @Test fun `every sheet of ice fills the field's columns, has fish in it, and leaves room under it`() {
        assertEquals(6, SHEETS.size)
        for ((n, s) in SHEETS.withIndex()) { assertEquals(ROWS, s.size); assertTrue(s.all { it.length == COLS && it.all { c -> c in "oOf." } }); assertTrue("sheet $n", count(n) >= 20); assertTrue(s.any { 'f' in it }); assertEquals("........", s.last()) }
        assertEquals(WIDE, COLS * BLOCK_W, 0f); assertTrue(ICE_TOP + ROWS * BLOCK_H < PLANK_Y - 40f); assertTrue(CEILING + 2 * BALL < ICE_TOP); assertTrue(PLANK_Y + THICK < HIGH)
        val g = Game(1); assertEquals(count(0), g.left); assertEquals(2, g.fishy.count { it }); assertEquals(1, g.ice[1 * COLS + 2]); assertTrue(g.fishy[2 * COLS + 2]); assertEquals(0, g.ice[0])
    }

    @Test fun `the snowball rests on the plank and goes with it until it is sent off, up and a little aside`() {
        val g = Game(1); assertTrue(g.resting); assertEquals(BALLS, g.balls)
        repeat(50) { assertEquals(0, g.tick(20f)) }; assertEquals(20f, g.plank, 0f); assertEquals(20f, g.x, 0f); assertEquals(PLANK_Y - THICK / 2 - BALL, g.y, 0f)
        // The plank stays in the field; wanted nowhere, it stays where it is.
        g.tick(-50f); assertEquals(PLANK, g.plank, 0f); g.tick(500f); assertEquals(WIDE - PLANK, g.plank, 0f); g.tick(Float.NaN); assertEquals(WIDE - PLANK, g.plank, 0f)
        // Moved without a tick: the plank and the resting snowball go, and no time goes by (a fish in the air stays where it is).
        g.fish += Fish(50f, 90f); g.move(40f); assertEquals(40f, g.plank, 0f); assertEquals(40f, g.x, 0f); assertEquals(90f, g.fish[0].y, 0f); g.move(Float.NaN); assertEquals(40f, g.plank, 0f); g.fish.clear()
        for (seed in 1..20) { val s = Game(seed); s.send(); assertFalse(s.resting); assertEquals(SPEED, s.fast(), .01f); assertTrue(s.vy < -SPEED * .85f); assertTrue(abs(s.vx) > SPEED * .15f) }
        assertEquals("to either side", 2, (1..20).map { Game(it).also { s -> s.send() }.vx > 0 }.toSet().size)
    }

    @Test fun `it comes back off the walls and the ceiling as fast as it went`() {
        val g = Game(1); g.set(10f, 100f, -70f, -34.4f); val fast = g.fast()
        assertEquals(WALL, g.until(WALL)); assertTrue(g.vx > 0f && g.vy < 0f); assertEquals(BALL, g.x, .01f); assertEquals(fast, g.fast(), .01f)
        g.set(90f, 100f, 70f, -34.4f); assertEquals(WALL, g.until(WALL)); assertTrue(g.vx < 0f); assertEquals(WIDE - BALL, g.x, .01f)
        // From over the ice (the first sheet's top row is empty) up to the ceiling.
        g.set(50f, 14f, 10f, -77f); assertEquals(WALL, g.until(WALL)); assertTrue(g.vy > 0f); assertEquals(CEILING + BALL, g.y, .01f)
    }

    @Test fun `the plank sends it up, more aside the nearer its end it strikes, and a snowball that passes it is dropped`() {
        fun struck(off: Float): Game { val g = Game(1); g.tick(50f); g.set(50f + off, PLANK_Y - 10f, 0f, SPEED); assertEquals(PLANKED, g.until(PLANKED, 50f)); return g }
        val mid = struck(0f); assertEquals(0f, mid.vx, .01f); assertEquals(-SPEED, mid.vy, .01f); assertEquals(PLANK_Y - THICK / 2 - BALL, mid.y, .01f)
        val right = struck(6f); val far = struck(11f); val left = struck(-6f)
        assertTrue(right.vx > 5f && far.vx > right.vx && left.vx < -5f); assertEquals(-right.vx, left.vx, .01f); for (g in listOf(right, far, left)) { assertTrue(g.vy < 0f); assertEquals(SPEED, g.fast(), .01f) }
        // Its very end still catches it; a little beyond does not.
        struck(PLANK + 1f)
        val g = Game(1); g.tick(50f); g.set(50f + PLANK + BALL + .5f, PLANK_Y - 10f, 0f, SPEED); val did = g.until(DROPPED or PLANKED, 50f); assertEquals(DROPPED, did); assertEquals(BALLS - 1, g.balls); assertTrue(g.resting); assertEquals(g.plank, g.x, 0f)
        // Coming up from under it, it is not struck.
        val under = Game(1); under.tick(50f); under.set(50f, PLANK_Y + 10f, 0f, -SPEED); assertEquals(0, under.until(PLANKED, 50f, 60)); assertTrue(under.y < PLANK_Y - 10f)
        // The third one dropped ends the game, and then nothing happens.
        g.set(5f, PLANK_Y + 10f, 0f, SPEED); assertEquals(DROPPED, g.until(DROPPED, 50f)); assertEquals(1, g.balls); assertFalse(g.over)
        g.set(5f, PLANK_Y + 10f, 0f, SPEED); assertEquals(DROPPED or OVER, g.until(DROPPED, 50f)); assertTrue(g.over); assertEquals(0, g.balls); assertEquals(0, g.tick(50f)); g.send(); assertEquals(0, g.tick(50f))
    }

    @Test fun `a block struck from below breaks and sends it down, a thick one takes two knocks, and one struck from the side sends it back across`() {
        // The first sheet: row 3 is full; under its middle, straight up.
        val g = Game(1); val at = 3 * COLS + 4; g.set(4.5f * BLOCK_W, 60f, 0f, -SPEED)
        assertEquals(-1, g.struck); assertEquals(BROKE, g.until(BROKE or CRACKED)); assertEquals(at, g.struck); assertEquals(0, g.ice[at]); assertTrue(g.vy > 0f); assertEquals(10, g.score); assertEquals(23, g.left); assertEquals(SPEED, g.fast(), .01f)
        // A thick block alone but for one far away: down on it from above, twice.
        val t = Game(1); for (i in t.ice.indices) t.ice[i] = 0; t.ice[1 * COLS + 1] = 2; t.ice[5 * COLS + 7] = 1
        t.set(1.5f * BLOCK_W, 12f, 0f, SPEED); assertEquals(CRACKED, t.until(BROKE or CRACKED)); assertEquals(1, t.ice[1 * COLS + 1]); assertTrue(t.vy < 0f); assertEquals(0, t.score)
        t.set(1.5f * BLOCK_W, 12f, 0f, SPEED); assertEquals(BROKE, t.until(BROKE or CRACKED)); assertEquals(0, t.ice[1 * COLS + 1]); assertEquals(10, t.score)
        // From the left, level with its side: sent back to the left, still going down.
        val s = Game(1); for (i in s.ice.indices) s.ice[i] = 0; s.ice[2 * COLS + 4] = 1; s.ice[0] = 1
        s.set(3.2f * BLOCK_W, ICE_TOP + 2.2f * BLOCK_H, 70f, 34.4f); assertEquals(BROKE, s.until(BROKE)); assertTrue(s.vx < 0f && s.vy > 0f); assertTrue(s.x < 4 * BLOCK_W)
        // A corner struck is one knock, not two: a thick block alone but for one far away, its lower right corner met going up and to the left (as steeply aside as the plank's end sends it).
        val k = Game(1); for (i in k.ice.indices) k.ice[i] = 0; k.ice[1 * COLS + 1] = 2; k.ice[5 * COLS + 7] = 1
        k.set(29.7f, 34.38f, -67.5f, -39f); var knocks = 0; repeat(20) { if (k.tick(Float.NaN) and (CRACKED or BROKE) != 0) knocks++ }
        assertEquals(1, knocks); assertEquals(1, k.ice[1 * COLS + 1]); assertEquals(1 * COLS + 1, k.struck); assertEquals(SPEED, k.fast(), .01f)
        assertTrue("it goes away from the corner", (k.x - 2 * BLOCK_W) * k.vx + (k.y - (ICE_TOP + 2 * BLOCK_H)) * k.vy > 0f)
    }

    @Test fun `a fish falls out of its ice, and is caught on the plank or lost`() {
        for (catch in listOf(true, false)) {
            val g = Game(1); val at = 2 * COLS + 2; assertTrue(g.fishy[at]); val fx = 2.5f * BLOCK_W
            // The block under it is taken away, and the fish's own block struck from below.
            g.ice[3 * COLS + 2] = 0; g.set(fx, 60f, 0f, -SPEED); assertEquals(BROKE or FISH_OUT, g.until(BROKE)); assertEquals(1, g.fish.size); assertEquals(fx, g.fish[0].x, 0f); assertFalse(g.fishy[at])
            // The snowball is sent elsewhere; the plank is held under the fish, or away from it.
            g.set(80f, 100f, 0f, -SPEED); val did = g.until(FISH_GOT or FISH_LOST, if (catch) fx else 80f, 4000)
            if (catch) { assertTrue(did and FISH_GOT != 0); assertEquals(1, g.caught); assertTrue(g.score >= 60) } else { assertTrue(did and FISH_LOST != 0); assertEquals(0, g.caught) }
            assertTrue(g.fish.isEmpty())
        }
    }

    @Test fun `the last block cleared ends the sheet, and the next one is faster and gives a dropped snowball back`() {
        val g = Game(1); for (i in g.ice.indices) g.ice[i] = 0; g.ice[3 * COLS + 4] = 1
        g.set(5f, PLANK_Y + 10f, 0f, SPEED); g.until(DROPPED, 50f); assertEquals(BALLS - 1, g.balls)
        g.set(4.5f * BLOCK_W, 60f, 0f, -SPEED); assertEquals(BROKE or CLEARED, g.until(BROKE)); assertTrue(g.cleared); assertEquals(110, g.score); assertEquals(0, g.left)
        // Cleared, the snowball stays where it is until the next sheet is asked for.
        val y = g.y; assertEquals(0, g.tick(50f)); assertEquals(y, g.y, 0f); g.send(); assertEquals(0, g.tick(50f))
        g.next(); assertEquals(1, g.sheet); assertFalse(g.cleared); assertTrue(g.resting); assertEquals(BALLS, g.balls); assertEquals(count(1), g.left); assertEquals(SPEED + FASTER, g.speed, 0f)
        assertEquals(2, g.ice[1 * COLS + 1]); g.send(); assertEquals(SPEED + FASTER, g.fast(), .01f)
        // The sheets come round again, and the speed has an end.
        val far = Game(1); repeat(40) { for (i in far.ice.indices) far.ice[i] = 0; far.ice[3 * COLS + 4] = 1; far.set(4.5f * BLOCK_W, 60f, 0f, -far.speed); far.until(BROKE); far.next() }
        assertEquals(40, far.sheet); assertEquals(FASTEST, far.speed, 0f); assertEquals(count(40 % 6), far.left)
    }

    @Test fun `a plank kept under the snowball clears every sheet, and the snowball is always as fast as it should be and never level`() {
        // The plank is kept under the snowball, each time a little to another side as chance has it. (A player who strikes it the same way every time,
        // or to and fro in a steady beat, can send it round one path for ever that meets no ice: the first draft of this test did, with a sine of the time.)
        val g = Game(7); var n = 0; val took = ArrayList<Int>(); var since = 0; val chance = Random(5); var off = 0f
        while (g.sheet < SHEETS.size && n < TICKS * 60 * 30) {
            if (g.resting) g.send()
            val did = g.tick(g.x + off); n++; since++; if (did and PLANKED != 0) off = chance.nextFloat() * 16f - 8f
            assertEquals(0, did and DROPPED)
            if (!g.resting && !g.cleared) { assertEquals(g.speed, g.fast(), .05f); assertTrue(abs(g.vy) >= g.speed * STEEP - .05f); assertTrue(g.x in BALL - .01f..WIDE - BALL + .01f && g.y >= CEILING + BALL - .01f) }
            if (g.cleared) { took += since; since = 0; g.next() }
        }
        println("took $took")
        assertEquals("sheets cleared, in ticks: $took", SHEETS.size, g.sheet); assertTrue("$took", took.all { it < TICKS * 60 * 4 }); assertEquals(BALLS, g.balls)
        // Ten for every block and a hundred for every sheet, and fifty for each fish that was caught.
        assertEquals(SHEETS.indices.sumOf { count(it) } * 10 + SHEETS.size * 100 + g.caught * 50, g.score)
    }

    @Test fun `a plank left standing drops three snowballs and the game is over`() {
        val g = Game(3); var n = 0
        while (!g.over && n < TICKS * 1200) { if (g.resting) g.send(); g.tick(Float.NaN); if (g.cleared) g.next(); n++ }
        assertTrue("over after $n ticks", g.over); assertEquals(0, g.balls)
    }

    @Test fun `the best score and the most sheets cleared are kept, and a wrong save is not read`() {
        val best = Best(); assertEquals("1;0;0;0", best.log)
        assertFalse("a first game beats nothing", best.note(340, 1)); assertEquals("1;340;1;1", best.log)
        assertFalse(best.note(200, 0)); assertFalse("as much is not more", best.note(340, 2)); assertTrue(best.note(350, 1)); assertEquals("1;350;2;4", best.log)
        assertEquals(best.log, Best(best.log).log); assertEquals("1;0;0;3", Best("1;0;0;3").log)
        for (wrong in listOf("", "2;350;2;4", "1;350;2", "1;350;2;4;1", "1;x;2;4", "1;-10;2;4", "1;355;2;4", "1;150;2;4", "1;350;2;0")) assertEquals(wrong, "1;0;0;0", Best(wrong).log)
    }

    @Test fun `a full-screen ad comes only after two games, and not again for a while`() {
        val b = Breaks(first = 2, apart = 150)
        assertFalse("not when the game is opened", b.due(0)); b.finished(); assertFalse("not after the first game", b.due(60))
        b.finished(); assertTrue("after the second", b.due(120)); assertTrue("asking does not use it up", b.due(121))
        b.shown(121); assertFalse(b.due(122)); b.finished(); assertFalse("not sooner than two and a half minutes after the last", b.due(270)); assertTrue(b.due(271))
        b.shown(271); assertFalse(b.due(300)); assertTrue(b.due(500))
        assertTrue("games count, not asking", Breaks(1, 0).also { it.finished() }.due(0)); assertFalse(Breaks(1, 0).due(999))
    }

    @Test fun `the best can be wiped`() {
        val b = Best("1;1240;2;3"); assertEquals(1240, b.most); b.wipe(); assertEquals("1;0;0;0", b.log); assertFalse("a first game after it beats nothing", b.note(50, 0)); assertEquals("1;50;0;1", b.log)
    }
}
