package com.jeiel85.eoreum.core

import com.jeiel85.eoreum.core.Rules.BALL_R
import com.jeiel85.eoreum.core.Rules.COLS
import com.jeiel85.eoreum.core.Rules.FLOOR
import com.jeiel85.eoreum.core.Rules.SPEED
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class Ball(var x: Float, var y: Float, var vx: Float, var vy: Float, var r: Float, val hot: Boolean, val born: Int) {
    var lives = 0
    /** Came out of another that split: it does not split again of itself. */
    var child = false
    /** It has hit the gull already: each counts once. */
    var pecked = false
    var age = 0f
    var melted = 0
    /** The cell it struck last, and how long ago: one strike is one knock. */
    var struck = -1
    var since = 1f
}

/** An icicle: straight up, through everything breakable. */
class Lance(val x: Float, var y: Float) { val done = HashSet<Int>() }

/** A piece of the glacier on its way down. `cells` are places in the glacier it came from; it has moved `drop` since. */
class Piece(val cells: IntArray, val kinds: Array<Kind>, val items: Array<Item>, val top: Float) {
    var drop = 0f
    var speed = 0f
    val find = kinds.any { it == Kind.FIND }
}

/** A thieving gull that flies to and fro under the ice with a bag. `way`: 1 to the right, -1 to the left; `snow`: there are snowballs in the bag, not fish; `left`: for so many throws it stays; `whole`: so many snowballs of one throw make it let go, `need`: so many are missing. */
class Gull(var x: Float, var y: Float, var way: Int, val snow: Boolean, val whole: Int) { var left = Rules.STAYS; var need = whole }

/** What happened, for the eyes, ears and hands. Places are on the field. */
sealed interface Event {
    data class Throw(val left: Int) : Event
    data class Knock(val x: Float, val y: Float, val nx: Float, val ny: Float, val cell: Int, val kind: Kind, val combo: Int) : Event
    data class Break(val x: Float, val y: Float, val kind: Kind, val item: Item, val combo: Int, val gain: Int) : Event
    data class Wall(val x: Float, val y: Float) : Event
    data class Split(val x: Float, val y: Float) : Event
    data class Blast(val x: Float, val y: Float, val r: Float) : Event
    data class Bolt(val x: Float, val y: Float, val tx: Float, val ty: Float) : Event
    data class Ray(val x: Float, val y: Float) : Event
    data class Plus(val x: Float, val y: Float) : Event
    data class Fish(val x: Float, val y: Float, val count: Int) : Event
    data class Loose(val piece: Piece) : Event
    data class Crash(val piece: Piece, val x: Float, val y: Float, val cells: Int, val gain: Int, val ground: Boolean) : Event
    data class Land(val x: Float, val first: Boolean) : Event
    data class Stomp(val x: Float) : Event
    data object Ready : Event
    data object Visit : Event
    /** A snowball hit the gull, and so many are missing. */
    data class Pecked(val x: Float, val y: Float, val need: Int) : Event
    /** The gull has had enough. */
    data class Away(val x: Float, val y: Float, val way: Int) : Event
    /** The gull was hit and let its bag go. (Fish are told on their own.) */
    data class Caught(val x: Float, val y: Float, val way: Int, val snow: Int) : Event
    data class Down(val rows: Int) : Event
    data object Danger : Event
    data object Crushed : Event
    data object Freed : Event
    data class Finale(val cell: Int, val x: Float, val y: Float) : Event
    data class Clear(val stage: Int, val throws: Int, val bonus: Int) : Event
}

enum class Phase { AIM, FLY, FREED, CLEAR, CRUSHED }

