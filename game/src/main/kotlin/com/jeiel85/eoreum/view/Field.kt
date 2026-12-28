package com.jeiel85.eoreum.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.eoreum.core.Ball
import com.jeiel85.eoreum.core.Event
import com.jeiel85.eoreum.core.Item
import com.jeiel85.eoreum.core.Kind
import com.jeiel85.eoreum.core.Mood
import com.jeiel85.eoreum.core.Phase
import com.jeiel85.eoreum.core.Piece
import com.jeiel85.eoreum.core.Rules
import com.jeiel85.eoreum.core.Rules.COLS
import com.jeiel85.eoreum.core.Rules.FLOOR
import com.jeiel85.eoreum.core.Run
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val STEP = 1f / 120
/** The snow the camp stands on, this far below where snowballs land. */
private const val GROUND = -2.3f
private val WHOLE = COLS.toFloat()

/** The play field: shows a run, gives it time, and turns what happens in it into something to see, hear and feel. */
class Field(private val kit: Kit, private val painter: IcePainter, private val feel: Feel, val run: Run) : Disposable {
    val cam = OrthographicCamera()
    val bits = Bits(kit)
    /** Pixels in a cell, and the lower and upper edge of what is seen. */
    var px = 1f; private set
    var low = -5f; private set
    var high = 22f; private set
    private var glacier = Sheet(run.ice.rows, ABOVE)
    private var drawn = run.ice
    private var struck = FloatArray(run.ice.kind.size)
    private val falling = HashMap<Piece, Sheet>()
    private class Rolling(var x: Float, var y: Float, var v: Float)
    private val rolling = ArrayList<Rolling>()
    private class Zap(val x: Float, val y: Float, val tx: Float, val ty: Float, val seed: Int) { var age = 0f }
    private val zaps = ArrayList<Zap>()
    private class Ring(val x: Float, val y: Float, val r: Float, val color: Color, val life: Float) { var age = 0f }
    private val rings = ArrayList<Ring>()
    private val dice = Random(2)
    var time = 0f; private set
    private var owed = 0f
    /** Time stands still for so long, then goes slowly for so long. */
    private var stop = 0f
    private var slow = 0f
    private var shake = 0f
    private var punch = 0f
    private var flash = 0f
    private var camp = run.stand
    private var pose = 0
    private var posed = 0f
    private var jump = 0f
    private var shown = 0f
    private var tally = 0f
    /** Where the thumb aims, or NaN. */
    var aim = Float.NaN; private set
    private var way = FloatArray(0)
    /** The find of the stage once it is out of the ice: where it is, how it moves. */
    private var prize: FloatArray? = null
    /** Which picture is frozen into this glacier. */
    var find = "find0"
    var what = 0
    /** Whether the player has played before: then nothing is explained. */
    var taught = true
    private var topGap = 0f
    /** A new glacier, or the old one pushed back: what flew about is gone. */
    fun calm() { bits.clear(); zaps.clear(); rings.clear(); since = 0f; slow = 0f; stop = 0f }
    /** Says what kind of glacier has come, if it is not a plain one. */
    fun greet() { val m = run.mood; if (m != Mood.PLAIN) { bits.word(Words.name(m), WHOLE / 2, 5.6f, 1.25f, Ink.APRICOT, 2f); if (m.picks > 1) bits.word("카드 ${m.picks}장", WHOLE / 2, 4.3f, .7f, Ink.SNOW, 2f); feel.sound("ready", .7f) } }
    /** Seconds since the stage was won or lost; panels wait for it. */
    var since = 0f; private set

    /** `top` and `bottom` are what the phone keeps for itself, for a screen `of` wide. */
    fun resize(w: Int, h: Int, top: Float = 0f, bottom: Float = 0f, of: Float = 10f) {
        val tall = 25.6f; val wide = 11.9f; val k = h.toFloat() / w
        cam.viewportWidth = max(wide, tall / k); cam.viewportHeight = cam.viewportWidth * k
        px = w / cam.viewportWidth; topGap = top * cam.viewportWidth / of; lowGap = bottom * cam.viewportWidth / of; low = -(cam.viewportHeight - FLOOR) * .56f; high = low + cam.viewportHeight
    }

