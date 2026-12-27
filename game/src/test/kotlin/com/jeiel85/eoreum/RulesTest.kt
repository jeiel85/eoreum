package com.jeiel85.eoreum

import com.jeiel85.eoreum.core.Bot
import com.jeiel85.eoreum.core.Card
import com.jeiel85.eoreum.core.Deck
import com.jeiel85.eoreum.core.Event
import com.jeiel85.eoreum.core.Fusion
import com.jeiel85.eoreum.core.FUSE_AT
import com.jeiel85.eoreum.core.Glacier
import com.jeiel85.eoreum.core.Kind
import com.jeiel85.eoreum.core.Mood
import com.jeiel85.eoreum.core.Phase
import com.jeiel85.eoreum.core.Pick
import com.jeiel85.eoreum.core.Rules
import com.jeiel85.eoreum.core.Run
import com.jeiel85.eoreum.core.carve
import com.jeiel85.eoreum.core.play
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val dt = 1f / 120
    private fun Run.volley(angle: Float): List<Event> {
        while (top != goal) step(dt)
        val all = ArrayList<Event>(); assertTrue(fire(angle)); var t = 0f
        while (phase == Phase.FLY || phase == Phase.FREED) { step(dt); t += dt; all += events; events.clear(); assertTrue("a volley must end", t < 20f) }
        return all
    }

    @Test fun `every glacier hangs together and holds a find`() {
        for (stage in 1..60) repeat(6) { n ->
            val g = carve(stage, Random(stage * 100 + n), Mood.entries[n % Mood.entries.size])
            assertTrue("stage $stage: something hangs on nothing", g.loose().isEmpty())
            assertEquals("stage $stage", 12, g.kind.count { it == Kind.FIND })
            assertTrue(g.rows >= Rules.SHOWN)
        }
    }

    @Test fun `cutting the neck brings down all that hangs on it`() {
        val g = Glacier(8)
        for (c in 0 until Rules.COLS) g.put(c, 0, Kind.DEEP, 1)
        g.put(5, 1, Kind.SNOW, 1); g.put(5, 2, Kind.SNOW, 1)
        for (r in 3..6) for (c in 2..8) g.put(c, r, Kind.ICE, 1)
        assertTrue(g.loose().isEmpty())
        g.clear(g.at(5, 2))
        assertEquals(listOf(28), g.loose().map { it.size })
    }

    @Test fun `every volley ends and the camp moves to where the first snowball came down`() {
        for (seed in 1..12) {
            val run = Run(seed); val rng = Random(seed)
            while (run.stage < 25 && run.phase != Phase.CRUSHED) {
                val all = run.volley(rng.nextFloat() * 2.8f - 1.4f)
                all.filterIsInstance<Event.Land>().firstOrNull { it.first }?.let { if (run.phase == Phase.AIM) assertEquals(it.x.coerceIn(.6f, Rules.COLS - .6f), run.stand, .01f) }
                if (run.phase == Phase.CLEAR) { run.deck.take(run.offer().first()); run.next() }
            }
        }
    }

    @Test fun `aiming gets further than throwing anywhere`() {
        fun median(bot: Bot) = (1..12).toList().parallelStream().map { play(bot, it * 31, 30).stages }.toList().sorted()[6]
        val mash = median(Bot.MASH); val casual = median(Bot.CASUAL); val skilled = median(Bot.SKILLED)
        assertTrue("mash $mash, casual $casual, skilled $skilled", mash < casual && casual < skilled)
        assertTrue("a first game must not be over at once: casual $casual", casual >= 4)
        assertTrue("throwing anywhere must not carry far: mash $mash", mash <= 6)
    }

    @Test fun `a crushed run can go on, with room and a full stomp`() {
        val run = Run(3); var n = 0
        while (run.phase != Phase.CRUSHED) { assertTrue("never crushed", n++ < 400); run.volley(if (n % 2 == 0) 1.42f else -1.42f); if (run.phase == Phase.CLEAR) run.next() }
        while (run.top != run.goal) run.step(dt) // the glacier first comes all the way down on the camp
        val low = run.low; assertTrue(low > Rules.LINE)
        run.revive()
        assertEquals(Phase.AIM, run.phase); assertTrue(run.ready); assertTrue(run.low <= low - 5f + .01f); assertTrue(run.low <= Rules.LINE)
        run.volley(0f)
    }

    @Test fun `two cards at level three offer what they make together, once`() {
        val deck = Deck().also { it.level[Card.BOLT.ordinal] = FUSE_AT; it.level[Card.BLAST.ordinal] = FUSE_AT }
        val run = Run(1, deck)
        assertEquals(Pick.Fuse(Fusion.THUNDER), run.offer().first())
        deck.take(Pick.Fuse(Fusion.THUNDER))
        assertFalse(run.offer().any { it is Pick.Fuse })
        repeat(50) { assertEquals(Rules.CARDS, run.offer().size) }
    }

    @Test fun `no card goes past its most`() {
        val run = Run(5)
        repeat(300) { run.deck.take(run.offer().random(Random(it))) }
        for (c in Card.entries) assertTrue("$c", run.deck[c] <= c.most)
    }

    @Test fun `a stomp cuts necks and leaves the lumps`() {
        for (stage in 1..40) { val by = Rules.STOMP * Rules.hp(stage, Kind.ICE); assertTrue(by >= Rules.hp(stage, Kind.SNOW)); assertTrue(by < Rules.hp(stage, Kind.ICE)) }
    }
    @Test fun `once the find is out the glacier is soon over`() {
        val rng = Random(8); var freed = 0; var longest = 0f
        for (seed in 1..160) {
            val run = Run(seed); var throws = 0
            while (run.phase != Phase.CRUSHED && run.phase != Phase.CLEAR && throws++ < 60) {
                while (run.top != run.goal) run.step(1f / 120); run.fire(rng.nextFloat() * 2.4f - 1.2f); var t = 0f; var out = 0f
                while (run.phase == Phase.FLY || run.phase == Phase.FREED) { run.step(1f / 120); run.events.clear(); t += 1f / 120; if (run.phase == Phase.FREED) out += 1f / 120; assertTrue("seed $seed: a volley without end (${run.phase}, $t s)", t < 60f) }
                if (out > 0f) { freed++; longest = maxOf(longest, out) }
            }
        }
        assertTrue("$freed finds, the longest took $longest s", freed > 40 && longest < 12f)
    }
}