/** One run: stage after stage, cards in between, until the glacier reaches the camp. */
class Run(val seed: Int, val deck: Deck = Deck(), private val gear: IntArray = IntArray(Gear.entries.size)) {
    private fun has(g: Gear) = gear[g.ordinal]
    private val extra get() = has(Gear.POUCH)
    private var rng = Random(seed)
    var events = ArrayList<Event>()
    var phase = Phase.AIM; private set
    var stage = 0; private set
    lateinit var ice: Glacier; private set
    var mood = Mood.PLAIN; private set
    /** Where row 0 of the glacier is, and where it is on its way to. */
    var top = 0f; private set
    var goal = 0f; private set
    val balls = ArrayList<Ball>()
    val lances = ArrayList<Lance>()
    val pieces = ArrayList<Piece>()
    var gull: Gull? = null; private set
    private var waiting = 0
    private var angle = 0f
    private var gap = 0f
    private var flown = 0f
    /** When in the volley ice was last met. */
    private var met = 0f
    var stand = COLS / 2f; private set
    private var landing = Float.NaN
    var count = 0; private set
    var gauge = 0f; private set
    /** The front of a stomp, going up; negative while there is none. */
    var wave = -1f; private set
    private var waveRow = -1
    var combo = 0; private set
    var throws = 0; private set
    var score = 0; private set
    var fish = 0; private set
    var bestDrop = 0; private set
    var broken = 0; private set
    private var hits = 0
    private var dirty = false
    private var finale = 0f
    private var rest = 0f
    private var plus = 0
    private var plusThen = 0
    private var fishThen = 0

    val power get() = Rules.DAMAGE * (1f + .35f * deck[Card.POWER]) * (1f + .06f * has(Gear.MITTEN))
    val need get() = Rules.GAUGE + Rules.GAUGE_STAGE * stage
    val ready get() = gauge >= need
    val low: Float get() { for (r in ice.rows - 1 downTo 0) for (c in 0 until COLS) if (ice.solid(c, r)) return top + r + 1; return top }

    /** The run as one line, written where a glacier begins and where it ends. It is what is left of it when the system closes the game: `1;seed;glacier;0 begun, 1 freed, 2 crushed;score;fish;of them from here;snowballs found;of them here;gauge and place of the camp in thousandths;throws;largest fall;broken;hits;gear,…;cards,…;fusions (0 or 1),…`. */
    var mark = ""; private set
    private fun note() { mark = listOf(1, seed, stage, if (phase == Phase.CLEAR) 1 else if (phase == Phase.CRUSHED) 2 else 0, score, fish, haul, plus, gained, (gauge * 1000).toInt(), (stand * 1000).toInt(), throws, bestDrop, broken, hits, gear.joinToString(","), deck.level.joinToString(","), Fusion.entries.joinToString(",") { if (deck.has(it)) "1" else "0" }).joinToString(";") }
    /** Whether the glacier that crushed the camp is a whole one again (read from a line): then it goes back to where it began, not a few rows. */
    private var whole = false

    init { count = Rules.BALLS + extra; next() }

    fun next() {
        stage++
        // (Each glacier but the first has dice of its own, so that a run that is gone on with later finds the very same one.)
        if (stage > 1) rng = Random(seed * 31 + stage)
        mood = Mood.of(stage, rng); ice = carve(stage, rng, mood)
        top = -(ice.rows - Rules.SHOWN).toFloat(); goal = top
        balls.clear(); lances.clear(); pieces.clear(); gull = null
        throws = 0; combo = 0; wave = -1f; phase = Phase.AIM; waiting = 0; plusThen = plus; fishThen = fish
        gauge = max(gauge, need * .12f * has(Gear.BOOTS))
        count = Rules.BALLS + extra + deck[Card.MORE] * Rules.MORE + plus; note()
    }
    /** Fish of this stage alone. */
    val haul get() = fish - fishThen
    val gained get() = plus - plusThen

    fun offer(): List<Pick> {
        val out = ArrayList<Pick>()
        Fusion.entries.filter { !deck.has(it) && deck[it.a] >= FUSE_AT && deck[it.b] >= FUSE_AT }.randomOrNull(rng)?.let { out += Pick.Fuse(it) }
        val pool = Card.entries.filter { deck[it] < it.most }.toMutableList()
        while (out.size < Rules.CARDS && pool.isNotEmpty()) {
            val c = pool.removeAt(rng.nextInt(pool.size)); val roll = rng.nextFloat()
            out += Pick.Up(c, min(c.most - deck[c], if (roll < .07f + .025f * has(Gear.MAP)) 3 else if (roll < .3f + .06f * has(Gear.MAP)) 2 else 1))
        }
        return out
    }

