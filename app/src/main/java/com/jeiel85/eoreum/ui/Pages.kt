package com.jeiel85.eoreum.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.eoreum.R
import com.jeiel85.eoreum.shop.Offer
import com.jeiel85.eoreum.shop.Shop
import com.jeiel85.eoreum.shop.Why
import kotlinx.coroutines.launch

private const val POLICY = "https://jeiel85.github.io/eoreum/privacy.html"
private val FAINT = Color(0xFF52687F)
private val LINE = Color(0xFFDCEAF5)
private val PALE = Color(0xFFB9D6EE)

/** A page over the title: the night goes on under it, with a bar with the way back and the page's name. What it holds scrolls, unless it lays itself out (`own`). */
@Composable
private fun Page(name: String, close: () -> Unit, own: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Column(
    // (A touch on the page goes no further: the title's menu is under it.)
    Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(NIGHT, DEEP))).pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding().semantics { paneTitle = name },
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        IconButton(close, Modifier.align(Alignment.CenterStart).size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = SNOW) }
        Text(name, Modifier.semantics { heading() }, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = SNOW)
    }
    if (own) content()
    else Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), content = content)
    }
}

/** A plate of ice of a page, and the words over it. */
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PANEL).padding(horizontal = 16.dp, vertical = 6.dp), content = content)
@Composable
private fun Head(text: String) = Text(text, Modifier.padding(start = 4.dp, top = 20.dp, bottom = 7.dp).semantics { heading() }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PALE)

// ---------------------------------------------------------------- how to play

/** One leaf of how to play: a picture of the rink, drawn in tenths of its side, and what it shows. */
private class Leaf(val name: String, val text: String, val picture: DrawScope.(Art) -> Unit)

private fun DrawScope.penguin(art: Art, x: Float, top: Float, wide: Float, faint: Float = 1f) = picture(art.penguin, x - wide / 2, top, wide, wide * art.penguin.height / art.penguin.width, faint)
private fun DrawScope.snowball(art: Art, x: Float, y: Float, r: Float, faint: Float = 1f) = picture(art.ball, x - r, y - r, 2 * r, 2 * r, faint)
private fun DrawScope.way(from: Offset, to: Offset, color: Color, u: Float) = drawLine(color, from, to, u * .12f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(u * .3f, u * .3f)))
/** An arrow with its point at `to`. */
private fun DrawScope.arrow(from: Offset, to: Offset, color: Color, u: Float) {
    val d = (to - from) / (to - from).getDistance(); val side = Offset(-d.y, d.x)
    drawLine(color, from, to, u * .16f, StrokeCap.Round); for (s in listOf(-1f, 1f)) drawLine(color, to, to - d * (u * .4f) + side * (s * u * .34f), u * .16f, StrokeCap.Round)
}
/** The snow along the foot of a picture. */
private fun DrawScope.floor(u: Float) = drawRect(SNOW, Offset(0f, u * 9.3f), Size(size.width, u * .8f))

private val LEAVES = listOf(
    Leaf("끌어서 옮기고, 떼어서 쳐올려요", "화면을 좌우로 끌면 펭귄이 따라와요. 눈덩이가 널빤지에 놓여 있을 때 손을 떼면 위로 날아가요.") { art ->
        val u = size.width / 10; floor(u); penguin(art, u * 5, u * 5.6f, u * 3.6f)
        arrow(Offset(u * 2.6f, u * 7.6f), Offset(u * 1.1f, u * 7.6f), SNOW, u); arrow(Offset(u * 7.4f, u * 7.6f), Offset(u * 8.9f, u * 7.6f), SNOW, u)
        way(Offset(u * 5, u * 4.6f), Offset(u * 5.9f, u * 1.6f), SNOW, u); snowball(art, u * 6f, u * 1.2f, u * .5f)
    },
    Leaf("맞은 자리에 따라 방향이 달라져요", "널빤지 가운데에 맞으면 곧게, 끝에 맞을수록 옆으로 비스듬히 올라가요.") { art ->
        val u = size.width / 10; floor(u); penguin(art, u * 5, u * 5.6f, u * 5f)
        way(Offset(u * 5, u * 5.3f), Offset(u * 5, u * 1.9f), SNOW, u); snowball(art, u * 5, u * 1.4f, u * .5f)
        way(Offset(u * 3.2f, u * 5.3f), Offset(u * 1.5f, u * 3.1f), SNOW, u); snowball(art, u * 1.2f, u * 2.7f, u * .5f)
        way(Offset(u * 6.8f, u * 5.3f), Offset(u * 8.5f, u * 3.1f), SNOW, u); snowball(art, u * 8.8f, u * 2.7f, u * .5f)
    },
    Leaf("짙은 얼음은 두 번", "옅은 얼음은 한 번에 깨지고, 짙은 얼음은 한 번 맞으면 금이 가고 두 번째에 깨져요. 하나에 10점이에요.") { art ->
        val u = size.width / 10; val s = Size(u * 3.6f, u * 1.9f)
        block(Offset(u * 3.2f, u * 1.2f), s, u * .32f, false); block(Offset(u * 1f, u * 5.6f), s, u * .32f, true); block(Offset(u * 5.6f, u * 5.6f), s, u * .32f, true, cracked = true)
        snowball(art, u * 5f, u * 4.1f, u * .5f); arrow(Offset(u * 4.75f, u * 6.6f), Offset(u * 5.35f, u * 6.6f), SNOW, u)
    },
    Leaf("물고기를 받으면 50점", "물고기가 든 얼음을 깨면 물고기가 떨어져요. 널빤지로 받아요.") { art ->
        val u = size.width / 10; floor(u); penguin(art, u * 5, u * 6f, u * 3.4f); block(Offset(u * .9f, u * .8f), Size(u * 3.8f, u * 2f), u * .34f, false, fish = art.fish)
        val w = u * 2.1f; val h = w * art.fish.height / art.fish.width; rotate(80f, Offset(u * 5.6f, u * 4.2f)) { picture(art.fish, u * 5.6f - w / 2, u * 4.2f - h / 2, w, h) }
        arrow(Offset(u * 7.2f, u * 3f), Offset(u * 7.2f, u * 5f), SNOW, u)
    },
    Leaf("눈덩이는 세 개", "떨어뜨리면 하나씩 줄고, 셋을 다 떨어뜨리면 끝나요. 한 판을 다 깨면 100점을 받고 눈덩이 하나를 돌려받아요. 다음 판은 눈덩이가 조금 더 빨라요.") { art ->
        val u = size.width / 10; floor(u); for (i in 0..2) snowball(art, u * (2.4f + 2.6f * i), u * 2.6f, u * 1f, if (i == 2) .28f else 1f)
        penguin(art, u * 3.4f, u * 5.6f, u * 3.4f); way(Offset(u * 7.4f, u * 4.6f), Offset(u * 7.4f, u * 8.4f), SNOW, u); snowball(art, u * 7.4f, u * 8.7f, u * .5f)
    },
)