    // Touch: places are in cells, y up.
    /** The finger that is down points at something (and did not come down on the boots). */
    private var aiming = false
    fun touch(x: Float, y: Float): Boolean {
        aiming = false
        if (hypot(x - buttonX, y - buttonY) < 1.5f && (run.phase == Phase.AIM || run.phase == Phase.FLY)) { if (run.stomp()) { jump = 1f; feel.sound("stomp"); feel.knock(60, 1f) } else feel.sound("no", .5f); return true }
        aiming = true; drag(x, y); return true
    }
    fun drag(x: Float, y: Float) {
        if (!aiming || run.phase != Phase.AIM || run.top != run.goal) { aim = Float.NaN; return }
        val was = aim
        aim = if (y < -.6f) Float.NaN else MathUtils.atan2(x - run.stand, max(.3f, y))
        if (!aim.isNaN()) { way = run.trace(aim, 2.6f); if (was.isNaN() || abs(was - aim) > .035f) { feel.sound("aim", .12f, 1f + abs(aim) * .2f) } }
    }
    fun lift() { aiming = false; if (!aim.isNaN()) { if (run.fire(aim)) { pose = 2; posed = 0f }; aim = Float.NaN } }
    val buttonX get() = cam.viewportWidth / 2 + WHOLE / 2 - 1.75f
    private var lowGap = 0f
    val buttonY get() = low + 1.45f + lowGap * .6f

    fun step(dt: Float) {
        time += dt; posed += dt
        if (stop > 0f) stop -= dt else { val rate = if (slow > 0f) { slow -= dt; .28f } else 1f; owed = min(owed + dt * rate, .1f) }
        while (owed >= STEP) { owed -= STEP; run.step(STEP); hear() }
        bits.step(if (slow > 0f) dt * .45f else dt)
        shake = max(0f, shake - dt * (1.2f + shake * 3f)); punch = max(0f, punch - dt * 4f); flash = max(0f, flash - dt * 3.5f); jump = max(0f, jump - dt * 2.2f)
        for (i in struck.indices) if (struck[i] > 0f) struck[i] -= dt * 7f
        zaps.removeAll { it.age += dt; it.age > .22f }; rings.removeAll { it.age += dt; it.age > it.life }
        rolling.removeAll { b ->
            if (b.y > GROUND + .22f) { b.v -= 40f * dt; b.y = max(GROUND + .22f, b.y + b.v * dt); if (b.y == GROUND + .22f) bits.snow(b.x, GROUND + .1f, 2, 1.6f, .5f); false }
            else { val d = camp - b.x; b.x += d * min(1f, dt * 9f); abs(d) < .35f }
        }
        if (run.phase == Phase.AIM) camp += (run.stand - camp) * min(1f, dt * 10f)
        prize?.let { p -> p[3] -= 34f * dt; p[1] += p[3] * dt; p[2] += p[4] * dt; val rest = GROUND + 1.25f; if (p[1] < rest) { p[1] = rest; if (p[3] < -4f) { bits.snow(p[0], GROUND + .2f, 16, 6f, 1.3f); feel.sound("thud", .8f); shake = max(shake, .3f) }; p[3] *= -.32f; p[2] *= .3f; p[4] = 0f } }
        shown += (run.score - shown) * min(1f, dt * 9f); tally = max(0f, tally - dt * 3f)
        peck = max(0f, peck - dt)
        birds.removeAll { b -> b.age += dt; if (b.name.isNotEmpty()) b.vy -= 26f * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.age > 1.8f || b.y < GROUND + .3f }
        if (run.phase == Phase.CLEAR || run.phase == Phase.CRUSHED) since += dt else since = 0f
        pose = when {
            run.phase == Phase.FREED || run.phase == Phase.CLEAR -> 3
            run.phase == Phase.CRUSHED -> 4
            jump > 0f -> 5
            run.phase == Phase.FLY && pose == 2 && posed < .28f -> 2
            !aim.isNaN() -> 1
            run.phase == Phase.AIM && FLOOR - run.low < FLOOR - Rules.LINE + 2f -> 4
            else -> 0
        }
    }

