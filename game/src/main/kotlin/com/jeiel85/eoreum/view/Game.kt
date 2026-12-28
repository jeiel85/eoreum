package com.jeiel85.eoreum.view

import com.badlogic.gdx.Application
import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Align
import com.jeiel85.eoreum.core.Deck
import com.jeiel85.eoreum.core.FINDS
import com.jeiel85.eoreum.core.Gear
import com.jeiel85.eoreum.core.Goal
import com.jeiel85.eoreum.core.Goals
import com.jeiel85.eoreum.core.Phase
import com.jeiel85.eoreum.core.Pick
import com.jeiel85.eoreum.core.Run
import com.jeiel85.eoreum.core.Save
import com.jeiel85.eoreum.core.Watch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Place { LOGO, TITLE, PLAY }
/** What lies over the place. */
enum class Over { NONE, PAUSE, CARDS, CRUSHED, RESULT, GOALS, CAMP, MUSEUM, SETTINGS, HOW, CREDITS, WIPE }

/** The whole game: which screen is up, what its buttons do, and what is remembered. The same on a phone and in the window that its pictures are taken from. */
class Game(private val host: Host) : ApplicationAdapter() {
    lateinit var kit: Kit; private set
    lateinit var ui: Ui; private set
    private lateinit var painter: IcePainter
    private lateinit var ears: Ears
    private lateinit var save: Save
    private lateinit var goals: Goals
    private lateinit var tasks: Tasks
    var field: Field? = null; private set
    var place = Place.LOGO; private set
    var over = Over.NONE; private set
    private var since = 0f
    private var opened = 0f
    /** Set where time is given by hand (pictures): the length of a frame, and a size of its own. */
    var tick = 0f
    var wide = 0
    var tall = 0
    /** A seed for the next run (0: any). */
    var seed = 0
    private var cards = emptyList<Pick>()
    private var taken = -1
    private var takenFor = 0f
    private var rerolled = false
    /** Cards still to be picked for this glacier. */
    private var picks = 1
    private var revived = false
    private var fresh = false
    private var beat = false
    private var doubled = false
    private var shownFish = 0f
    private var looked = -1
    private val flakes = FloatArray(60 * 3) { Random(it).nextFloat() }
    private var said = ""
    private var asked = 0
    private var still = 0f
    /** For so long a screen that came up by itself takes no touches: a finger still busy with the game would press what it never saw. */
    private var calm = 0f
    private var placed = ""
    /** The line of the run that was last written down, and whether what this glacier held has been handed over. */
    private var put = ""; private var paid = false
    private var told = ""
    /** Pictures still to be got ready while the studio's mark is up, so that nothing stutters later. */
    internal val waiting = ArrayDeque(listOf("title", "logo", "bar", "slab", "back", "ledge") + List(6) { "pose$it" } + List(6) { "item$it" } + List(12) { "card$it" } + List(5) { "fusion$it" } + List(FINDS) { "find$it" } + List(5) { "gull$it" })

