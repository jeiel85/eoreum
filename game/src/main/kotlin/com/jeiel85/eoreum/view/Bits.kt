package com.jeiel85.eoreum.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import kotlin.math.max
import kotlin.random.Random

/** Splinters of ice, puffs of snow, streaks: what flies about and is gone. Places are in cells, y up, 0 at the camp's floor. */
class Bits(private val kit: Kit) {
    private class Bit(
        val p: TextureRegion, var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float, val life: Float, val color: Color, var turn: Float, val spin: Float,
        val pull: Float, val drag: Float, val grow: Float, val edge: Boolean, val floor: Float,
    ) { var age = 0f }
    private class Word(val s: String, val x: Float, var y: Float, val high: Float, val color: Color, val life: Float) { var age = 0f }
    private val bits = ArrayList<Bit>()
    private val words = ArrayList<Word>()
    private val r = Random(1)
    private fun way(from: Float, to: Float) = from + r.nextFloat() * (to - from)
    private fun put(b: Bit) { if (bits.size < 900) bits += b }

    fun shards(x: Float, y: Float, count: Int, force: Float, color: Color, spread: Float = .35f, size: Float = 1f, floor: Float = -2.3f) = repeat(count) {
        val a = way(0f, 360f); val v = force * way(.3f, 1f)
        put(Bit(kit.shard[r.nextInt(5)], x + way(-spread, spread), y + way(-spread, spread), MathUtils.cosDeg(a) * v, MathUtils.sinDeg(a) * v + force * .35f, size * way(.12f, .42f), way(.5f, 1.15f), color.cpy().lerp(if (r.nextBoolean()) Ink.SNOW else Ink.TEAL, way(0f, .5f)), way(0f, 360f), way(-420f, 420f), -26f, .4f, 0f, true, floor))
    }
    fun snow(x: Float, y: Float, count: Int, force: Float, size: Float = 1f, color: Color = Ink.SNOW, spread: Float = .2f, up: Float = 0f) = repeat(count) {
        val a = way(0f, 360f); val v = force * way(.2f, 1f)
        put(Bit(kit.puff[r.nextInt(4)], x + way(-spread, spread), y + way(-spread * .5f, spread * .5f), MathUtils.cosDeg(a) * v, MathUtils.sinDeg(a) * v * .6f + up * way(.4f, 1f), size * way(.4f, 1f), way(.35f, .8f), color, way(0f, 360f), way(-60f, 60f), -2f, 3.2f, .9f, false, -99f))
    }
    /** (A word never lands on another: it goes above.) */
    fun word(s: String, x: Float, y: Float, high: Float, color: Color, life: Float = 1.1f) {
        val at = x.coerceIn(2f, 9f); var up = y
        repeat(6) { val o = words.firstOrNull { kotlin.math.abs(it.x - at) < 3.5f && kotlin.math.abs(it.y - up) < (it.high + high) * .55f } ?: return@repeat; up = o.y + (o.high + high) * .56f }
        words += Word(s, at, up, high, color, life)
    }
    fun clear() { bits.clear(); words.clear() }

    fun step(dt: Float) {
        bits.removeAll { b ->
            b.age += dt; val k = max(0f, 1 - b.drag * dt); b.vx *= k; b.vy = b.vy * k + b.pull * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.turn += b.spin * dt
            if (b.y < b.floor && b.vy < 0) { b.y = b.floor; b.vy *= -.3f; b.vx *= .6f }
            b.age >= b.life
        }
        words.removeAll { it.age += dt; it.y += dt * 1.6f * (1 - it.age / it.life); it.age >= it.life }
    }
    fun draw() {
        for (b in bits) {
            val t = b.age / b.life; val s = b.size * (1 + b.grow * t) * (if (b.edge) 1 - t * t * .7f else 1f); val a = if (b.edge) 1f else ((1 - t) * 2.2f).coerceAtMost(1f)
            if (b.edge) kit.draw(b.p, b.x + s * .06f, b.y - s * .1f, s * 1.12f, s * 1.12f, b.turn, Ink.DARK, a * .8f)
            else { kit.draw(b.p, b.x + s * .05f, b.y - s * .07f, s, s, b.turn, Ink.SEA, a) }
            kit.draw(b.p, b.x, b.y, if (b.edge) s else s * .93f, if (b.edge) s else s * .93f, b.turn, b.color, a)
        }
    }
    fun words(px: Float) {
        for (w in words) {
            val t = w.age / w.life; val pop = if (t < .12f) .5f + t / .12f * .75f else if (t < .22f) 1.25f - (t - .12f) * 2.5f else 1f
            kit.write(w.s, w.x, w.y, w.high * pop, px, w.color, alpha = (1 - t).coerceAtMost(.3f) / .3f, shade = Ink.NIGHT)
        }
    }
}