    /** Throws the volley. `to` is the way of the throw: 0 straight up, to the right positive. */
    fun fire(to: Float): Boolean {
        if (phase != Phase.AIM || top != goal) return false
        val most = PI.toFloat() / 2 - Rules.FLATTEST
        angle = to.coerceIn(-most, most)
        waiting = count; gap = 0f; flown = 0f; met = 0f; combo = 0; landing = Float.NaN; phase = Phase.FLY; throws++; gull?.let { it.need = it.whole }; rest = 0f
        repeat(deck[Card.ICICLE]) { n -> lances += Lance((stand + (n - (deck[Card.ICICLE] - 1) / 2f) * 1.05f).coerceIn(.4f, COLS - .4f), FLOOR + n * .5f) }
        return true
    }

    fun stomp(): Boolean {
        if (!ready || wave >= 0f || phase != Phase.FLY && phase != Phase.AIM) return false
        gauge = 0f; wave = FLOOR; waveRow = Int.MAX_VALUE; events += Event.Stomp(stand); return true
    }

    fun revive() {
        if (phase != Phase.CRUSHED) return
        goal = if (whole) -(ice.rows - Rules.SHOWN).toFloat() else goal - 5f; whole = false; top = goal; gauge = need; phase = Phase.AIM
    }

    fun step(dt: Float) {
        when (phase) {
            Phase.AIM -> { slide(dt); stepWave(dt); settle(); stepPieces(dt); stepGull(dt) }
            Phase.FLY -> {
                flown += dt; emit(dt); stepBalls(dt); stepLances(dt); stepWave(dt); settle(); stepPieces(dt); stepGull(dt)
                if (phase == Phase.FLY && waiting == 0 && balls.isEmpty() && lances.isEmpty() && pieces.isEmpty() && wave < 0f) { rest += dt; if (rest > .12f) turn() }
            }
            // (The clock goes on: a snowball that would never come down is called back here too.)
            Phase.FREED -> { flown += dt; stepBalls(dt); stepPieces(dt); stepFinale(dt) }
            else -> slide(dt)
        }
    }

    private fun slide(dt: Float) { if (top != goal) top = if (top < goal) min(goal, top + dt * 4.5f) else goal }

    /** The volley is over: the camp moves to where the first snowball came down, and the glacier comes one row nearer. */
    private fun turn() {
        if (!landing.isNaN()) stand = landing
        val lowest = low
        val rows = max(Rules.creep(stage), min(kotlin.math.ceil(Rules.SHOWN - lowest).toInt(), -top.toInt()))
        goal += rows
        events += Event.Down(rows)
        phase = if (lowest + rows > Rules.LINE + .01f) Phase.CRUSHED else Phase.AIM
        if (phase == Phase.CRUSHED) { events += Event.Crushed; note() } else if (lowest + rows + Rules.creep(stage) > Rules.LINE + .01f) events += Event.Danger
        if (phase == Phase.AIM) visit(lowest + rows) else gull = null
    }

