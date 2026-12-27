package com.jeiel85.eoreum

import com.jeiel85.eoreum.core.Breaks
import com.jeiel85.eoreum.core.Card
import com.jeiel85.eoreum.core.FINDS
import com.jeiel85.eoreum.core.Fusion
import com.jeiel85.eoreum.core.Gear
import com.jeiel85.eoreum.core.Run
import com.jeiel85.eoreum.core.Save
import com.jeiel85.eoreum.view.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read back`() {
        val s = Save(); s.earn(500); assertTrue(s.buy(Gear.POUCH)); assertTrue(s.dig(3)); assertFalse(s.dig(3)); assertFalse("the first run beats nothing", s.note(1200, 4)); assertTrue(s.note(1500, 3))
        val again = Save(s.line)
        assertEquals(s.line, again.line); assertEquals(1500, again.best); assertEquals(4, again.stage); assertEquals(2, again.finds[3]); assertEquals(1, again[Gear.POUCH]); assertEquals(500 - Gear.POUCH.cost(0), again.fish)
    }
    @Test fun `a line that makes no sense starts anew`() {
        val none = Save().line; val good = Save().also { it.earn(9) }.line
        for (bad in listOf("", "hello", "1;50;2;3", good.replace(";9;", ";-9;"), good.dropLast(2), "$good;1", good.replace("2;0", "3;0"), good.replaceFirst("0,0,0,0,0;", "0,0,99,0,0;"))) assertEquals("read: $bad", none, Save(bad).line)
    }
    @Test fun `nothing is bought without enough fish or past the last level`() {
        val s = Save(); assertFalse(s.buy(Gear.MAP)); s.earn(9_999_999)
        for (g in Gear.entries) { repeat(g.most) { assertTrue(s.buy(g)) }; val left = s.fish; assertFalse(s.buy(g)); assertEquals(left, s.fish) }
    }
    @Test fun `the first glaciers hold things not found yet, and every find can come up`() {
        val s = Save(); assertEquals(0, s.next(5, 1)); s.dig(0); assertEquals(1, s.next(5, 1))
        val seen = (1..400).map { s.next(it, 7) }.toSet(); assertEquals((0 until FINDS).toSet(), seen)
    }
    @Test fun `gear makes a run stronger`() {
        val plain = Run(4); val geared = Run(4, gear = intArrayOf(5, 5, 2, 0, 0))
        assertEquals(plain.count + 5, geared.count); assertTrue(geared.power > plain.power); assertTrue(geared.gauge > plain.gauge)
    }
    @Test fun `a better net brings more fish`() {
        fun caught(net: Int): Int { var n = 0; for (seed in 1..6) { val r = Run(seed, gear = intArrayOf(20, 20, 0, net, 0)); repeat(6) { k -> while (r.top != r.goal) r.step(1f / 120); if (r.fire(-.9f + k * .35f)) { var t = 0f; while ((r.phase == com.jeiel85.eoreum.core.Phase.FLY || r.phase == com.jeiel85.eoreum.core.Phase.FREED) && t < 20f) { r.step(1f / 120); t += 1f / 120; r.events.clear() } } }; n += r.fish }; return n }
        val none = caught(0); assertTrue("$none", none > 0); assertTrue(caught(4) > none * 3 / 2)
    }
    @Test fun `everything has words`() {
        assertEquals(FINDS, Words.finds.toSet().size)
        for (c in Card.entries) for (l in 1..minOf(6, c.most)) { assertTrue(Words.name(c).isNotEmpty()); assertFalse("$c $l: ${Words.effect(c, l)}", Words.effect(c, l).contains("-")) }
        for (f in Fusion.entries) assertTrue(Words.effect(f).isNotEmpty()); for (g in Gear.entries) assertTrue(Words.effect(g, 1).isNotEmpty())
    }
    @Test fun `no ad before the second run is over, nor soon after another`() {
        val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180))
    }
}
