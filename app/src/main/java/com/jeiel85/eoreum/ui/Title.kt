package com.jeiel85.eoreum.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.eoreum.R
import com.jeiel85.eoreum.shop.Ads
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The title screen: the polar night, the game's name on four blocks of ice, one of which a snowball cracks as the screen comes up, the best so far, and the menu, which is slabs of ice one on another.
 * `going` is whether a game was left unfinished: then it can be gone on with (`resume`), or a new one begun (`start`). `show` opens a page ("how", "settings", "credits").
 * The band of ads, if there are ads, lies at the foot. `frozen` draws everything where it comes to rest, for a picture.
 */
@Composable
fun Title(best: Record, going: Boolean, sound: Sounds, ads: Ads, frozen: Boolean = false, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit) {
    val picture = ImageBitmap.imageResource(R.drawable.title)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        // (On its side there is room for a strip of the picture only: the lights and the sea, with nobody behind the menu.)
        if (wide) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -.6f))
        // Upright it stands on the foot of the screen, hardly wider than it, so that the penguin and the fish are all there; over it the sky goes on, with stars.
        else Canvas(Modifier.fillMaxSize()) {
            val s = maxOf(size.width / picture.width, minOf(size.height / picture.height, size.width * 1.1f / picture.width)); val w = picture.width * s; val h = picture.height * s; val top = size.height - h
            drawRect(SKY)
            if (top > 1f) for (k in 0 until 26) drawCircle(Color.White.copy(alpha = .35f + .5f * chance(k, 11)), (.5f + .9f * chance(k, 12)).dp.toPx(), Offset(size.width * chance(k, 13), top * chance(k, 14)))
            drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height), IntOffset(((size.width - w) / 2).roundToInt(), top.toInt()), IntSize(w.roundToInt(), h.roundToInt() + 1))
        }
        // The band of ads has the foot of the screen to itself: the name and the menu are laid out in what is left over it.
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val low = maxHeight < 600.dp; val side = if (wide) minOf(maxHeight * .32f, maxWidth * .16f) else minOf(maxWidth * .28f, maxHeight * (if (low) .13f else .15f), 124.dp)
                val name: @Composable () -> Unit = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Name(side, sound, frozen)
                        if (best.games > 0) Text(
                            "최고 ${best.most}점 · 다 깬 얼음 판 ${best.sheets}", Modifier.padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x990B1B38)).padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SNOW,
                        )
                    }
                }
                val menu: @Composable () -> Unit = {
                    val three = low || (going && maxHeight < 700.dp)
                    Column(Modifier.width(if (three) 288.dp else 236.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (going) { Slab("이어 하기", true, resume); Slab("새로 하기", false, start) } else Slab("게임 시작", true, start)
                        // (Where the screen is low the last three share a row.)
                        if (three) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Slab("놀이 방법", false, { show("how") }, Modifier.weight(1.15f), 14); Slab("설정", false, { show("settings") }, Modifier.weight(.8f), 14); Slab("만든 이들", false, { show("credits") }, Modifier.weight(1.15f), 14)
                        } else { Slab("놀이 방법", false, { show("how") }); Slab("설정", false, { show("settings") }); Slab("만든 이들", false, { show("credits") }) }
                    }
                }
                if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { name() }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { menu() }
                } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.weight(.14f)); name(); Spacer(Modifier.weight(.22f)); menu(); Spacer(Modifier.weight(if (low) .2f else .64f))
                }
            }
            ads.Banner(Modifier)
        }
    }
}

/** The sky of the picture along its top edge: it goes on over it. */
private val SKY = Color(0xFF0B1E4C)

/** Where the snowball strikes, as a part of the whole name's side, from the left and from the top: the block of the third letter, from below. */
private const val HIT_X = .25f
private const val HIT_Y = .93f

/**
 * The game's name: four blocks of ice, two on two, a letter in each. They drop into place one after the other; then a snowball flies up and cracks the third, 깨 ("break"), as it is in the game,
 * and rolls off. `side` is the side of a block.
 */