    /** Whether a gull comes, stays or goes. (With dice of its own: the ice falls as it would without.) */
    private fun visit(lowest: Float) {
        gull?.let { if (--it.left <= 0 || FLOOR - lowest < Rules.ROOM) leave(); return }
        val dice = Random(seed * 131 + stage * 17 + throws); if (stage < 2 || FLOOR - lowest < Rules.ROOM || dice.nextInt(Rules.VISITS) > 0) return
        val right = dice.nextBoolean(); gull = Gull(if (right) -1.6f else COLS + 1.6f, FLOOR - 4f, if (right) 1 else -1, dice.nextInt(3) == 0, max(2, (count * Rules.STUBBORN + .5f).toInt())); events += Event.Visit
    }
    private fun leave() { gull?.let { events += Event.Away(it.x, it.y, it.way) }; gull = null }
    private fun stepGull(dt: Float) {
        val q = gull ?: return; q.x += q.way * Rules.GULL * dt; if (q.x > COLS - 1f) q.way = -1 else if (q.x < 1f) q.way = 1
        q.y += (min(FLOOR - 2.6f, max(low + 1.5f, FLOOR - 5.6f)) - q.y) * min(1f, dt * 2f)
    }
    private fun snatch(q: Gull) {
        gull = null; score += Rules.LOOT_SCORE; events += Event.Caught(q.x, q.y, q.way, if (q.snow) Rules.LOOT_SNOW else 0)
        if (q.snow) plus += Rules.LOOT_SNOW else catch(Rules.LOOT_FISH, q.x, q.y)
    }

    private fun emit(dt: Float) {
        if (waiting == 0) return
        gap -= dt
        while (gap <= 0f && waiting > 0) {
            val hot = deck[Card.HOT] > 0 && waiting % max(2, 7 - deck[Card.HOT]) == 0
            balls += Ball(stand, FLOOR - BALL_R, sin(angle) * SPEED, -cos(angle) * SPEED, BALL_R * (1f + .22f * deck[Card.BIG]), hot, throws)
            waiting--; events += Event.Throw(waiting)
            gap += min(.06f, 1.5f / count)
        }
    }

    private fun stepBalls(dt: Float) {
        val hurry = 1f + ((flown - Rules.HURRY_AFTER) * .35f).coerceIn(0f, Rules.HURRY_MAX - 1f)
        var n = 0
        while (n < balls.size) {
            val b = balls[n]
            val d = dt * hurry
            b.age += d; b.since += d
            // (Caught on a shelf of rock a snowball could go on for ever: called back, it drops through everything.)
            val called = flown > Rules.PULL_AFTER || waiting == 0 && flown - met > Rules.IDLE
            if (called) { b.vx *= .9f; b.vy = Rules.CALLED }
            b.x += b.vx * d; b.y += b.vy * d
            var wall = false
            if (b.x < b.r) { b.x = b.r; b.vx = abs(b.vx); wall = true } else if (b.x > COLS - b.r) { b.x = COLS - b.r; b.vx = -abs(b.vx); wall = true }
            if (b.y < b.r) { b.y = b.r; b.vy = abs(b.vy); wall = true }
            if (wall && b.vy < SPEED * .3f && rng.nextInt(3) == 0) events += Event.Wall(b.x, b.y)
            gull?.let { if (!b.pecked && hypot(b.x - it.x, b.y - it.y) < Rules.WIDE + b.r) { b.pecked = true; if (--it.need <= 0) snatch(it) else events += Event.Pecked(b.x, b.y, it.need) } }
            if (!called) strike(b)
            if (b.y > FLOOR - b.r && b.vy > 0f) {
                if (!called && b.lives < 1 && rng.nextFloat() < .2f * deck[Card.BOUNCE]) { b.lives++; b.y = FLOOR - b.r; b.vy = -abs(b.vy); trim(b); n++; continue }
                val first = landing.isNaN()
                if (first) landing = b.x.coerceIn(.6f, COLS - .6f)
                events += Event.Land(b.x, first)
                balls.removeAt(n)
            } else n++
        }
    }

    private fun trim(b: Ball) {
        val least = SPEED * Rules.STEEP
        if (abs(b.vy) < least) b.vy = if (b.vy == 0f) least else sign(b.vy) * least
        val s = SPEED / hypot(b.vx, b.vy); b.vx *= s; b.vy *= s
    }

