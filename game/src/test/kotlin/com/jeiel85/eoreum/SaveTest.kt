package com.jeiel85.eoreum

import com.jeiel85.eoreum.core.*
import com.jeiel85.eoreum.view.Words
import org.junit.Assert.*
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

    /** Throws this way and that until the volley is over. */
    private fun volley(r: Run, dice: kotlin.random.Random) { var t = 0f; while (r.top != r.goal && t < 9f) { r.step(1 / 60f); t += 1 / 60f }; r.fire(dice.nextFloat() * 2f - 1f); while ((r.phase == Phase.FLY || r.phase == Phase.FREED) && t < 90f) { r.step(1 / 60f); t += 1 / 60f }; r.events.clear() }

    @Test fun `a run goes on from where its glacier began or ended`() {
        var freed = 0; var crushed = 0
        for (seed in 1..10) {
            val r = Run(seed, Deck(), IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }); val dice = kotlin.random.Random(seed); var seen = ""; var n = 0
            fun same() { val q = Run.read(r.mark)!!; assertEquals(r.mark, q.mark); assertEquals(r.phase, q.phase); assertEquals(r.stage, q.stage); assertEquals(r.mood, q.mood); assertEquals(r.score, q.score); assertEquals(r.haul, q.haul); assertEquals(r.gained, q.gained); assertEquals(r.gauge, q.gauge, .01f); assertEquals(r.stand, q.stand, .01f); assertEquals(r.power, q.power, 0f); assertEquals(r.deck.fused, q.deck.fused); assertEquals(q.offer(), Run.read(r.mark)!!.offer())
                if (r.phase == Phase.AIM) { assertEquals(r.count, q.count); assertEquals(r.top, q.top, 0f); assertArrayEquals("the same glacier", r.ice.kind, q.ice.kind); assertArrayEquals(r.ice.item, q.ice.item); assertArrayEquals(r.ice.hp, q.ice.hp, 0f) } }
            while (r.stage < 6 && r.phase != Phase.CRUSHED && n++ < 120) { if (r.mark != seen) { seen = r.mark; same() }; volley(r, dice); if (r.phase == Phase.CLEAR) { freed++; same(); r.deck.take(r.offer().first()); r.next() } }
            if (r.phase == Phase.CRUSHED) { crushed++; same(); val q = Run.read(r.mark)!!; assertTrue(q.low > Rules.LINE); q.revive(); assertEquals(Phase.AIM, q.phase); assertTrue("room to play in: ${q.low}", q.low <= Rules.LINE - 3f); assertTrue(q.ready); volley(q, dice); assertNotEquals(Phase.CRUSHED, q.phase) }
        }
        assertTrue("freed $freed", freed > 5); assertTrue("crushed $crushed", crushed > 0)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).mark; assertNotNull(Run.read(good)); val p = good.split(";")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(1, "-4"), with(2, "0"), with(2, "x"), with(3, "3"), with(4, "-1"), with(6, "5"), with(8, "5"), with(15, "0,0"), with(15, p[15].replaceFirst("0", "99")), with(16, p[16] + ",0"), with(17, p[17].replaceFirst("0", "2")))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }

    @Test fun `a gull comes by, lets go for who aims at it, seldom for who does not, and changes nothing about the ice`() {
        var came = 0; var fish = 0; var snow = 0
        /** Three throws on the second glacier of many runs: at the gull, or anywhere. Says for how many of a hundred throws, while there was one, it let go. */
        fun hunt(aimed: Boolean): Int {
            var tries = 0; var hit = 0
            for (seed in 1..150) { val r = Run(seed); r.next(); assertEquals(2, r.stage); assertNull(r.gull); val dice = kotlin.random.Random(seed)
                for (n in 1..5) { if (r.phase != Phase.AIM) break
                    var w = 0f; while (r.top != r.goal || r.gull != null && w < 1.2f) { r.step(1f / 120); w += 1f / 120 }; r.events.clear()
                    val q = r.gull; if (q != null) tries++; r.fire(if (aimed && q != null) kotlin.math.atan2(q.x + q.way * Rules.GULL * .45f - r.stand, Rules.FLOOR - q.y) else (dice.nextFloat() * 2 - 1) * 1.1f); if (q != null) assertEquals(q.whole, q.need); var t = 0f
                    while (r.phase == Phase.FLY || r.phase == Phase.FREED) { r.step(1f / 120); t += 1f / 120; assertTrue(t < 40f); val all = r.events.toList(); r.events.clear(); for (e in all) when (e) { is Event.Visit -> { came++; assertNotNull(r.gull) }; is Event.Caught -> { hit++; if (e.snow > 0) snow++ else fish++; assertNull(r.gull) }; else -> Unit } } } }
            return hit * 100 / tries
        }
        val aimed = hunt(true); val blind = hunt(false); assertTrue("of a hundred: $aimed aimed at, $blind not; came $came, fish $fish, snow $snow", came > 60 && aimed >= 60 && blind <= 35 && fish > 0 && snow > 0)
    }
}