    override fun create() {
        kit = Kit(); painter = IcePainter(); ears = Ears(host); ui = Ui(kit, ears); save = Save(host.read("save")); goals = Goals(host.read("goals")); tasks = Tasks(ui, goals)
        ears.sounds = host.read("sound") != "off"; ears.music = host.read("music") != "off"; ears.shakes = host.read("feel") != "off"
        recall(); fit(); Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            private val v = Vector3(); private var onField = false
            private fun at(x: Int, y: Int): Vector3 { v.set(x.toFloat(), y.toFloat(), 0f); return ui.cam.unproject(v) }
            private fun out(x: Int, y: Int): Vector3 { v.set(x.toFloat(), y.toFloat(), 0f); return field!!.cam.unproject(v) }
            override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
                host.tell("touch $x,$y"); if (still > 0f || calm > 0f) return true
                if (pointer != 0) return true
                if (place == Place.LOGO) { if (waiting.isEmpty()) go(Place.TITLE); return true }
                onField = !at(x, y).let { ui.down(it.x, it.y) } && place == Place.PLAY && over == Over.NONE
                if (onField) out(x, y).let { field?.touch(it.x, it.y) }; return true
            }
            override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean { if (pointer == 0 && onField) out(x, y).let { field?.drag(it.x, it.y) }; return true }
            override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean { if (pointer == 0) { if (onField) { out(x, y).let { field?.drag(it.x, it.y) }; field?.lift() } else at(x, y).let { ui.up(it.x, it.y) }; onField = false }; return true }
            override fun keyDown(key: Int): Boolean { if (key == Input.Keys.BACK || key == Input.Keys.ESCAPE) { if (still <= 0f) back(); return true }; return false }
        }
    }
    private fun fit() { val w = if (wide > 0) wide else Gdx.graphics.width; val h = if (tall > 0) tall else Gdx.graphics.height; if (w == 0 || h == 0) return; ui.resize(w, h, if (wide > 0) 60 else Gdx.graphics.safeInsetTop, if (wide > 0) 30 else Gdx.graphics.safeInsetBottom); field?.resize(w, h, ui.h - ui.high, ui.low, ui.w) }
    override fun resize(width: Int, height: Int) = fit()
    override fun pause() { if (place == Place.PLAY && over == Over.NONE) show(Over.PAUSE); keep() }
    private fun keep() { host.write("save", save.line); host.write("goals", goals.line) }
    private var watch: Watch? = null
    private fun open(run: Run) = Field(kit, painter, ears, run).also { f -> f.taught = save.runs > 0; val w = Watch(goals, run); watch = w; f.seen = w::see }
    /** Writes down the run that is going on, as it was when this glacier began or ended: when the system closes the game, it goes on from there. (Nothing once its result has been shown.) */
    private fun jot() { val f = field; put = f?.run?.mark ?: ""; host.write("run", if (f == null || over == Over.RESULT) "" else (listOf(put) + listOf(revived, paid, fresh).map { if (it) "1" else "0" } + "${f.what}").joinToString("|")) }
    private fun recall() {
        val p = host.read("run").split("|"); if (p.size != 5) return; val run = Run.read(p[0]) ?: return; val what = p[4].toIntOrNull()?.takeIf { it in 0 until FINDS } ?: return
        field = open(run).also { it.what = what; it.find = "find$what" }; revived = p[1] == "1"; paid = p[2] == "1"; fresh = p[3] == "1"; put = run.mark
    }
    private fun go(to: Place) { place = to; since = 0f; show(Over.NONE) }
    fun show(o: Over) { calm = if (place == Place.PLAY && over == Over.NONE && o != Over.NONE && o != Over.PAUSE) .45f else 0f; over = o; opened = 0f }
    /** The back key: closes what is open, stops the game, and from the title leaves. */
    fun back() { when {
        place == Place.LOGO -> go(Place.TITLE)
        over == Over.HOW && place == Place.PLAY -> show(Over.PAUSE)
        over == Over.WIPE -> show(Over.SETTINGS)
        over == Over.PAUSE -> show(Over.NONE)
        over == Over.CARDS || over == Over.CRUSHED -> Unit
        over == Over.RESULT -> home()
        over != Over.NONE -> show(Over.NONE)
        place == Place.PLAY -> show(Over.PAUSE)
        else -> host.leave()
    } }

    fun start() {
        val s = if (seed != 0) seed else Random.nextInt(1, 1 shl 30)
        field?.dispose(); goals.begin(); tasks.hush(); field = open(Run(s, Deck(), save.gear.copyOf())); watch?.found(save.found); fit(); revived = false; doubled = false; beat = false; stage(); go(Place.PLAY)
    }
    /** A new glacier: what is frozen into it. */
    private fun stage() { val f = field!!; f.what = save.next(f.run.seed, f.run.stage); f.find = "find${f.what}"; rerolled = false; taken = -1; paid = false }
    private fun home() { between { if (field?.run?.phase == Phase.CRUSHED) { field?.dispose(); field = null }; go(Place.TITLE) } }

    /** How long a frame takes lately, and for how long that has been too much. */
    private var pace = 1f / 60; private var slow = 0f
    /** The ice is the heaviest thing here. On a phone that cannot draw it in time it is drawn coarser, in two steps, for as long as the app is open. */
    private fun keepUp() {
        if (place != Place.PLAY || over != Over.NONE || tick > 0f || kit.grain < .5f || Gdx.app.type != Application.ApplicationType.Android) return
        val dt = Gdx.graphics.deltaTime; if (dt > .5f) return
        pace += (dt - pace) * .05f; slow = if (pace > max(1f / 42, 1.5f / max(1, Gdx.graphics.displayMode.refreshRate))) slow + dt else max(0f, slow - dt)
        if (slow > 1.5f) { kit.grain = if (kit.grain > .7f) .6f else .4f; slow = 0f; pace = 1f / 60; host.tell("grain ${kit.grain}") }
    }
    override fun render() {
        val dt = if (tick > 0f) tick else Gdx.graphics.deltaTime.coerceAtMost(1f / 20)
        since += dt; opened += dt; if (still > 0f) still -= dt; if (calm > 0f) calm -= if (tick > 0f) tick else Gdx.graphics.deltaTime; keepUp(); if (place != Place.PLAY) kit.ahead(if (place == Place.LOGO) 20 else 6)
        val f = field
        ears.play(when { place == Place.LOGO -> ""; place == Place.PLAY && over != Over.RESULT -> "dig"; else -> "camp" }, dt, over != Over.NONE && place == Place.PLAY)
        if (place == Place.PLAY && f != null) {
            if (over == Over.NONE || over == Over.CARDS || over == Over.CRUSHED) f.step(dt)
            while (goals.fresh.isNotEmpty()) { val g = goals.fresh.removeFirst(); save.earn(g.pay); tasks.tell(g); ears.sound("plus"); ears.knock(40, .6f); keep(); host.tell("goal $g") }
            f.draw(); if (f.run.mark !== put) jot()
            if (over == Over.NONE && f.run.phase == Phase.CLEAR && f.since > 1.15f) { if (!paid) { paid = true; fresh = save.dig(f.what); watch?.found(save.found); save.earn(f.run.haul); keep(); jot() }; cards = f.run.offer(); picks = f.run.mood.picks; taken = -1; show(Over.CARDS); ears.sound("card") }
            if (over == Over.NONE && f.run.phase == Phase.CRUSHED && f.since > 1.3f) { if (revived) finish() else show(Over.CRUSHED) }
        } else { Gdx.gl.glClearColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT) }
        ui.begin(dt); kit.batch.begin()
        when (place) { Place.LOGO -> logo(); Place.TITLE -> title(dt); Place.PLAY -> ui.round("멈춤", ui.w - .95f, ui.high - .8f, .52f, { show(Over.PAUSE) }) { x, y, r -> for (s in intArrayOf(-1, 1)) kit.box(x + s * r * .3f - r * .13f, y - r * .42f, r * .26f, r * .84f, Ink.SNOW) } }
        when (over) {
            Over.NONE -> Unit; Over.PAUSE -> paused(dt); Over.CARDS -> cards(dt); Over.CRUSHED -> crushed(); Over.RESULT -> result(dt); Over.CAMP -> camp(); Over.GOALS -> trying(); Over.MUSEUM -> museum()
            Over.SETTINGS -> settings(); Over.HOW -> how(); Over.CREDITS -> credits(); Over.WIPE -> wipe()
        }
        if (place == Place.PLAY && (over == Over.NONE || over == Over.CARDS)) tasks.note(dt)
        kit.batch.end()
        val now = "screen $place $over"; if (now != said) { said = now; host.tell(now) }
        if (host.heard) f?.run?.let { r -> val how = "run ${r.stage} ${r.throws} ${r.phase} ${if (r.top == r.goal) "still" else "moving"} ${r.count}"; if (how != told) { told = how; host.tell("$how score ${r.score} low ${r.low}") } }
        if (host.heard) { val spots = ui.places; if (spots != placed) { placed = spots; host.tell("places $spots") } }
    }
    private fun finish() { val r = field!!.run; save.earn(r.haul); beat = save.note(r.score, r.stage); shownFish = 0f; host.trade.finished(); keep(); show(Over.RESULT); jot(); ears.sound("over") }

    private fun logo() {
        val a = min(1f, since * 2.4f) * min(1f, max(0f, (1.9f - since) * 3f)); val y = ui.h * .54f
        kit.draw(kit.rough, ui.w / 2, y, 5.6f, 1.9f, 0f, Ink.ORANGE, a); ui.title("EL STUDIO", ui.w / 2, y, .82f, Ink.SNOW, alpha = a)
        repeat(2) { waiting.removeFirstOrNull()?.let(kit::picture) }
        if (since > 1.9f && waiting.isEmpty()) go(Place.TITLE)
    }
    private fun cover(name: String, alpha: Float = 1f, drift: Float = 0f) { val p = kit.picture(name); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, ui.w / 2 + drift, ui.h / 2, p.regionWidth * k, p.regionHeight * k, 0f, Color.WHITE, alpha) }
    private fun snowfall(alpha: Float = .9f) { for (i in 0 until 60) { val s = .05f + flakes[i * 3 + 2] * .1f; val y = ((flakes[i * 3 + 1] - since * (.03f + s * .35f)) % 1f + 1f) % 1f; kit.draw(kit.rough, flakes[i * 3] * ui.w + sin(since * .7f + i) * .3f, y * ui.h, s, s, 0f, Ink.SNOW, alpha) } }

    private fun title(dt: Float) {
        // The picture leaves room below for the buttons: there its snow goes on, turned over.
        // (A screen nearly as wide as high, as an unfolded phone's, has the picture on the right, the walls of ice going on beside it, and the buttons on the left.)
        val p = kit.picture("title"); val broad = ui.w > ui.h * .72f; val k = if (broad) ui.h / p.regionHeight else max(ui.w * 1.02f / p.regionWidth, ui.h * .885f / p.regionHeight); val pw = p.regionWidth * k; val ph = p.regionHeight * k; val x = if (broad) min(ui.w - pw / 2, ui.w * .64f) else ui.w / 2 + sin(since * .25f) * .06f
        // (On a low, wide screen it is pushed up, so that the leader stands above the buttons.)
        val b = ui.low + .3f; val lift = if (broad) 0f else (b + 4.75f - (ui.h - ph * .856f)).coerceIn(0f, 2.6f); val seam = ui.h - ph + lift; val snow = TextureRegion(p, 0, (p.regionHeight * .88f).toInt(), p.regionWidth, (p.regionHeight * .12f).toInt())
        kit.draw(p, x, seam + ph / 2, pw, ph); if (seam > 0) kit.draw(snow, x, seam / 2 + .02f, pw, -seam - .04f)
        if (broad) for (s in intArrayOf(-1, 1)) {
            // (Only the outer strip of the wall, turned over again and again: a range of peaks.)
            val n = (p.regionWidth * .18f).toInt(); val wall = TextureRegion(p, if (s < 0) 0 else p.regionWidth - n, 0, n, p.regionHeight); val step = n * k; var m = x + s * (pw + step) / 2; var turn = -1
            while (m > -step && m < ui.w + step) { kit.draw(wall, m - s * .01f, ph / 2, step * turn + .02f * turn, ph); m += s * step; turn = -turn }
        }
        snowfall()
        val c = if (broad) (x - 2f) / 2 else ui.w / 2; val drop = Interpolation.bounceOut.apply(min(1f, since / .7f)); val tall = 4.5f - lift * .5f; val y = ui.high - .05f - tall / 2
        ui.fit("logo", c, y + (1 - drop) * 7f, 6.6f, tall)
        if (save.runs > 0) { kit.draw(kit.picture("bar"), c, y - tall / 2 - .15f, 5.6f, .82f, 0f, Ink.DARK); ui.words("최고 ${commas(save.best)}점  ·  빙하 ${save.stage}", c, y - tall / 2 - .15f, .4f, Ink.SNOW, within = 5f) }
        val going = field != null
        if (going) { ui.button("이어 하기", "이어 하기", c, b + 3.75f, 6.4f, 1.55f, small = "빙하 ${field!!.run.stage} · ${commas(field!!.run.score)}점") { go(Place.PLAY) }; ui.button("새로 하기", "새로 하기", c, b + 5.35f, 4.4f, 1.05f, Ink.DARK) { start() } }
        else ui.button("게임 시작", "게임 시작", c, b + 3.75f, 6.4f, 1.65f) { start() }
        ui.button("기지", "기지", c - 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.DARK, icon = "item3") { show(Over.CAMP) }
        ui.button("과제", "과제", c, b + 2.1f, 2.5f, 1.2f, Ink.DARK, icon = "item5") { tasks.turn(); show(Over.GOALS) }
        ui.button("전시관", "전시관", c + 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.DARK, icon = "find0") { looked = -1; show(Over.MUSEUM) }
        if (Gear.entries.any { save[it] < it.most && save.fish >= it.cost(save[it]) }) kit.draw(kit.disc, c - 1.5f, b + 2.6f, .34f, .34f, 0f, Ink.ORANGE)
        ui.link("놀이 방법", "놀이 방법", c - 2.7f, b + .75f, .4f, Ink.NIGHT) { show(Over.HOW) }; ui.link("설정", "설정", c, b + .75f, .4f, Ink.NIGHT) { show(Over.SETTINGS) }; ui.link("만든 이들", "만든 이들", c + 2.7f, b + .75f, .4f, Ink.NIGHT) { show(Over.CREDITS) }
    }

    private fun paused(dt: Float) {
        ui.cover(); val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 8.2f, 12.2f); ui.title("잠깐 멈춤", c, m + 5f, .85f, Ink.DARK)
        ui.button("계속하기", "계속하기", c, m + 3.45f, 5.8f, 1.5f) { show(Over.NONE) }
        tasks.rows(c, m + 1.95f, 6.9f, .84f, dt)
        toggles(c, m - 1.2f)
        ui.button("놀이 방법", "놀이 방법", c, m - 2.95f, 5.8f, 1.15f, Ink.TEAL) { show(Over.HOW) }
        ui.button("처음 화면으로", "처음 화면으로", c, m - 4.4f, 5.8f, 1.15f, Ink.DARK) { go(Place.TITLE) }
    }
    private fun toggles(c: Float, y: Float) {
        fun one(n: Int, label: String, on: Boolean, flip: () -> Unit) = ui.button(label, label, c + (n - 1) * 1.98f, y, 1.85f, 1.15f, if (on) Ink.TEAL else Ink.SEA, if (on) Ink.SNOW else Ink.PALE, small = if (on) "켜짐" else "꺼짐", act = flip)
        one(0, "소리", ears.sounds) { ears.sounds = !ears.sounds; host.write("sound", if (ears.sounds) "on" else "off") }
        one(1, "음악", ears.music) { ears.music = !ears.music; host.write("music", if (ears.music) "on" else "off") }
        one(2, "진동", ears.shakes) { ears.shakes = !ears.shakes; host.write("feel", if (ears.shakes) "on" else "off") }
    }

    private fun cards(dt: Float) {
        val f = field!!; ui.cover(min(.8f, opened * 4f)); val c = ui.w / 2; val top = min(ui.high - 1.2f, ui.h / 2 + 8.2f)
        val pop = Interpolation.swingOut.apply(min(1f, opened / .35f)); kit.draw(kit.rough, c, top - 1.9f, 5.4f * pop, 3.9f * pop, opened * 6f, Ink.TEAL, .55f)
        ui.fit(f.find, c, top - 1.9f, 4.3f * pop, 3.1f * pop); ui.title(Words.finds[f.what], c, top - 4.35f, .78f, Ink.SNOW, within = ui.w - 1f)
        ui.words((if (fresh) "처음 찾았어요" else "${save.finds[f.what]}번째 발견") + "  ·  물고기 +${f.run.haul}" + if (f.run.gained > 0) "  ·  눈덩이 +${f.run.gained}" else "", c, top - 5.15f, .38f, if (fresh) Ink.APRICOT else Ink.SEA, within = ui.w - .6f)
        val y = top - 9.75f; val w = min(3.12f, (ui.w - .5f) / 3); val h = 5.9f
        ui.title(if (picks > 1) "카드 두 장 고르기" else if (f.run.mood.picks > 1) "한 장 더 고르기" else "카드 고르기", c, y + h / 2 + .5f, .5f, Ink.SNOW)
        for ((n, p) in cards.withIndex()) {
            val t = Interpolation.swingOut.apply(((opened - .25f - n * .08f) / .3f).coerceIn(0f, 1f)); if (t <= 0f) continue
            val gone = taken >= 0 && taken != n; val x = c + (n - (cards.size - 1) / 2f) * (w + .06f); val lift = if (taken == n) Interpolation.pow2Out.apply(min(1f, takenFor * 4)) * .5f else 0f; val a = if (gone) max(0f, 1 - takenFor * 4) else 1f
            val name = if (p is Pick.Up) Words.name(p.card) else Words.name((p as Pick.Fuse).fusion)
            val press = if (taken < 0 && opened > .5f) ui.spot(name, x - w / 2, y - h / 2, w, h) { taken = n; takenFor = 0f; ears.sound(if (p is Pick.Fuse) "fuse" else "take"); ears.knock(24, .6f) } else 0f
            val k = t * (1 - press * .05f); val rare = p is Pick.Fuse || p is Pick.Up && p.levels == 3; val good = p is Pick.Up && p.levels == 2
            kit.draw(kit.picture("slab"), x + .06f, y - .12f + lift, w * k, h * k, 0f, Ink.NIGHT, .7f * a); kit.draw(kit.picture("slab"), x, y + lift, w * k, h * k, 0f, if (rare) Ink.ORANGE else if (good) Ink.APRICOT else Ink.PALE, a)
            val ink = if (rare) Ink.SNOW else Ink.DARK
            ui.fit(if (p is Pick.Up) "card${p.card.ordinal}" else "fusion${(p as Pick.Fuse).fusion.ordinal}", x, y + lift + 1.15f * k, w * .74f * k, 2.3f * k, alpha = a)
            ui.title(name, x, y + lift - .6f, .52f, ink, alpha = a, within = w - .35f)
            ui.words(if (p is Pick.Up) Words.effect(p.card, f.run.deck[p.card] + p.levels) else Words.effect((p as Pick.Fuse).fusion), x, y + lift - 1.25f, .36f, ink, alpha = a, within = w - .3f)
            if (p is Pick.Up) { val have = f.run.deck[p.card]; if (p.card.most <= 12) ui.pips(x, y + lift - 1.9f, have, min(6, p.card.most), p.levels, .22f) else ui.words("지금 ${f.run.count}개", x, y + lift - 1.9f, .28f, ink, alpha = a) } else ui.words("융합", x, y + lift - 1.9f, .34f, Ink.SUN, alpha = a)
            if (p is Pick.Up && p.levels > 1) { kit.draw(kit.rough, x, y + lift - 2.45f, 1.5f, .62f, 0f, Ink.DARK, a); ui.title("+${p.levels}", x, y + lift - 2.45f, .4f, Ink.SUN, alpha = a) }
        }
        if (taken >= 0) { takenFor += dt; if (takenFor > .55f) { f.run.deck.take(cards[taken]); watch?.took(cards[taken]); if (--picks > 0) { cards = f.run.offer(); taken = -1; opened = .12f; ears.sound("card") } else { f.run.next(); stage(); f.calm(); f.greet(); show(Over.NONE) } } }
        else if (!rerolled && opened > .5f) ui.button("다시 뽑기", "다시 뽑기", c, y - h / 2 - 1.05f, 4.4f, 1.15f, Ink.TEAL, small = if (host.trade.free) "빙하마다 한 번" else if (host.trade.ready) "광고 보기" else "지금은 광고가 없어요", on = host.trade.free || host.trade.ready) { reward { rerolled = true; cards = f.run.offer(); opened = .1f; ears.sound("card") } }
    }
    /** What an ad gives; whoever bought the ads off gets it at once. */
    /** An ad was asked for: until the answer comes nothing can be pressed (for some seconds at most), and it counts once, on the screen that asked. */
    private fun answer(then: (Boolean) -> Unit): (Boolean) -> Unit { val mine = ++asked; val from = place to over; still = 6f; return { if (mine == asked) { asked++; still = 0f; if (from == place to over) then(it) } } }
    private fun between(then: () -> Unit) { val done = answer { then() }; host.trade.between { done(true) } }
    private fun gift(free: String, ad: String) = if (host.trade.free) free else if (host.trade.ready) ad else "지금은 광고가 없어요"
    private val gifts get() = host.trade.free || host.trade.ready
    private fun reward(give: () -> Unit) { if (host.trade.free) give() else host.trade.watch(answer { if (it) give() }) }

    private fun crushed() {
        ui.cover(min(.72f, opened * 3f)); val f = field!!; val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 7.8f, 8.6f); ui.title("빙하가 기지를 덮쳤어요", c, m + 3.2f, .62f, Ink.DARK, within = 7f)
        ui.fit("pose4", c, m + 1.45f, 3f, 2.6f); ui.words("빙하 ${f.run.stage}  ·  ${commas(f.run.score)}점", c, m - .4f, .42f, Ink.TEAL)
        ui.button("이어 하기", "이어 하기", c, m - 1.75f, 6.2f, 1.7f, small = if (host.trade.free) "빙하를 밀어 올리고 발구르기를 채워요" else if (host.trade.ready) "광고 보고 빙하를 밀어 올려요" else "지금은 광고가 없어요", on = host.trade.free || host.trade.ready) { reward { revived = true; f.run.revive(); f.calm(); show(Over.NONE); jot(); ears.sound("ready") } }
        ui.link("끝내기", "끝내기", c, m - 3.3f, .46f, Ink.DARK) { finish() }
    }

    private fun result(dt: Float) {
        ui.cover(.6f); val r = field!!.run; val c = ui.w / 2; val m = ui.h / 2 - .4f; ui.panel(c, m + .45f, 8.4f, 13.4f); if (opened > 1.9f) tasks.turn()
        ui.title("빙하 ${r.stage}", c, m + 6.2f, .6f, Ink.TEAL); val t = Interpolation.pow3Out.apply(min(1f, opened / .9f))
        ui.title(commas((r.score * t).toInt()), c, m + 5.1f, 1.3f, Ink.DARK, within = 7.2f)
        if (beat) { kit.draw(kit.rough, c, m + 4.05f, 3f, .85f, 0f, Ink.ORANGE); ui.title("새 기록", c, m + 4.05f, .44f) } else ui.words("최고 ${commas(save.best)}", c, m + 4.05f, .38f, Ink.TEAL)
        ui.words("가장 큰 낙하 ${r.bestDrop}칸  ·  깬 얼음 ${commas(r.broken)}", c, m + 3.3f, .36f, Ink.TEAL, within = 7f)
        tasks.rows(c, m + 2.35f, 6.9f, .84f, dt)
        val all = r.fish * (if (doubled) 2 else 1); shownFish += (all - shownFish) * min(1f, dt * 6f); ui.fit("item3", c - 1.1f, m - .5f, 1.2f, .8f); ui.title("+${(shownFish + .5f).toInt()}", c - .2f, m - .5f, .66f, Ink.ORANGE, Align.left)
        if (!doubled && r.fish > 0) ui.button("두 배로 받기", "두 배로 받기", c, m - 1.65f, 5.6f, 1.15f, Ink.TEAL, small = if (host.trade.free) "광고 없이" else if (host.trade.ready) "광고 보기" else "지금은 광고가 없어요", on = host.trade.free || host.trade.ready) { reward { doubled = true; save.earn(r.fish); keep(); ears.sound("buy") } }
        ui.button("다시 하기", "다시 하기", c, m - 3.2f, 6.4f, 1.5f) { between { start() } }
        ui.button("기지", "기지", c - 1.65f, m - 4.75f, 3.1f, 1.15f, Ink.DARK) { between { field?.dispose(); field = null; go(Place.TITLE); show(Over.CAMP) } }
        ui.button("처음으로", "처음으로", c + 1.65f, m - 4.75f, 3.1f, 1.15f, Ink.DARK) { home() }
    }

    /** A page over the title: its name, and a way out. */
    private fun page(name: String): Float { ui.cover(1f); cover("back", .55f); val y = ui.high - .95f; ui.title(name, ui.w / 2, y, .8f); ui.round("돌아가기", .95f, y, .55f, { back() }) { x, y0, r -> kit.line(x + r * .22f, y0 + r * .42f, x - r * .24f, y0, r * .2f, Ink.SNOW); kit.line(x - r * .24f, y0, x + r * .22f, y0 - r * .42f, r * .2f, Ink.SNOW) }; return y }
    private fun purse(y: Float) { ui.fit("item3", ui.w - 2.2f, y, 1f, .7f); ui.title(commas(save.fish), ui.w - 1.6f, y, .5f, Ink.APRICOT, Align.left, within = 1.45f) }

    /** What there is to try, and how much of it is done. */
    private fun trying() {
        val top = page("과제"); purse(top); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f); val tall = min(3.2f, (top - ui.low - 4.6f) / Goals.OPEN)
        if (goals.all) { ui.panel(c, top - 3.4f, w, 3.4f); ui.title("과제를 모두 끝냈어요", c, top - 3.4f, .62f, Ink.DARK, within = w - 1f) }
        for (i in 0 until Goals.OPEN) {
            val g = goals[i] ?: continue; val y = top - 1.2f - tall * (i + .5f); val x = c - w / 2 + .75f; val far = max(0, goals.far(i)); val long = w - 4.2f; ui.panel(c, y, w, tall - .22f)
            ui.title(Words.goal(g), x, y + tall * .2f, .45f, Ink.DARK, Align.left, within = long); kit.box(x, y - tall * .06f, long, .16f, Ink.SEA, .45f); if (far > 0) kit.box(x, y - tall * .06f, long * far / g.need, .16f, Ink.TEAL)
            if (g.need > 1) ui.words("${commas(far)} / ${commas(g.need)}", x, y - tall * .22f, .33f, Ink.TEAL, Align.left)
            ui.fit("item3", c + w / 2 - 2.35f, y + tall * .2f, .62f, .62f); ui.title("+${g.pay}", c + w / 2 - 1.95f, y + tall * .2f, .44f, Ink.ORANGE, Align.left)
            ui.button("넘기기 ${i + 1}", "넘기기", c + w / 2 - 1.75f, y - tall * .17f, 2.4f, .95f, Ink.TEAL, small = gift("보상 없이", "광고 보기"), on = gifts) { reward { goals.skip(i); keep(); ears.sound("plus") } }
        }
        val y = top - 1.2f - tall * Goals.OPEN - .9f; val each = Goal.entries.size; val cols = 10; ui.words("끝낸 과제 ${goals.finished} / $each", c, y, .42f, Ink.SNOW)
        for (i in 0 until each) kit.draw(kit.disc, c + (i % cols - (cols - 1) / 2f) * .74f, y - .95f - (i / cols) * .74f, .5f, .5f, 0f, if (i < goals.finished) Ink.APRICOT else Ink.SEA, if (i < goals.finished) 1f else .4f)
    }
    private fun camp() {
        val top = page("기지"); purse(top); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f); val tall = min(2.75f, (top - ui.low - 1.2f) / Gear.entries.size)
        for ((n, g) in Gear.entries.withIndex()) {
            val y = top - 1.1f - tall * (n + .5f); val l = save[g]; ui.panel(c, y, w, tall - .22f); ui.fit(Words.picture(g), c - w / 2 + 1.15f, y, 1.6f, tall - .8f)
            val x = c - w / 2 + 2.15f; ui.title(Words.name(g), x, y + tall * .24f, .5f, Ink.DARK, Align.left); ui.words(if (l == 0) Words.effect(g, 1) else Words.effect(g, l), x, y - .02f, .37f, if (l == 0) Ink.SEA else Ink.TEAL, Align.left, within = w - 4.6f)
            for (i in 0 until g.most) kit.draw(kit.disc, x + .1f + i * .3f, y - tall * .25f, .2f, .2f, 0f, if (i < l) Ink.ORANGE else Ink.SEA, if (i < l) 1f else .5f)
            if (l < g.most) ui.button("사기 ${Words.name(g)}", "${g.cost(l)}", c + w / 2 - 1.2f, y, 2f, 1.15f, if (save.fish >= g.cost(l)) Ink.ORANGE else Ink.SEA, icon = "item3") { if (save.buy(g)) { ears.sound("buy"); keep() } else ears.sound("no") } else ui.title("다 갖춤", c + w / 2 - 1.2f, y, .4f, Ink.TEAL)
        }
    }
    private val shade = Color(.05f, .16f, .19f, 1f)
    private fun museum() {
        val top = page("전시관"); val c = ui.w / 2; val cols = if (ui.w > 13f) 6 else 3; val rows = (FINDS + cols - 1) / cols; val w = (ui.w - .5f) / cols; val h = min(2.75f, (top - ui.low - 2.6f) / rows)
        ui.words("${save.found} / $FINDS", ui.w - 1.1f, top, .42f, Ink.APRICOT)
        for (i in 0 until FINDS) {
            val x = .25f + w * (i % cols + .5f); val y = top - 1.1f - h * (i / cols + .5f); val have = save.finds[i] > 0; ui.spot("유물 ${i + 1}", x - w / 2, y - h / 2, w, h) { looked = i }
            ui.panel(x, y, w - .16f, h - .16f, if (looked == i) Ink.APRICOT else if (have) Ink.PALE else Ink.TEAL); ui.fit("find$i", x, y, w * .76f, h * .68f, if (have) Color.WHITE else shade, if (have) 1f else .55f)
        }
        val y = ui.low + .95f; if (looked >= 0) { val n = save.finds[looked]; ui.title(if (n > 0) Words.finds[looked] else "아직 얼음 속에 있어요", c, y + .3f, .58f, within = ui.w - 1f); if (n > 0) ui.words("${n}번 찾음", c, y - .4f, .36f, Ink.SEA) } else ui.words("유물을 누르면 이름이 보여요", c, y, .36f, Ink.SEA)
    }
    private fun settings() {
        val top = page("설정"); val c = ui.w / 2; ui.panel(c, top - 2.3f, 8.6f, 2.2f); toggles(c, top - 2.3f)
        ui.panel(c, top - 6.1f, 8.6f, 4.6f); ui.title("광고 없애기", c, top - 4.55f, .6f, Ink.DARK); ui.words("한 번 사면 광고가 나오지 않고, 이어 하기와", c, top - 5.2f, .37f, Ink.TEAL, within = 7.8f); ui.words("다시 뽑기를 광고 없이 바로 쓸 수 있어요", c, top - 5.7f, .37f, Ink.TEAL)
        if (host.trade.free) ui.title("광고가 없는 상태예요", c, top - 6.75f, .5f, Ink.ORANGE) else ui.button("광고 없애기", host.trade.offer, c, top - 6.75f, 6.4f, 1.2f, if (host.trade.open) Ink.ORANGE else Ink.SEA, on = host.trade.open) { host.trade.buy() }
        ui.link("구매 복원", "구매 복원", c, top - 7.9f, .38f, Ink.TEAL) { host.trade.restore() }
        ui.button("개인정보처리방침", "개인정보처리방침", c, top - 9.6f, 6.4f, 1.15f, Ink.TEAL) { host.open("https://jeiel85.github.io/eoreum/privacy.html") }
        ui.button("기록 지우기", "기록 지우기", c, top - 11f, 6.4f, 1.15f, Ink.DARK) { show(Over.WIPE) }
        ui.words("얼음 깨기 ${host.version}", c, top - 12.2f, .34f, Ink.SEA)
    }
    private fun wipe() {
        ui.cover(1f); val c = ui.w / 2; val m = ui.h / 2; cover("back", .55f); ui.panel(c, m, 8f, 6.4f); ui.title("기록을 지울까요?", c, m + 2.1f, .66f, Ink.DARK); ui.words("점수, 물고기, 과제, 기지, 전시관이 모두 처음으로 돌아가요", c, m + 1.2f, .36f, Ink.TEAL, within = 7.2f)
        ui.button("지우기", "지우기", c, m - .1f, 5.6f, 1.25f) { save.wipe(); goals.wipe(); tasks.hush(); field?.dispose(); field = null; keep(); jot(); show(Over.SETTINGS) }; ui.button("그만두기", "그만두기", c, m - 1.7f, 5.6f, 1.25f, Ink.TEAL) { show(Over.SETTINGS) }
    }
    private fun how() {
        val top = page("놀이 방법"); val c = ui.w / 2; val rows = listOf(
            Triple("pose1", "끌어서 겨누고 놓기", listOf("벽에 튕겨 얼음 뒤쪽을 노릴 수 있어요", "아래로 끌어 내리면 던지지 않아요")),
            Triple("card6", "목을 끊기", listOf("하얗게 금 간 곳이 약한 목이에요", "끊으면 아래 달린 얼음이 통째로 떨어져요")),
            Triple("card8", "발구르기", listOf("얼음을 떨어뜨리면 오른쪽 아래가 차요", "가득 차면 눌러서 목을 한꺼번에 끊어요")),
            Triple("find0", "유물 꺼내기", listOf("맨 위 얼음 속 유물이 떨어지면 다음 빙하로 가요", "빙하가 주황 점선을 넘으면 끝나요")))
        val h = min(3.6f, (top - ui.low - 1.3f) / rows.size)
        for ((n, r) in rows.withIndex()) { val y = top - 1.1f - h * (n + .5f); ui.panel(c, y, min(9.4f, ui.w - .5f), h - .24f); val x = c - min(9.4f, ui.w - .5f) / 2; ui.fit(r.first, x + 1.45f, y, 2.1f, h - .9f); ui.title(r.second, x + 2.75f, y + h * .2f, .52f, Ink.DARK, Align.left); r.third.forEachIndexed { k, s -> ui.words(s, x + 2.75f, y - h * .04f - k * .56f, .36f, Ink.TEAL, Align.left, within = 6.35f) } }
    }
    private fun credits() {
        val top = page("만든 이들"); val c = ui.w / 2; ui.panel(c, top - 6.1f, min(9.2f, ui.w - .5f), 9.8f); var y = top - 2f
        for ((a, b) in listOf("만든 곳" to listOf("EL Studio"), "그림" to listOf("이미지 생성 도구로 그리고 손질함"), "소리와 음악" to listOf("게임을 위해 직접 합성함"), "글꼴" to listOf("Black Han Sans, Pretendard (SIL OFL 1.1)"), "만드는 데 쓴 것" to listOf("libGDX (Apache 2.0)", "Google Mobile Ads, Google Play Billing"))) { ui.title(a, c, y, .46f, Ink.DARK); y -= .62f; for (s in b) { ui.words(s, c, y, .34f, Ink.TEAL, within = 8.4f); y -= .52f }; y -= .5f }
    }
    override fun dispose() { field?.dispose(); painter.dispose(); ears.dispose(); kit.dispose() }
}
