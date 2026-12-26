package com.jeiel85.eoreum.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel85.eoreum.R
import com.jeiel85.eoreum.core.*
import com.jeiel85.eoreum.shop.Ads
import com.jeiel85.eoreum.shop.NoAds
import kotlin.math.ceil

private const val RULES = "널빤지로 눈덩이를 쳐올려 얼음을 깨는 놀이예요. 화면을 좌우로 끌면 펭귄이 따라와요. 눈덩이가 널빤지에 놓여 있을 때 손을 떼면 쳐올려요.\n\n" +
    "널빤지 가운데에 맞으면 곧게, 끝에 맞을수록 옆으로 비스듬히 올라가요.\n\n" +
    "짙은 얼음은 두 번 맞혀야 깨져요. 물고기가 든 얼음을 깨면 물고기가 떨어지고, 널빤지로 받으면 50점이에요.\n\n" +
    "얼음 하나에 10점, 한 판을 다 깨면 100점이에요. 판이 넘어갈 때마다 눈덩이가 조금 빨라지고, 떨어뜨린 눈덩이 하나를 돌려받아요.\n\n" +
    "눈덩이 세 개를 다 떨어뜨리면 끝나요."
/** How long each of the three numbers counted before a snowball moves again stands, in seconds. */
private const val COUNT = .55f
/** How long after a sheet's last block the next sheet comes, and how long after the last snowball the end panel, in seconds. */
private const val NEXT = .9f
private const val END = 1f

/**
 * The rink, where the game is played: the snowballs left and the score on top, and the field, where a touch anywhere moves the plank under the finger and letting go sends a resting snowball off.
 * `ads` is told when a game is over and asked before the next one starts; `feel` gives a little shake in the hand; `leave`, if given, goes back to the title screen (a game that is not over is kept:
 * `onRun` is told which game is being played). `awake` is whether it is in front. `seed` (if not 0) is the game to begin with; `at` a game to go on with.
 * `open`, `counting`, `word`, `record` and `frozen` are for drawing it as a picture: a panel that is open ("pause", "rules" or none), the number being counted, the sheet's number showing, whether the game beat the best,
 * and nothing moving by itself. A snowball on its way that was stopped (the pause, another app, the title) waits for three numbers to be counted before it moves again.
 * `tell`, if given, is told what happens as it happens (see MainActivity.tell): "field 0 213 4110 1080" (the field's left and top on the screen, thousandths of a pixel to its measure, the screen's width),
 * "sent 432" (a snowball sent off, the plank's place in tenths), "broke 23 10" (blocks left, score), "fish out", "fish got 60" (score), "fish lost", "dropped 2" (snowballs left),
 * "cleared 1 340" (the sheet's number, score), "sheet 2" (the next sheet laid), "over 230 0 1" (score, sheets cleared, fish caught), "held", "resumed", "go" (counted, and moving again), "again", "leave".
 */
