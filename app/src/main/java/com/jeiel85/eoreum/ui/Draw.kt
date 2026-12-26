package com.jeiel85.eoreum.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.eoreum.core.*
import kotlin.math.min
import kotlin.math.sin

val NIGHT = Color(0xFF13294F)
val DEEP = Color(0xFF2C69AA)
val SNOW = Color(0xFFF4FAFF)
val INK = Color(0xFF14233B)
val PANEL = Color(0xFFF7FBFF)
val BLUE = Color(0xFF2F7FD0)
val RED = Color(0xFFD8402F)
private val ICE = Color(0xFFC6EEFB)
private val ICE_LOW = Color(0xFF8FD3EF)
private val HARD = Color(0xFF86BFEA)
private val HARD_LOW = Color(0xFF5B97D1)

class Art(val penguin: ImageBitmap, val ball: ImageBitmap, val fish: ImageBitmap)
/** A bit of broken ice: where it began (in the field's measure), how it flies, and when. */
class Shard(val x: Float, val y: Float, val vx: Float, val vy: Float, val born: Float)

/** A number between 0 and 1 that is always the same for the same two numbers. */
fun chance(a: Int, b: Int): Float { var h = a * 374761393 + b * 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65536f }

/** How the field lies in a space, from `top` (under what is written at the top) to `bottom`: as large as fits, in the middle. */
class Lay(val size: Size, val top: Float, val bottom: Float) {
    val u = min(size.width / WIDE, (bottom - top) / HIGH)
    val left = (size.width - WIDE * u) / 2
    val upper = top + ((bottom - top) - HIGH * u) / 2
    fun x(v: Float) = left + v * u
    fun y(v: Float) = upper + v * u
}

/** What moves besides the game itself: the time in seconds, and when the sheet's number was last shown. */
class Look(val time: Float, val wordAt: Float)

internal fun DrawScope.picture(im: ImageBitmap, left: Float, top: Float, wide: Float, high: Float, alpha: Float = 1f) =
    drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset(left.toInt(), top.toInt()), IntSize(wide.toInt().coerceAtLeast(1), high.toInt().coerceAtLeast(1)), alpha = alpha)

/** A block of ice: a thick one is darker, and shows a crack once it has been knocked; a fish shows through its block. `u` is a hundredth of the field's width, which edges and lines are measured by. */
fun DrawScope.block(o: Offset, s: Size, u: Float, hard: Boolean, cracked: Boolean = false, fish: ImageBitmap? = null) {
    drawRoundRect(Brush.verticalGradient(if (hard) listOf(HARD, HARD_LOW) else listOf(ICE, ICE_LOW), o.y, o.y + s.height), o, s, CornerRadius(u * .9f))
    if (hard) drawRoundRect(Color.White.copy(alpha = .45f), o + Offset(u * .45f, u * .45f), Size(s.width - u * .9f, s.height - u * .9f), CornerRadius(u * .6f), style = Stroke(u * .3f))
    if (fish != null) { val w = s.width * .66f; val h = w * fish.height / fish.width; picture(fish, o.x + (s.width - w) / 2, o.y + (s.height - h) / 2, w, h, .6f) }
    drawRoundRect(Color.White.copy(alpha = .6f), o + Offset(u * .9f, u * .7f), Size(s.width * .38f, u * .5f), CornerRadius(u * .25f))
    if (cracked) {
        val p = Path().apply { moveTo(o.x + s.width * .28f, o.y + u * .2f); lineTo(o.x + s.width * .46f, o.y + s.height * .45f); lineTo(o.x + s.width * .36f, o.y + s.height * .62f); lineTo(o.x + s.width * .58f, o.y + s.height - u * .2f); moveTo(o.x + s.width * .46f, o.y + s.height * .45f); lineTo(o.x + s.width * .76f, o.y + s.height * .3f) }
        drawPath(p, Color.White.copy(alpha = .95f), style = Stroke(u * .3f, cap = StrokeCap.Round))
    }
}