@Composable
internal fun Name(side: Dp, sound: Sounds?, frozen: Boolean) {
    val letter = with(LocalDensity.current) { (side * .56f).toSp() }; val ball = ImageBitmap.imageResource(R.drawable.snowball)
    val drops = remember { List(4) { Animatable(if (frozen) 1f else 0f) } }
    // The snowball's way: up to 1 it comes, from 1 to 2 it falls away again; past 1 the block is cracked.
    val way = remember { Animatable(if (frozen) 2f else 0f) }
    if (!frozen) LaunchedEffect(Unit) {
        for ((i, d) in drops.withIndex()) launch { delay(120L * (i xor 2)); d.animateTo(1f, spring(dampingRatio = .55f, stiffness = 260f)) }
        delay(900); way.animateTo(1f, tween(340, easing = LinearEasing)); sound?.crack(); way.animateTo(2f, tween(520, easing = LinearEasing))
    }
    Column(
        Modifier.clearAndSetSemantics { contentDescription = "얼음 깨기"; heading() }.drawWithContent {
            drawContent()
            val t = way.value; if (t <= 0f || t >= 2f) return@drawWithContent
            val hit = Offset(size.width * HIT_X, size.height * HIT_Y); val r = size.width * .085f; val far = size.width * .9f
            val at = if (t < 1f) Offset(hit.x + far * .5f * (1 - t), hit.y + r + far * (1 - t)) else (t - 1f).let { Offset(hit.x - far * .45f * it, hit.y + r + far * (1.1f * it * it - .25f * it)) }
            drawImage(ball, IntOffset.Zero, IntSize(ball.width, ball.height), IntOffset((at.x - r).toInt(), (at.y - r).toInt()), IntSize((2 * r).toInt(), (2 * r).toInt()))
            // Bits of ice from the crack.
            if (t > 1f) for (k in 0 until 9) { val a = t - 1f; val p = Offset(hit.x + (chance(k, 5) - .5f) * far * .9f * a, hit.y + far * (1.2f * a * a - (.2f + .3f * chance(k, 6)) * a)); val u = r * (.2f + .22f * chance(k, 7)); rotate(a * 420f + k * 40f, p) { drawRect(SNOW.copy(alpha = 1f - a), p - Offset(u, u), Size(2 * u, 2 * u)) } }
        },
        verticalArrangement = Arrangement.spacedBy(side * .035f),
    ) {
        for (row in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(side * .035f)) {
            for (col in 0..1) {
                val i = row * 2 + col; val lean = floatArrayOf(-1.6f, 1.2f, 1.4f, -1f)[i]
                Box(
                    Modifier.size(side).graphicsLayer { translationY = (drops[i].value - 1f) * side.toPx() * 3.4f; alpha = (drops[i].value * 4f).coerceIn(0f, 1f); rotationZ = lean }.drawBehind {
                        val u = size.width / 13f
                        drawRoundRect(Color(0x55061226), Offset(0f, u * .7f), size, CornerRadius(u * 1.1f))
                        block(Offset.Zero, size, u, hard = i >= 2, cracked = i == 2 && way.value >= 1f)
                    },
                    contentAlignment = Alignment.Center,
                ) { Text("얼음깨기"[i].toString(), fontSize = letter, lineHeight = letter, fontWeight = FontWeight.Black, color = if (i < 2) Color(0xFF17457F) else Color(0xFF0F2F60), style = TextStyle(shadow = Shadow(Color(0xB3FFFFFF), Offset(0f, 3f), 2f))) }
            }
        }
    }
}

/** A slab of ice with a word on it. The first of them is thicker, and has snow lying on it. */
@Composable
private fun Slab(text: String, first: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, letters: Int = if (first) 21 else 16) {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState()
    Box(
        modifier.fillMaxWidth().heightIn(min = if (first) 70.dp else 50.dp).clickable(touch, null, role = Role.Button, onClick = onClick).drawBehind {
            val top = if (first) 9.dp.toPx() else 0f; val round = CornerRadius(12.dp.toPx()); val high = size.height - top
            drawRoundRect(Color(0x59061226), Offset(0f, top + 3.dp.toPx()), Size(size.width, high), round)
            drawRoundRect(Brush.verticalGradient(if (first) listOf(Color(0xFF5CC0F2), Color(0xFF2F7FD0)) else listOf(Color(0xFFE2F6FE), Color(0xFFA9DBF1)), top, size.height), Offset(0f, top), Size(size.width, high), round)
            if (pressed) drawRoundRect(Color(0x26061226), Offset(0f, top), Size(size.width, high), round)
            drawRoundRect(Color.White.copy(alpha = if (first) .35f else .7f), Offset(size.width * .05f, top + high * .12f), Size(size.width * .22f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            if (first) {
                // The snow: a cap along the top edge, hanging down a little here and there.
                val w = size.width; val h = 8.dp.toPx()
                drawPath(Path().apply {
                    moveTo(0f, top + h * 1.1f); quadraticTo(w * .02f, top - h * .9f, w * .14f, top - h * .5f); quadraticTo(w * .3f, top - h * 1.2f, w * .5f, top - h * .6f); quadraticTo(w * .72f, top - h * 1.2f, w * .86f, top - h * .4f); quadraticTo(w * .98f, top - h * .8f, w, top + h * 1.1f)
                    quadraticTo(w * .94f, top + h * 1.7f, w * .88f, top + h * .7f); quadraticTo(w * .78f, top + h * 1.6f, w * .68f, top + h * .6f); quadraticTo(w * .5f, top + h * .9f, w * .36f, top + h * .6f); quadraticTo(w * .26f, top + h * 1.9f, w * .16f, top + h * .7f); quadraticTo(w * .08f, top + h * 1.5f, 0f, top + h * 1.1f); close()
                }, SNOW)
            }
        },
        contentAlignment = Alignment.Center,
    ) { Text(text, Modifier.padding(top = if (first) 15.dp else 6.dp, bottom = 6.dp), fontSize = letters.sp, fontWeight = if (first) FontWeight.Black else FontWeight.Bold, color = if (first) Color.White else INK, maxLines = 1, softWrap = false) }
}