    private fun up(y: Float) = FLOOR - y
    private fun note(n: Int): Float { val five = intArrayOf(0, 2, 4, 7, 9); val k = if (n <= 7) n else 5 + n % 3; return Math.pow(2.0, (five[k % 5] + 12 * (k / 5)) / 12.0).toFloat() * .75f }
    private fun jolt(by: Float) { shake = max(shake, by) }

    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun hear() {
        if (run.events.isEmpty()) return
        val all = run.events; run.events = ArrayList()
        for (e in all) { seen(e); when (e) {
            is Event.Throw -> { feel.sound("throw", .35f, .92f + dice.nextFloat() * .16f); if (e.left % 3 == 0) { pose = 2; posed = 0f } }
            is Event.Knock -> { if (e.cell < struck.size) struck[e.cell] = .8f; val hard = e.kind == Kind.ROCK || e.kind == Kind.FIND; bits.shards(e.x, up(e.y), if (hard) 1 else 2, 3.6f, if (hard) Ink.TEAL else Ink.PALE, .05f, .5f); feel.sound(if (hard) "clink" else "tap", .3f, .9f + dice.nextFloat() * .25f) }
            is Event.Break -> {
                bits.shards(e.x, up(e.y), 6, 6.5f, if (e.kind == Kind.DEEP) Ink.TEAL else Ink.SEA); bits.snow(e.x, up(e.y), 2, 2.4f, .9f)
                feel.sound("break", .5f, note(e.combo / 2)); jolt(.05f); tally = 1f; if (e.combo % 4 == 0) feel.knock(8, .3f)
            }
            is Event.Wall -> Unit
            is Event.Split -> { rings += Ring(e.x, up(e.y), 1.1f, Ink.SNOW, .25f); feel.sound("split", .6f) }
            is Event.Blast -> { rings += Ring(e.x, up(e.y), e.r * 1.25f, Ink.APRICOT, .3f); bits.shards(e.x, up(e.y), 14, 12f, Ink.ORANGE, .4f); bits.snow(e.x, up(e.y), 8, 7f, 1.6f, Ink.APRICOT); jolt(.32f); flash = max(flash, .25f); stop = max(stop, .035f); feel.sound("blast", .9f, .9f + dice.nextFloat() * .2f); feel.knock(30, .8f) }
            is Event.Bolt -> { zaps += Zap(e.x, up(e.y), e.tx, up(e.ty), dice.nextInt()); feel.sound("bolt", .5f, .9f + dice.nextFloat() * .3f) }
            is Event.Ray -> { zaps += Zap(0f, up(e.y), WHOLE, up(e.y), dice.nextInt()); zaps += Zap(e.x, 0f, e.x, FLOOR, dice.nextInt()); flash = max(flash, .3f); jolt(.25f); feel.sound("bolt", .9f, .7f) }
            is Event.Plus -> { bits.word("눈덩이 +1", e.x, up(e.y) + .4f, .62f, Ink.SNOW); feel.sound("plus", .8f) }
            is Event.Fish -> { bits.word("물고기 +${e.count}", e.x, up(e.y) + .4f, .58f, Ink.APRICOT); feel.sound("fish", .7f) }
            is Event.Loose -> {
                val n = e.piece.cells.size; falling[e.piece] = Sheet(run.ice.rows).also { it.of(e.piece) }
                for (i in e.piece.cells) if (i / COLS == e.piece.cells.minOf { it / COLS }) bits.snow(i % COLS + .5f, up(e.piece.top + i / COLS), 3, 3f, 1f)
                // The moment it gives way: the world holds its breath, longer for a bigger piece.
                if (n >= 5) { stop = max(stop, .05f + min(.09f, n * .003f)); slow = max(slow, min(.42f, n * .016f)); punch = min(1f, .3f + n * .02f); feel.sound("snap", min(1f, .5f + n * .02f), 1.15f - min(.45f, n * .01f)); feel.knock(18, .7f) }
            }
            is Event.Crash -> crash(e)
            is Event.Land -> { rolling += Rolling(e.x, .2f, -9f); if (e.first) feel.sound("land", .4f) }
            is Event.Stomp -> { bits.snow(camp, GROUND + .2f, 26, 9f, 1.6f, spread = 1.4f, up = 4f); jolt(.8f); stop = .06f }
            is Event.Ready -> { feel.sound("ready"); feel.knock(40, .5f); rings += Ring(buttonX, buttonY, 2.4f, Ink.ORANGE, .5f) }
            is Event.Down -> feel.sound("grind", .5f)
            is Event.Visit -> { feel.sound("gull"); bits.word("도둑갈매기!", WHOLE / 2, 7.4f, .95f, Ink.APRICOT, 1.8f); bits.word("한 번에 ${run.gull?.whole ?: 2}개 맞히면 짐을 떨어뜨려요", WHOLE / 2, 6.4f, .5f, Ink.SNOW, 1.8f) }
            is Event.Pecked -> { feel.sound("tap", .8f, .7f); peck = .16f; bits.shards(e.x, up(e.y), 2, 4f, Ink.DARK, .3f, .5f) }
            is Event.Away -> { feel.sound("gull", .5f, .85f); birds += Bird(e.x, up(e.y), e.way * 8f, 5f, "", 0f) }
            is Event.Caught -> { feel.sound("gull", 1f, 1.3f); feel.knock(60, .8f); jolt(.3f); stop = max(stop, .05f); bits.shards(e.x, up(e.y), 12, 7f, Ink.DARK, .5f, .8f); birds += Bird(e.x, up(e.y), -e.way * 3f, 7f, "gull3", e.way * 260f); birds += Bird(e.x, up(e.y) - 1f, 0f, 2f, "gull4", 40f); if (e.snow > 0) { bits.word("눈덩이 +${e.snow}", e.x, up(e.y) + .6f, .72f, Ink.SNOW); feel.sound("plus", .9f) } }
            is Event.Danger -> { feel.sound("alarm", .7f); feel.knock(70, .5f) }
            is Event.Crushed -> { jolt(1f); feel.sound("crush"); feel.knock(220, 1f); bits.snow(WHOLE / 2, 0f, 60, 12f, 2.4f, spread = 5f) }
            is Event.Freed -> { slow = .7f; punch = 1f; flash = .35f; feel.sound("freed"); feel.knock(60, .8f) }
            is Event.Finale -> { bits.shards(e.x, up(e.y), 3, 8f, Ink.SEA); feel.sound("break", .35f, note(run.combo / 2 % 25)); jolt(.12f) }
            is Event.Clear -> { feel.sound("clear"); if (e.bonus > 0) bits.word("${e.throws}번 만에 +${e.bonus}", WHOLE / 2, 9f, .9f, Ink.APRICOT, 1.8f) }
        } }
    }