@Composable
fun Rink(best: Best, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, awake: Boolean = true, seed: Int = 0, open: String = "", at: Game? = null,
         counting: Int = 0, word: Boolean = false, record: Boolean = false, frozen: Boolean = false, ads: Ads = NoAds, feel: (Shake) -> Unit = {}, leave: (() -> Unit)? = null,
         onRun: (Game) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var game by remember { mutableStateOf(at ?: Game(if (seed != 0) seed else (System.nanoTime() % 100000).toInt() + 1)) }
    var beat by remember { mutableIntStateOf(0) }
    // What moves, read only where things are drawn: the time in seconds. Where the finger wants the plank; the bits of broken ice; when the sheet's number was shown, a sheet cleared, the game ended.
    var clock by remember { mutableFloatStateOf(10f) }
    val want = remember { floatArrayOf(Float.NaN) }
    val shards = remember { ArrayList<Shard>() }
    val marks = remember { floatArrayOf(if (word) 10f else -9f, -9f, -9f) }
    // What is left of the counting before a snowball moves again, in seconds, and the number that shows. (A game left on its way and come back to begins with it.)
    val ready = remember { floatArrayOf(if (at != null && !at.resting && !at.over) 3 * COUNT else 0f) }
    var count by remember { mutableIntStateOf(if (ready[0] > 0f && !frozen) 3 else counting) }
    var shown by remember { mutableStateOf(game.over) }
    var fresh by remember { mutableStateOf(record) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    val art = Art(ImageBitmap.imageResource(R.drawable.penguin), ImageBitmap.imageResource(R.drawable.snowball), ImageBitmap.imageResource(R.drawable.fish))
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current

    // (The game is not something Compose watches: whatever changes what is shown as words counts `beat` up, and it is read here, after it.)
    val g = beat.let { game }
    val over = g.over
    // (What is said of it is taken out here, as numbers: a description that only held the game itself would be taken for unchanged, and what is read out would stay as it was.)
    val icy = g.left; val balls = g.balls; val score = g.score
    val number = remember(measurer, density, g.sheet) { measurer.measure("얼음 ${g.sheet + 1}", TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold)) }
    val still = sheet != "" || !awake || frozen || (over && shown)

    LaunchedEffect(game) { onRun(game) }
    /** Held: nothing moves until the player says to go on. */
    fun hold() { if (!game.over && sheet == "") { sheet = "pause"; tell?.invoke("held") } }
    /** Gone on with: a snowball on its way waits for the counting. */
    fun resume() { sheet = ""; if (!game.resting && !game.over) { ready[0] = 3 * COUNT; count = 3 }; tell?.invoke("resumed") }
    // (Put aside, only a snowball on its way is worth holding.)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (!game.resting) hold() }
    LaunchedEffect(awake) { if (!awake && !game.resting) hold() }

    LaunchedEffect(still, game) {
        if (still) return@LaunchedEffect
        var last = 0L; var owed = 0f
        while (true) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f); last = now
            clock += passed
            val q = game
            if (q.over) { if (!shown && clock - marks[2] >= END) shown = true; continue }
            if (ready[0] > 0f) {
                // (The plank already goes with the finger while it is counted.)
                ready[0] -= passed; q.move(want[0]); val n = ceil(ready[0] / COUNT).toInt().coerceAtLeast(0)
                if (n != count) { count = n; if (n > 0) sound.wall() else tell?.invoke("go") }
                continue
            }
            owed += passed * TICKS; var did = 0
            while (owed >= 1f) {
                owed -= 1f; val d = q.tick(want[0]); did = did or d
                // (Told tick by tick: two blocks can break within one frame.)
                if (tell != null && d != 0) { if (d and BROKE != 0) tell("broke ${q.left} ${q.score}"); if (d and FISH_OUT != 0) tell("fish out"); if (d and FISH_GOT != 0) tell("fish got ${q.score}"); if (d and FISH_LOST != 0) tell("fish lost") }
                if (d and (BROKE or CRACKED) != 0) { val i = q.struck; for (k in 0 until if (d and BROKE != 0) 7 else 3) shards += Shard((i % COLS + .2f + .6f * chance(i * 7 + k, 1)) * BLOCK_W, ICE_TOP + (i / COLS + .5f) * BLOCK_H, (chance(i * 7 + k, 2) - .5f) * 50f, -8f - chance(i * 7 + k, 3) * 30f, clock) }
            }
            if (shards.isNotEmpty()) shards.removeAll { clock - it.born > .5f }
            if (did != 0) {
                if (did and PLANKED != 0) sound.plank()
                if (did and WALL != 0) sound.wall()
                if (did and BROKE != 0) sound.broke() else if (did and CRACKED != 0) sound.crack()
                if (did and FISH_GOT != 0) { sound.fish(); feel(Shake.Good) } else if (did and (BROKE or CRACKED) != 0) feel(Shake.Tick)
                if (did and CLEARED != 0) { marks[1] = clock; sound.cleared(); feel(Shake.Good); tell?.invoke("cleared ${q.sheet + 1} ${q.score}") }
                if (did and OVER != 0) { marks[2] = clock; sound.end(); feel(Shake.Bad); fresh = best.note(q.score, q.sheet); save(); ads.finished(); tell?.invoke("over ${q.score} ${q.sheet} ${q.caught}") }
                else if (did and DROPPED != 0) { sound.dropped(); feel(Shake.Bad); tell?.invoke("dropped ${q.balls}") }
                if (did and (BROKE or FISH_GOT or DROPPED or CLEARED or OVER) != 0) beat++
            }
            // A sheet cleared: once its fish have come down, the next one.
            if (q.cleared && q.fish.isEmpty() && clock - marks[1] >= NEXT) { q.next(); marks[0] = clock; tell?.invoke("sheet ${q.sheet + 1}"); beat++ }
        }
    }

    /** The finger let go: a resting snowball is sent off. */
    val let by rememberUpdatedState {
        val q = game
        if (sheet == "" && q.resting && !q.over && !q.cleared) { q.move(want[0]); q.send(); sound.plank(); tell?.invoke("sent ${(q.plank * 10).toInt()}"); beat++ }
    }
    fun again() { game = Game((System.nanoTime() % 100000).toInt() + 1); want[0] = Float.NaN; shards.clear(); marks[0] = -9f; shown = false; fresh = false; ready[0] = 0f; count = 0; tell?.invoke("again"); beat++ }

    // (Back stops the game rather than leaving it: at the screen's edge a drag is easily taken for it. From the end panel it goes to the title.)
    BackHandler(sheet != "" || leave != null) { when { sheet == "rules" -> sheet = "pause"; sheet == "pause" -> resume(); over && shown -> { tell?.invoke("leave"); leave?.invoke() }; else -> hold() } }

    Box(Modifier.fillMaxSize()) {
        val top = with(density) { WindowInsets.safeDrawing.getTop(this) + 60.dp.toPx() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toFloat() }
        val edges by rememberUpdatedState(floatArrayOf(top, foot))
        // (While a panel is up, a touch beside the panel moves nothing: the plank would jump there when the game goes on.)
        val live by rememberUpdatedState(sheet == "" && !over)
        Canvas(
            Modifier.fillMaxSize()
                // (The plank is dragged to the very sides: the lower part of the screen is kept from the system's edge gestures, as far as the system allows.)
                .systemGestureExclusion { c -> with(density) { Rect(0f, c.size.height - foot - 200.dp.toPx(), c.size.width.toFloat(), c.size.height - foot) } }
                .then(if (tell == null) Modifier else Modifier.onGloballyPositioned { c -> c.boundsInWindow().let { b -> Lay(b.size, top, b.height - foot).let { tell("field ${(b.left + it.left).toInt()} ${(b.top + it.upper).toInt()} ${(it.u * 1000).toInt()} ${b.width.toInt()}") } } })
                .semantics { contentDescription = "얼음판. 남은 얼음 ${icy}개" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        fun across(px: Float) = Lay(Size(size.width.toFloat(), size.height.toFloat()), edges[0], size.height - edges[1]).let { (px - it.left) / it.u }
                        val down = awaitFirstDown(); if (live) want[0] = across(down.position.x); var lifted = false
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            // (A touch that is taken away, by the system or another gesture, comes as lifted and already used: it is not a letting go.)
                            if (!c.pressed) { lifted = !c.isConsumed; if (lifted && live) want[0] = across(c.position.x); break }
                            if (live) want[0] = across(c.position.x); c.consume()
                        }
                        if (lifted) let()
                    }
                },
        ) { rink(art, game, shards, Look(clock, marks[0]), number, top, size.height - foot) }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val narrow = maxWidth < 380.dp
            Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("눈덩이 $balls", Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x33FFFFFF)).padding(horizontal = 10.dp, vertical = 6.dp).semantics { contentDescription = "남은 눈덩이 ${balls}개" }, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SNOW, maxLines = 1, softWrap = false)
                Text("${score}점", Modifier.padding(start = 10.dp).semantics { contentDescription = "점수 $score" }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = SNOW, maxLines = 1, softWrap = false)
                Text(if (narrow) "" else "얼음 ${g.sheet + 1}", Modifier.weight(1f).padding(horizontal = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SNOW.copy(alpha = .8f), maxLines = 1, softWrap = false, textAlign = TextAlign.End)
                Round(Icons.Outlined.Pause, "잠깐 멈춤") { hold() }
            }
            if (!over && g.resting && g.score == 0 && best.games == 0 && sheet == "") Text(
                "좌우로 끌어 자리를 잡고, 손을 떼면 쳐올려요",
                Modifier.align(Alignment.Center).padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)).background(PANEL.copy(alpha = .95f)).padding(horizontal = 16.dp, vertical = 9.dp),
                fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center,
            )
            if (count > 0 && sheet == "" && !over) Text("$count", Modifier.align(Alignment.Center), fontSize = 96.sp, fontWeight = FontWeight.Black, color = SNOW, style = TextStyle(shadow = Shadow(NIGHT, Offset(0f, 4f), 16f)))
        }

        if (over && shown && sheet == "") Panel("${g.score}점", null) {
            Text("다 깬 얼음 판 ${g.sheet} · 받은 물고기 ${g.caught}", fontSize = 15.sp, color = INK)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("최고 ${best.most}점", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (fresh) Text("새 기록", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(RED).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            // (Between two games is where a full-screen ad may come, now and then.)
            Button({ ads.between { again() } }, Modifier.padding(top = 16.dp).heightIn(min = 52.dp).widthIn(min = 180.dp)) { Text("다시 하기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            if (leave != null) TextButton({ ads.between { tell?.invoke("leave"); leave() } }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "pause") Panel("잠깐 멈춤", { resume() }) {
            Button({ resume() }, Modifier.heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("계속하기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton({ sheet = "rules" }, Modifier.padding(top = 8.dp).heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("놀이 방법", fontSize = 16.sp, color = INK) }
            Row(
                Modifier.padding(top = 4.dp).width(200.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) { Text("소리", fontSize = 16.sp, color = INK); Switch(soundOn, null) }
            if (leave != null) TextButton({ sheet = ""; tell?.invoke("leave"); leave() }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "rules") Panel("놀이 방법", { sheet = "pause" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "pause" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, says: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(48.dp)) { Icon(icon, says, tint = SNOW) }

/** A panel over the rink. A touch beside it closes it, if it can be closed; one that cannot be closed leaves what shows beside it to be touched. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x990D1830)).then(if (close != null) Modifier.pointerInput(close) { detectTapGestures { close() } } else Modifier).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(24.dp)).background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
        content()
    }
}