    /** Where a snowball touches ice: the cell (or -1), the way out of it, and how far the middle of the ball is from it. */
    private var hit = -1
    private var nx = 0f
    private var ny = 0f
    private var near = 0f
    private fun meet(b: Ball): Boolean {
        val y = b.y - top
        val r0 = (y - b.r).toInt(); val r1 = (y + b.r).toInt()
        hit = -1; near = b.r; nx = 0f; ny = 0f
        if (y + b.r < 0f || r0 >= ice.rows) return false
        for (r in max(0, r0)..min(ice.rows - 1, r1)) for (c in max(0, (b.x - b.r).toInt())..min(COLS - 1, (b.x + b.r).toInt())) {
            if (!ice.solid(c, r)) continue
            val dx = b.x - b.x.coerceIn(c.toFloat(), c + 1f); val dy = y - y.coerceIn(r.toFloat(), r + 1f); val far = hypot(dx, dy)
            if (far >= near) continue
            near = far; hit = ice.at(c, r)
            if (far > 1e-4f) { nx = dx / far; ny = dy / far }
            else {
                val l = b.x - c; val t = y - r; val least = min(min(l, 1 - l), min(t, 1 - t))
                nx = if (least == l) -1f else if (least == 1 - l) 1f else 0f; ny = if (nx != 0f) 0f else if (least == t) -1f else 1f
            }
        }
        return hit >= 0
    }
    /** Turns a snowball back from what it met. */
    private fun turnBack(b: Ball) {
        b.x += nx * (b.r - near); b.y += ny * (b.r - near)
        val into = b.vx * nx + b.vy * ny
        if (into < 0f) { b.vx -= 2 * into * nx; b.vy -= 2 * into * ny; trim(b) }
    }

    /** The way a snowball would take if thrown so: x and y of points a third of a cell apart, until `more` cells past the first ice it meets. */
    fun trace(to: Float, more: Float): FloatArray {
        val most = PI.toFloat() / 2 - Rules.FLATTEST; val a = to.coerceIn(-most, most)
        val b = Ball(stand, FLOOR - BALL_R, sin(a) * SPEED, -cos(a) * SPEED, BALL_R * (1f + .22f * deck[Card.BIG]), false, 0)
        val out = ArrayList<Float>(); val dt = 1f / 240; var left = 60f; var met = false; var gone = 0f
        while (left > 0f && b.y < FLOOR) {
            b.x += b.vx * dt; b.y += b.vy * dt; val l = SPEED * dt; left -= l; gone += l
            if (b.x < b.r) { b.x = b.r; b.vx = abs(b.vx) } else if (b.x > COLS - b.r) { b.x = COLS - b.r; b.vx = -abs(b.vx) }
            if (b.y < b.r) { b.y = b.r; b.vy = abs(b.vy) }
            if (meet(b)) { turnBack(b); if (!met) { met = true; left = more } }
            if (gone >= 1f / 3) { gone -= 1f / 3; out += b.x; out += b.y }
        }
        return out.toFloatArray()
    }

    private fun strike(b: Ball) {
        if (!meet(b)) return
        val hit = hit; val nx = nx; val ny = ny
        val fresh = hit != b.struck || b.since > .05f
        val melts = b.hot && ice.kind[hit].breaks && b.melted < 3 + deck[Card.HOT]
        if (!melts) turnBack(b)
        if (!fresh) return
        b.struck = hit; b.since = 0f
        hits++; met = flown
        val kind = ice.kind[hit]
        if (melts) { b.melted++; if (deck.has(Fusion.METEOR)) b.r = min(.7f, b.r * 1.08f) }
        val cx = hit % COLS + .5f; val cy = top + hit / COLS + .5f
        events += Event.Knock(b.x - nx * b.r, b.y - ny * b.r, nx, ny, hit, kind, combo)
        hurt(hit, power * (if (melts) 3f else 1f), b)
        val every = 16 - deck[Card.BOLT] * 2
        if (deck[Card.BOLT] > 0 && hits % every == 0) bolt(cx, cy, 2 + deck[Card.BOLT] / 2)
    }

    private fun hurt(i: Int, by: Float, from: Ball?) {
        if (!ice.kind[i].breaks) return
        ice.hp[i] -= by
        if (ice.hp[i] <= 1e-3f) smash(i, from)
    }