    private fun crash(e: Event.Crash) {
        val p = e.piece; val n = e.cells; val y = up(e.y)
        falling.remove(p)?.dispose()
        if (p.find) { val at = p.cells.filterIndexed { k, _ -> p.kinds[k] == Kind.FIND }; prize = floatArrayOf(at.map { it % COLS + .5f }.average().toFloat(), up(p.top + at.map { it / COLS + .5f }.average().toFloat() + p.drop), 0f, 6f, 40f) }
        val each = if (n > 40) 2 else 3
        for ((k, i) in p.cells.withIndex()) if (p.kinds[k] != Kind.FIND) { val cy = up(p.top + i / COLS + .5f + p.drop); bits.shards(i % COLS + .5f, cy, each, 7f + min(7f, n * .12f), if (p.kinds[k] == Kind.DEEP) Ink.TEAL else Ink.SEA, .4f, 1.5f); if (k % 2 == 0) bits.snow(i % COLS + .5f, cy, 1, 5f, 1.7f) }
        if (e.ground) { bits.snow(e.x, GROUND + .3f, min(46, 8 + n), 6f + min(8f, n * .16f), 2f, spread = min(5f, 1f + n * .1f), up = 5f); rings += Ring(e.x, GROUND, 2f + min(6f, n * .14f), Ink.SNOW, .4f) }
        jolt(min(1f, .1f + n * .02f)); if (n >= 8) stop = max(stop, .05f); if (n >= 25) flash = max(flash, .3f)
        feel.sound(if (n >= 25) "crashbig" else if (n >= 8) "crash" else "crashsmall", min(1f, .5f + n * .02f), 1.05f - min(.25f, n * .004f)); feel.knock(min(160, 14 + n * 4), min(1f, .35f + n * .02f))
        val size = .7f + min(1.1f, n * .024f)
        bits.word("+${e.gain}", e.x, max(y, 1f) + 1.4f, size, if (n >= 25) Ink.APRICOT else Ink.SNOW, 1.2f)
        if (n >= 12) bits.word("${n}칸", e.x, max(y, 1f) + 1.4f + size, size * .72f, Ink.ORANGE, 1.2f)
    }