/** The rink: the night, the ledge and the ice, what falls, the penguin under its plank and the snowball. `word` is the sheet's number, shown for a moment when a sheet begins. */
fun DrawScope.rink(art: Art, game: Game, shards: List<Shard>, look: Look, word: TextLayoutResult, top: Float, bottom: Float) {
    val lay = Lay(size, top, bottom); val u = lay.u; val ground = lay.y(HIGH - 2.5f)
    drawRect(Brush.verticalGradient(listOf(NIGHT, DEEP), 0f, ground))
    for (n in 0 until 46) drawCircle(Color.White.copy(alpha = .2f + .5f * chance(n, 3)), size.minDimension * (.0016f + .0022f * chance(n, 4)), Offset(size.width * chance(n, 1), ground * chance(n, 2)))
    // The field, its sides, the ledge of ice overhead, and the snow the penguin walks on.
    drawRect(Color(0x10FFFFFF), Offset(lay.left, lay.y(CEILING)), Size(WIDE * u, ground - lay.y(CEILING)))
    for (side in listOf(lay.left, lay.left + WIDE * u - u * .5f)) drawRect(Color(0x2EFFFFFF), Offset(side, lay.y(CEILING)), Size(u * .5f, ground - lay.y(CEILING)))
    drawRoundRect(Brush.verticalGradient(listOf(ICE, ICE_LOW), lay.y(CEILING - 3f), lay.y(CEILING)), Offset(lay.left, lay.y(CEILING - 3f)), Size(WIDE * u, 3f * u), CornerRadius(u))
    drawRect(SNOW, Offset(0f, ground), Size(size.width, size.height - ground))
    for (n in 0 until 9) drawOval(SNOW, Offset(size.width * (n / 9f - .04f), ground - u * (1.2f + chance(n, 9))), Size(size.width / 7f, u * 4f))

    // The ice: a thick block is darker, and shows a crack once it has been knocked. A fish shows through its block.
    val rows = SHEETS[game.sheet % SHEETS.size]
    for (r in 0 until ROWS) for (c in 0 until COLS) {
        val i = r * COLS + c; if (game.ice[i] == 0) continue
        val o = Offset(lay.x(c * BLOCK_W) + u * .35f, lay.y(ICE_TOP + r * BLOCK_H) + u * .35f); val s = Size(BLOCK_W * u - u * .7f, BLOCK_H * u - u * .7f); val hard = rows[r][c] == 'O'
        block(o, s, u, hard, hard && game.ice[i] == 1, if (game.fishy[i]) art.fish else null)
    }
    for (s in shards) { val age = look.time - s.born; if (age < 0f || age > .5f) continue; val at = Offset(lay.x(s.x + s.vx * age), lay.y(s.y + s.vy * age + 90f * age * age)); rotate(age * 500f + s.vx * 9f, at) { drawRect(Color.White.copy(alpha = .9f * (1f - age / .5f)), at - Offset(u * .55f, u * .55f), Size(u * 1.1f, u * 1.1f)) } }
    // A fish falls head first, wriggling.
    for (f in game.fish) { val w = BLOCK_W * .62f * u; val h = w * art.fish.height / art.fish.width; val at = Offset(lay.x(f.x), lay.y(f.y)); rotate(90f + sin(look.time * 14f + f.x) * 14f, at) { picture(art.fish, at.x - w / 2, at.y - h / 2, w, h) } }

    // The penguin: the picture's plank is as wide as the picture, and lies where the game's plank does.
    val wide = 2 * PLANK * u; picture(art.penguin, lay.x(game.plank) - wide / 2, lay.y(PLANK_Y - THICK / 2), wide, wide * art.penguin.height / art.penguin.width)
    if (!game.over) { val d = 2 * BALL * u * 1.1f; picture(art.ball, lay.x(game.x) - d / 2, lay.y(game.y) - d / 2, d, d) }

    val since = look.time - look.wordAt
    if (since in 0f..1.4f) drawText(word, SNOW, Offset((size.width - word.size.width) / 2f, lay.y(100f) - word.size.height / 2f), if (since < 1f) 1f else 1f - (since - 1f) / .4f)
}