    private fun smash(i: Int, from: Ball?) {
        val kind = ice.kind[i]; val item = ice.item[i]
        if (kind == Kind.NONE) return
        val c = i % COLS; val r = i / COLS; val x = c + .5f; val y = top + r + .5f
        ice.clear(i); dirty = true; combo++; broken++
        val gain = 10 + combo / 5
        score += gain; charge(1f)
        events += Event.Break(x, y, kind, item, combo, gain)
        loose(item, x, y, from)
        if (from != null) {
            if ((!from.child || deck.has(Fusion.SWARM)) && rng.nextFloat() < .05f * deck[Card.SPLIT]) split(from, x, y, 1)
            if (rng.nextFloat() < .035f * deck[Card.BLAST]) blast(x, y, 1.5f + .1f * deck[Card.BLAST], 2f)
            if (deck[Card.CRACK] > 0 && rng.nextFloat() < .25f) crack(c, r, 2 + deck[Card.CRACK])
        }
    }

    private fun loose(item: Item, x: Float, y: Float, from: Ball?) {
        when (item) {
            Item.NONE -> Unit
            Item.BOMB -> blast(x, y, 2.3f, 6f)
            Item.SPLIT -> if (from != null) split(from, x, y, 3) else Unit
            Item.PLUS -> { plus++; events += Event.Plus(x, y) }
            Item.FISH -> catch(1, x, y)
            Item.RAY -> ray(x, y)
        }
    }

    private var share = 0f
    /** Fish caught: with a better net each is worth more (what is left over a whole fish waits for the next). */
    private fun catch(count: Int, x: Float, y: Float) { share += count * (1f + .25f * has(Gear.NET)); val n = share.toInt(); share -= n; fish += n; score += 50 * count; events += Event.Fish(x, y, n) }

    private fun split(from: Ball, x: Float, y: Float, more: Int) {
        if (balls.size > 160) return
        events += Event.Split(x, y)
        val a = kotlin.math.atan2(from.vx, -from.vy)
        repeat(more) { n ->
            val turn = (n - (more - 1) / 2f) * .5f + (if (more == 1) .45f * (if (rng.nextBoolean()) 1 else -1) else .12f)
            val t = a + turn
            balls += Ball(from.x, from.y, sin(t) * SPEED, -cos(t) * SPEED, from.r, false, from.born).also { it.lives = 1; it.child = true; trim(it) }
        }
    }

    private fun blast(x: Float, y: Float, r: Float, by: Float) {
        events += Event.Blast(x, y, r)
        val cy = y - top
        for (rr in max(0, (cy - r).toInt())..min(ice.rows - 1, (cy + r).toInt())) for (c in max(0, (x - r).toInt())..min(COLS - 1, (x + r).toInt())) {
            val i = ice.at(c, rr); if (ice.kind[i] == Kind.NONE || top + rr + 1 <= 0f) continue
            val d = hypot(c + .5f - x, rr + .5f - cy); if (d > r) continue
            if (ice.kind[i] == Kind.ROCK) { smash(i, null); continue }
            hurt(i, by * power * (1.2f - .6f * d / r), null)
        }
    }

    private fun bolt(x: Float, y: Float, most: Int) {
        // (The chance is drawn once for each cell: drawn anew at every comparison, the order would contradict itself.)
        val near = ice.kind.indices.filter { ice.kind[it].breaks && top + it / COLS + 1 > 0f }
            .map { it to hypot(it % COLS + .5f - x, top + it / COLS + .5f - y) + rng.nextFloat() * 2.5f }.sortedBy { it.second }.take(most)
        for ((i, _) in near) {
            val tx = i % COLS + .5f; val ty = top + i / COLS + .5f
            events += Event.Bolt(x, y, tx, ty)
            if (deck.has(Fusion.THUNDER)) blast(tx, ty, 1.3f, 2f) else hurt(i, power * 2.5f, null)
        }
    }