    private fun hypot(x: Float, y: Float) = kotlin.math.hypot(x, y)
    /** The glacier of the run changed for another: its sheet and marks are made anew. */
    private fun follow() { if (drawn !== run.ice) { glacier.dispose(); glacier = Sheet(run.ice.rows, ABOVE); struck = FloatArray(run.ice.kind.size); drawn = run.ice; prize = null; falling.values.forEach { it.dispose() }; falling.clear(); rolling.clear(); camp = run.stand } }

    fun draw() {
        follow()
        val b = kit.batch; val t = time * 38f; val s = shake * shake * .55f
        val zoom = 1f - punch * .035f; cam.zoom = zoom
        cam.position.set(WHOLE / 2 + sin(t * 1.1f) * s, (low + high) / 2 + sin(t * 1.7f + 1) * s, 0f); cam.update()
        Gdx.gl.glClearColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        val vw = cam.viewportWidth; val vh = high - low; val left = WHOLE / 2 - vw / 2; val unit = 1f / px
        b.projectionMatrix = cam.combined; b.begin()
        backdrop(left, vw, vh)
        b.end()
        // The ice, with what is frozen into it.
        glacier.of(run.ice, struck)
        val first = max(0f, floor(ABOVE - run.top - (high - FLOOR) - 1f))
        fun ice() = painter.draw(cam.combined, glacier, up(run.top) + ABOVE, first, glacier.rows.toFloat(), unit / kit.grain, time, .6f)
        if (kit.grain >= 1f) { ice(); b.begin() } else {
            val p = kit.aside(::ice); b.begin(); b.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA); b.setColor(Color.WHITE)
            b.draw(p, cam.position.x - vw * zoom / 2, cam.position.y - vh * zoom / 2, vw * zoom, vh * zoom, 0f, 0f, 1f, 1f); b.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        }
        for (i in run.ice.item.indices) if (run.ice.item[i] != Item.NONE) frozen(run.ice.item[i], i % COLS + .5f, up(run.top + i / COLS + .5f))
        if (run.ice.kind.any { it == Kind.FIND }) { val at = run.ice.kind.indices.filter { run.ice.kind[it] == Kind.FIND }; locked(at.map { it % COLS + .5f }.average().toFloat(), up(run.top + at.map { it / COLS + .5f }.average().toFloat()), 0f) }
        b.end()
        for ((p, sheet) in falling) {
            val x = p.cells.map { it % COLS + .5f }.average().toFloat(); val y0 = up(p.top + p.drop); val y = p.cells.map { it / COLS + .5f }.average().toFloat()
            val lean = (if (p.cells.size % 2 == 0) 1 else -1) * min(7f, p.drop * 1.1f) * min(1f, 14f / p.cells.size)
            painter.draw(cam.combined, sheet, y0, 0f, sheet.rows.toFloat(), unit, time, .6f, turn = lean, cx = x, cy = y0 - y)
            b.begin()
            fun at(i: Int, f: (Float, Float) -> Unit) { val dx = i % COLS + .5f - x; val dy = y - (i / COLS + .5f); val k = MathUtils.cosDeg(lean); val q = MathUtils.sinDeg(lean); f(x + dx * k - dy * q, y0 - y + dx * q + dy * k) }
            for ((k, i) in p.cells.withIndex()) if (p.items[k] != Item.NONE) at(i) { ix, iy -> frozen(p.items[k], ix, iy) }
            if (p.find) { val f = p.cells.filterIndexed { k, _ -> p.kinds[k] == Kind.FIND }; val fx = f.map { it % COLS + .5f }.average().toFloat(); val fy = f.map { it / COLS + .5f }.average().toFloat(); locked(fx, y0 - fy, lean) }
            b.end()
        }
        b.begin()
        danger(); aiming(unit); waves(); gulls(); balls(); ground(left, vw); bits.draw(); marks(unit); bits.words(px)
        if (flash > 0f) kit.box(left - 1, low - 1, vw + 2, vh + 2, Ink.SUN, flash * .5f)
        b.end()
        // What is written on the screen does not shake.
        cam.zoom = 1f; cam.position.set(WHOLE / 2, (low + high) / 2, 0f); cam.update(); b.projectionMatrix = cam.combined; b.begin(); hud(left, vw); b.end()
    }

    private fun backdrop(left: Float, vw: Float, vh: Float) {
        if (kit.ready("back")) { val p = kit.picture("back"); val k = max((vw + 1.4f) / p.regionWidth, (vh + 1.4f) / p.regionHeight); kit.draw(p, WHOLE / 2, (low + high) / 2, p.regionWidth * k, p.regionHeight * k) }
        else kit.box(left - 1, low - 1, vw + 2, vh + 2, Ink.DARK)
    }
    private fun frozen(item: Item, x: Float, y: Float) {
        val n = when (item) { Item.BOMB -> 0; Item.SPLIT -> 1; Item.PLUS -> 2; Item.FISH -> 3; Item.RAY -> 4; Item.NONE -> return }
        val s = 1f + .05f * sin(time * 3f + x * 2 + y)
        if (kit.ready("item$n")) kit.draw(kit.picture("item$n"), x, y, .92f * s, .92f * s) else { kit.draw(kit.disc, x, y, .6f, .6f, 0f, Ink.DARK); kit.draw(kit.disc, x, y, .5f, .5f, 0f, if (n == 0) Ink.ORANGE else Ink.SNOW) }
    }
    private val under = Color(.42f, .72f, .72f, 1f)
    private fun locked(x: Float, y: Float, turn: Float) = thing(x, y, turn, under, .8f)
    private fun thing(x: Float, y: Float, turn: Float, tint: Color, alpha: Float) {
        if (!kit.ready(find)) return
        val p: TextureRegion = kit.picture(find); val k = min(3.7f / p.regionWidth, 2.75f / p.regionHeight); kit.draw(p, x, y, p.regionWidth * k, p.regionHeight * k, turn, tint, alpha)
    }
    private fun danger() {
        val near = run.low + Rules.creep(run.stage) * 2 - Rules.LINE; if (near <= 0f || run.phase == Phase.FREED || run.phase == Phase.CLEAR) return
        val a = .45f + .35f * sin(time * 6f); val y = up(Rules.LINE); var x = .15f; while (x < WHOLE) { kit.plate(x, y - .05f, .5f, .1f, .05f, Ink.ORANGE, a); x += .77f }
    }
    private fun aiming(unit: Float) {
        if (aim.isNaN()) return
        val n = way.size / 2
        for (k in 1 until n) { val f = k.toFloat() / n; val r = MathUtils.lerp(.26f, .11f, f); val slide = (time * 5f) % 1f; val q = min(k + 1, n - 1); val x = MathUtils.lerp(way[k * 2], way[q * 2], slide); val y = up(MathUtils.lerp(way[k * 2 + 1], way[q * 2 + 1], slide)); kit.draw(kit.disc, x, y, r + unit * 4, r + unit * 4, 0f, Ink.NIGHT, .5f); kit.draw(kit.disc, x, y, r, r, 0f, Ink.SNOW, 1f - f * .45f) }
        if (n > 1) kit.draw(kit.rough, way[n * 2 - 2], up(way[n * 2 - 1]), .42f, .42f, time * 90f, Ink.ORANGE)
    }
    private fun waves() {
        if (run.wave < 0f) return
        val y = up(run.wave); for (k in 0..5) kit.draw(kit.rough, WHOLE / 2 + sin(k * 2.1f + time * 9) * .4f, y - k * .32f, WHOLE * 1.15f, .55f - k * .07f, 0f, if (k == 0) Ink.SNOW else Ink.APRICOT, .85f - k * .14f)
        if (dice.nextInt(2) == 0) bits.snow(dice.nextFloat() * WHOLE, y, 3, 4f, 1f)
    }
    private fun ball(x: Float, y: Float, r: Float, hot: Boolean) {
        kit.draw(kit.disc, x + r * .12f, y - r * .16f, r * 2.25f, r * 2.25f, 0f, Ink.NIGHT, .55f)
        kit.draw(kit.disc, x, y, r * 2, r * 2, 0f, if (hot) Ink.RUST else Ink.SEA); kit.draw(kit.rough, x - r * .16f, y + r * .18f, r * 1.7f, r * 1.7f, x * 60, if (hot) Ink.ORANGE else Ink.SNOW)
        if (hot) kit.draw(kit.disc, x - r * .25f, y + r * .3f, r * .8f, r * .8f, 0f, Ink.SUN)
    }
    /** The gull with its bag, and those that are on their way out of the picture. */
    private class Bird(var x: Float, var y: Float, val vx: Float, var vy: Float, val name: String, val spin: Float) { var age = 0f }
    private val birds = ArrayList<Bird>()
    /** It was hit just now. */
    private var peck = 0f
    private fun gull(name: String, x: Float, y: Float, way: Int, turn: Float = 0f) { if (!kit.ready(name)) return; val p = kit.picture(name); /* (The bag on its own is drawn as large as in the claws.) */ val s = GULL / 320f * if (name == "gull4") .52f else 1f; kit.draw(p, x, y, p.regionWidth * s * way, p.regionHeight * s, turn) }
    private fun gulls() {
        val flap = "gull${intArrayOf(0, 1, 2, 1)[(time * 9f).toInt() % 4]}"; run.gull?.let { val y = up(it.y) + sin(time * 5f) * .14f; gull(flap, it.x + sin(time * 60f) * peck * .6f, y, it.way); kit.write("${it.need}", it.x, y + 1.75f, .62f + peck, px, if (it.need < it.whole) Ink.APRICOT else Ink.SNOW, shade = Ink.NIGHT) }
        for (b in birds) gull(b.name.ifEmpty { flap }, b.x, b.y, if (b.vx < 0f == b.name.isEmpty()) -1 else 1, b.age * b.spin)
    }
    private fun balls() {
        for (o: Ball in run.balls) { val y = up(o.y); val long = 1.5f; kit.draw(kit.streak, o.x - o.vx / 25f * long / 2, y + o.vy / 25f * long / 2, long, o.r * 1.7f, MathUtils.atan2(-o.vy, o.vx) * MathUtils.radiansToDegrees, if (o.hot) Ink.ORANGE else Ink.SEA, .75f) }
        for (o in run.balls) ball(o.x, up(o.y), o.r, o.hot)
        for (l in run.lances) { val y = up(l.y); if (l.y < FLOOR) { kit.line(l.x, y - 1.3f, l.x, y, .3f, Ink.SEA); kit.line(l.x, y - 1f, l.x, y + .25f, .14f, Ink.SNOW) } }
    }
    private fun ground(left: Float, vw: Float) {
        if (kit.ready("ledge")) { val p = kit.picture("ledge"); val w = vw + 1.2f; val h = w * p.regionHeight / p.regionWidth; val snow = h * LEDGE_TOP; kit.draw(p, WHOLE / 2, GROUND + snow - h / 2, w, h); if (GROUND + snow - h > low - 1) kit.box(left - 1, low - 2, vw + 2, GROUND + snow - h + .1f - low + 2, Ink.DARK) }
        else kit.box(left - 1, low - 1, vw + 2, GROUND - low + 1, Ink.PALE)
        for (r in rolling) ball(r.x, r.y, .22f, false)
        prize?.let { p -> thing(p[0], p[1], p[2], Color.WHITE, 1f) }
        val hop = if (jump > 0f) sin((1 - jump) * MathUtils.PI) * 1.6f else if (pose == 3) abs(sin(time * 9f)) * .45f else 0f
        val flip = if (!aim.isNaN()) aim < 0f else false; val breath = 1f + .012f * sin(time * 2.6f); val pop = if (pose == 2) 1f + max(0f, .12f - posed) else 1f
        kit.draw(kit.disc, camp, GROUND + .02f, 2.2f - hop * .4f, .3f, 0f, Ink.DARK, .3f)
        if (kit.ready("pose$pose")) { val p = kit.picture("pose$pose"); val k = HERO / 512f; val w = p.regionWidth * k * (if (flip) -1 else 1); val h = p.regionHeight * k * breath * pop; kit.batch.setColor(Color.WHITE); kit.batch.draw(p, camp - w / 2, GROUND - .05f + hop, w, h) }
        else kit.draw(kit.disc, camp, GROUND + 1.2f + hop, 2f, 2.4f, 0f, Ink.ORANGE)
        if (run.phase == Phase.AIM) kit.write("×${run.count}", camp, GROUND + 3.05f, .62f, px, Ink.SNOW, shade = Ink.NIGHT)
    }
    private fun marks(unit: Float) {
        for (z in zaps) {
            val a = 1 - z.age / .22f; val r = Random(z.seed + (z.age * 40).toInt()); var x = z.x; var y = z.y; val n = max(3, (hypot(z.tx - z.x, z.ty - z.y) * 1.6f).toInt())
            for (k in 1..n) { val f = k.toFloat() / n; val nx = MathUtils.lerp(z.x, z.tx, f) + if (k == n) 0f else (r.nextFloat() - .5f) * .7f; val ny = MathUtils.lerp(z.y, z.ty, f) + if (k == n) 0f else (r.nextFloat() - .5f) * .7f; kit.line(x, y, nx, ny, .26f, Ink.APRICOT, a * .7f); kit.line(x, y, nx, ny, .1f, Ink.SNOW, a); x = nx; y = ny }
        }
        for (o in rings) { val f = o.age / o.life; val r = o.r * Interpolation.pow3Out.apply(f); val k = 26; val wide = max(unit, .32f * (1 - f)); for (i in 0 until k) { val a = i * 360f / k; val b = (i + 1) * 360f / k; kit.line(o.x + MathUtils.cosDeg(a) * r, o.y + MathUtils.sinDeg(a) * r, o.x + MathUtils.cosDeg(b) * r, o.y + MathUtils.sinDeg(b) * r, wide, o.color, 1 - f) } }
    }
    private fun hud(left: Float, vw: Float) {
        val top = high - topGap - .1f
        kit.batch.setColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, .92f); kit.batch.draw(kit.fade, left - 1, high - 4.2f, vw + 2, 4.2f)
        kit.write(commas((shown + .5f).toInt()), WHOLE / 2, top - .95f, 1.25f + tally * .06f, px, Ink.SNOW, shade = Ink.NIGHT)
        kit.write("빙하 ${run.stage}", max(left + .45f, .25f), top - .9f, .72f, px, Ink.APRICOT, Align.left, shade = Ink.NIGHT)
        if (run.mood != Mood.PLAIN) kit.write(Words.name(run.mood), max(left + .45f, .25f), top - 1.6f, .46f, px, Ink.SNOW, Align.left, big = false)
        if (!taught && run.stage == 1 && run.phase == Phase.AIM && run.throws < 2) {
            val a = .75f + .25f * sin(time * 4f); kit.plate(1.1f, 5.1f, WHOLE - 2.2f, 1.25f, .3f, Ink.NIGHT, .78f)
            kit.write(if (run.throws == 0) "끌어서 겨누고 놓으면 던져요" else "하얗게 금 간 목을 끊어 보세요", WHOLE / 2, 5.72f, .56f, px, Ink.SNOW, big = false, alpha = a, within = WHOLE - 2.8f)
        }
        if (run.ready && run.phase == Phase.FLY && !taught) kit.write("눌러요", buttonX, buttonY + 1.75f, .6f, px, Ink.SUN, shade = Ink.NIGHT)
        // The stomp: an orange dial that fills.
        val f = (run.gauge / run.need).coerceIn(0f, 1f); val x = buttonX; val y = buttonY; val beat = if (run.ready) 1f + .06f * sin(time * 9f) else 1f; val r = 1.16f * beat
        kit.draw(kit.disc, x + .05f, y - .1f, r * 2.2f, r * 2.2f, 0f, Ink.NIGHT, .8f); kit.draw(kit.disc, x, y, r * 2, r * 2, 0f, Ink.DARK)
        val n = 40; for (i in 0 until n) if (i < f * n) { val a = 90f - i * 360f / n; val b = 90f - (i + 1.15f) * 360f / n; val q = r * .86f; kit.line(x + MathUtils.cosDeg(a) * q, y + MathUtils.sinDeg(a) * q, x + MathUtils.cosDeg(b) * q, y + MathUtils.sinDeg(b) * q, .24f, if (run.ready) Ink.SUN else Ink.ORANGE) }
        kit.draw(kit.disc, x, y, r * 1.42f, r * 1.42f, 0f, if (run.ready) Ink.ORANGE else Ink.TEAL)
        if (kit.ready("card8")) kit.draw(kit.picture("card8"), x, y + .05f, r * 1.25f, r * 1.25f, 0f, Color.WHITE, if (run.ready) 1f else .55f)
    }
    override fun dispose() { glacier.dispose(); falling.values.forEach { it.dispose() } }
    private companion object { const val ABOVE = 14; /** How far down its picture the snow of the ledge begins. */ const val LEDGE_TOP = .317f; const val HERO = 3.3f; /** How wide the gull is, in cells. */ const val GULL = 3.1f }
}