/** How to play, a leaf at a time, turned over with a finger or with the buttons under it. */
@Composable
fun How(at: Int = 0, close: () -> Unit) = Page("놀이 방법", close, own = true) {
    val art = Art(ImageBitmap.imageResource(R.drawable.penguin), ImageBitmap.imageResource(R.drawable.snowball), ImageBitmap.imageResource(R.drawable.fish))
    val leaves = rememberPagerState(at) { LEAVES.size }; val scope = rememberCoroutineScope()
    HorizontalPager(leaves, Modifier.fillMaxWidth().weight(1f)) { n ->
        val leaf = LEAVES[n]
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            val side = minOf(maxWidth, maxHeight * .56f, 360.dp)
            val picture: @Composable (Modifier) -> Unit = { Canvas(it.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0C1E3E), Color(0xFF245A94))))) { leaf.picture(this, art) } }
            val words: @Composable () -> Unit = {
                Text(leaf.name, Modifier.semantics { heading() }, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, color = SNOW, textAlign = TextAlign.Center)
                Text(leaf.text, Modifier.padding(top = 10.dp).widthIn(max = 420.dp), fontSize = 16.sp, lineHeight = 24.sp, color = SNOW, textAlign = TextAlign.Center)
            }
            if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.fillMaxHeight().padding(vertical = 4.dp)); Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { words() }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                picture(Modifier.width(side)); Spacer(Modifier.height(20.dp)); words()
            }
        }
    }
    Row(Modifier.fillMaxWidth().widthIn(max = 480.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val now = leaves.currentPage; val last = now == LEAVES.lastIndex
        TextButton({ scope.launch { leaves.animateScrollToPage(now - 1) } }, Modifier.heightIn(min = 48.dp).widthIn(min = 76.dp), enabled = now > 0) { Text(if (now > 0) "이전" else "", fontSize = 16.sp, color = SNOW) }
        Row(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${LEAVES.size}쪽 가운데 ${now + 1}쪽" }, horizontalArrangement = Arrangement.Center) {
            for (i in LEAVES.indices) Box(Modifier.padding(horizontal = 4.dp).size(9.dp).clip(CircleShape).background(if (i == now) SNOW else SNOW.copy(alpha = .3f)))
        }
        TextButton({ if (last) close() else scope.launch { leaves.animateScrollToPage(now + 1) } }, Modifier.heightIn(min = 48.dp).widthIn(min = 76.dp)) { Text(if (last) "닫기" else "다음", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SNOW) }
    }
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, taking the ads away for good (`buy` opens Play's sheet), and the best so far, which can be wiped (`wipe`).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, best: Record, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (best.games > 0) Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) { Count("최고 점수", "${best.most}점"); Count("다 깬 얼음 판", "${best.sheets}개"); Count("놀이 횟수", "${best.games}번") }
        else Text("아직 기록이 없어요", Modifier.padding(top = 14.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = best.games > 0) { Text("기록 지우기", fontSize = 15.sp, color = if (best.games > 0) RED else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = BLUE); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LINE).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp)) { Text("구매 복원", fontSize = 15.sp, color = INK) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = PALE, textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("최고 점수와 놀이 횟수가 지워져요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = RED) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = PANEL,
    )
}

/** A number of the record over what it counts. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 22.sp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1); Text(what, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = FAINT, textAlign = TextAlign.Center)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = SNOW) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = SNOW, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Name(56.dp, null, true)
        Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = PALE)
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = PALE, textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}