    private fun ray(x: Float, y: Float) {
        events += Event.Ray(x, y)
        val row = (y - top).toInt()
        for (c in 0 until COLS) { val i = ice.at(c, row); if (ice.kind[i].breaks) hurt(i, power * 6f, null) }
        for (r in 0 until ice.rows) if (top + r + 1 > 0f) { val i = ice.at(x.toInt(), r); if (ice.kind[i].breaks) hurt(i, power * 6f, null) }
    }

    private fun crack(c0: Int, r0: Int, steps: Int) {
        var c = c0; var r = r0
        repeat(steps) {
            when (rng.nextInt(4)) { 0 -> c++; 1 -> c--; 2 -> r-- ; else -> r++ }
            if (!ice.solid(c, r)) return
            hurt(ice.at(c, r), power * 1.2f, null)
        }
    }

    private fun stepLances(dt: Float) {
        val it = lances.iterator()
        while (it.hasNext()) {
            val l = it.next(); l.y -= 34f * dt
            if (l.y < 0f) { it.remove(); continue }
            val r = (l.y - top).toInt(); val c = l.x.toInt()
            if (l.y >= top && r < ice.rows && ice.solid(c, r)) {
                val i = ice.at(c, r)
                if (!ice.kind[i].breaks) { it.remove(); continue }
                if (l.done.add(i)) { hurt(i, power * (2f + deck[Card.ICICLE]), null); if (deck.has(Fusion.LANCE)) crack(c, r, 4) }
            }
        }
    }

    private fun charge(by: Float) {
        val before = ready
        gauge = min(need, gauge + by * (1f + .2f * deck[Card.STOMP]))
        if (!before && ready) events += Event.Ready
    }

    private fun stepWave(dt: Float) {
        if (wave < 0f) return
        wave -= 30f * dt
        val by = Rules.STOMP * (1f + .25f * deck[Card.STOMP]) * Rules.hp(stage, Kind.ICE) / Rules.DAMAGE
        val row = kotlin.math.floor(wave - top).toInt()
        if (waveRow == Int.MAX_VALUE) waveRow = ice.rows
        while (waveRow > row && waveRow > 0) {
            waveRow--
            if (top + waveRow + 1 <= 0f) break
            for (c in 0 until COLS) hurt(ice.at(c, waveRow), by, null)
        }
        if (wave < 0f || row < 0) wave = -1f
    }

    /** Whatever hangs on nothing comes down. */
    private fun settle() {
        if (!dirty) return
        dirty = false
        for (cells in ice.loose()) {
            val p = Piece(cells, Array(cells.size) { ice.kind[cells[it]] }, Array(cells.size) { ice.item[cells[it]] }, top)
            for (i in cells) ice.clear(i)
            pieces += p; events += Event.Loose(p)
            if (p.find) { leave(); phase = Phase.FREED; finale = .5f; waiting = 0; events += Event.Freed }
        }
    }

    private fun stepPieces(dt: Float) {
        val it = pieces.iterator(); var shock = 0f
        while (it.hasNext()) {
            val p = it.next()
            p.speed += Rules.FALL * dt; p.drop += p.speed * dt
            var ground = false; var on: ArrayList<Int>? = null
            for (i in p.cells) {
                val c = i % COLS; val foot = p.top + i / COLS + 1 + p.drop
                if (foot >= FLOOR + .2f) ground = true
                val r = (foot - top).toInt()
                if (ice.solid(c, r)) (on ?: ArrayList<Int>().also { on = it }) += ice.at(c, r)
            }
            val under = on
            if (!ground && under == null) continue
            it.remove()
            val n = p.cells.size; val gain = Rules.dropScore(n)
            score += gain; combo += n; broken += n; bestDrop = max(bestDrop, n)
            charge(Rules.dropCharge(n) * (if (deck.has(Fusion.AVALANCHE)) 2f else 1f))
            val x = p.cells.map { it % COLS + .5f }.average().toFloat(); val y = p.cells.maxOf { p.top + it / COLS + 1 + p.drop }
            events += Event.Crash(p, x, min(y, FLOOR), n, gain, ground)
            val caught = p.items.count { it == Item.FISH }
            if (caught > 0) catch(caught, x, min(y, FLOOR))
            repeat(p.items.count { it == Item.PLUS }) { plus++; events += Event.Plus(x, min(y, FLOOR)) }
            if (under != null) { val each = n * 1.5f * power / under.size; for (i in under.distinct()) if (ice.kind[i] == Kind.ROCK) smash(i, null) else hurt(i, each, null) }
            if (deck[Card.HEAVY] > 0) shock += n * .03f * deck[Card.HEAVY]
        }
        if (shock > 0f) for (i in ice.kind.indices) if (ice.kind[i].breaks && top + i / COLS + 1 > 0f) hurt(i, shock * power, null)
    }

    /** The find is out: what is left of the glacier goes too, faster and faster. */
    private fun stepFinale(dt: Float) {
        finale -= dt
        if (pieces.any { it.find }) return
        while (finale <= 0f) {
            val i = ice.kind.indices.lastOrNull { ice.kind[it] != Kind.NONE }
            if (i == null) {
                if (balls.isNotEmpty() || pieces.isNotEmpty()) return
                val bonus = max(0, 8 - throws) * 100
                score += bonus; phase = Phase.CLEAR; events += Event.Clear(stage, throws, bonus); note(); return
            }
            val x = i % COLS + .5f; val y = top + i / COLS + .5f
            if (ice.item[i] == Item.FISH) catch(1, x, y)
            if (ice.item[i] == Item.PLUS) { plus++; events += Event.Plus(x, y) }
            ice.clear(i); combo++; score += 10; events += Event.Finale(i, x, y); finale += .012f
        }
    }

    /** (For bots and pictures: without the gull, which they do not think of.) */
    fun copy(): Run {
        val o = Run(0, deck.copy(), gear)
        o.rng = Random(rng.nextInt()); o.stage = stage; o.mood = mood; o.ice = ice.copy(); o.top = top; o.goal = goal; o.stand = stand; o.count = count; o.plus = plus
        o.gauge = gauge; o.throws = throws; o.score = score; o.phase = phase; o.fish = fish; o.hits = hits
        return o
    }

    companion object {
        /** The run that wrote this line, standing where it stood then: before a whole glacier, or at the end of one. Null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 18 || p[0] != "1") return null
            val n = p.subList(1, 15).map { it.toIntOrNull()?.takeIf { v -> v >= 0 } ?: return null }; if (n[1] !in 1..9999 || n[2] > 2 || n[5] > n[4] || n[7] > n[6]) return null
            fun numbers(s: String, most: List<Int>) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == most.size && it.indices.all { i -> it[i] in 0..most[i] } }
            val gear = numbers(p[15], Gear.entries.map { it.most }) ?: return null; val cards = numbers(p[16], Card.entries.map { it.most }) ?: return null; val fused = numbers(p[17], Fusion.entries.map { 1 }) ?: return null
            val deck = Deck(); cards.forEachIndexed { i, v -> deck.level[i] = v }; Fusion.entries.forEachIndexed { i, f -> if (fused[i] == 1) deck.fused += f }
            val r = Run(n[0], deck, gear.toIntArray()); r.plus = n[6]; r.fish = n[4]; r.gauge = n[8] / 1000f; if (n[1] > 1) { r.stage = n[1] - 1; r.next() }
            r.plusThen = n[6] - n[7]; r.fishThen = n[4] - n[5]; r.score = n[3]; r.gauge = n[8] / 1000f; r.stand = (n[9] / 1000f).coerceIn(.6f, COLS - .6f); r.throws = n[10]; r.bestDrop = n[11]; r.broken = n[12]; r.hits = n[13]
            if (n[2] == 1) { r.phase = Phase.CLEAR; for (i in r.ice.kind.indices) r.ice.clear(i) }
            if (n[2] == 2) { r.phase = Phase.CRUSHED; r.whole = true; r.goal += kotlin.math.ceil(Rules.LINE + .1f - r.low); r.top = r.goal }
            r.note(); return r
        }
    }
}
