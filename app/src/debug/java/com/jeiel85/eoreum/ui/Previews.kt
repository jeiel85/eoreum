package com.jeiel85.eoreum.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.eoreum.R
import com.jeiel85.eoreum.core.*
import com.jeiel85.eoreum.shop.*
import kotlin.random.Random

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nothing moves by itself in any of them. */
private object Mute : Sounds { override fun plank() {}; override fun wall() {}; override fun crack() {}; override fun broke() {}; override fun fish() {}; override fun dropped() {}; override fun cleared() {}; override fun end() {} }

@Composable
private fun Field(at: () -> Game, best: (Game) -> String = { "" }, open: String = "", counting: Int = 0, word: Boolean = false, record: Boolean = false) {
    MaterialTheme(lightColorScheme(primary = BLUE, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        val game = remember { at() }
        Rink(remember { Best(best(game)) }, Mute, true, {}, {}, open = open, at = game, counting = counting, leave = {}, word = word, record = record, frozen = true)
    }
}

/** A game played, as the rule test plays it (the plank kept under the snowball, each time a little to another side), to a sheet and then so many ticks on. */
private fun played(seed: Int, ticks: Int, sheets: Int = 0): Game {
    val g = Game(seed); val chance = Random(5); var off = 0f; var n = 0
    while (n < ticks && !g.over) { if (g.resting) g.send(); val did = g.tick(g.x + off); if (did and PLANKED != 0) off = chance.nextFloat() * 16f - 8f; if (g.cleared && g.fish.isEmpty()) g.next(); if (g.sheet >= sheets) n++ }
    return g
}
/** A game lost: the plank left standing. */
private fun lost(seed: Int) = given(Game(seed))
private fun given(g: Game): Game { var n = 0; while (!g.over && n < 200000) { if (g.resting) g.send(); g.tick(Float.NaN); if (g.cleared) g.next(); n++ }; return g }

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Field({ Game(7) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Field({ played(7, 2600) }, best = { "1;1240;2;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Second() = Field({ played(7, 70, sheets = 1) }, best = { "1;1240;2;3" }, word = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Later() = Field({ played(3, 5200, sheets = 3) }, best = { "1;1240;2;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Field({ played(7, 2600) }, best = { "1;1240;2;3" }, open = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Counting() = Field({ played(7, 2600) }, best = { "1;1240;2;3" }, counting = 2)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Over() = Field({ lost(3) }, best = { "1;${it.score};${it.sheet};4" }, record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Field({ Game(7) }, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Field({ played(7, 2600) }, best = { "1;1240;2;3" })
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Field({ played(7, 900) })

/** The screens around the rink. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(first: Screen, page: String = "", best: String = "", offer: Offer = Offer.Closed(Why.NotOnSale), kept: Game? = null, ads: Ads = NoAds) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(lightColorScheme(primary = BLUE, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        App(remember { Best(best) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, {}, "0.2.1", first = first, page = page, kept = kept, frozen = true)
    }
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(60.dp).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
/** A leaf of how to play. */
@Composable private fun Leaf(at: Int) = MaterialTheme(lightColorScheme(primary = BLUE, onPrimary = Color.White, surface = PANEL, onSurface = INK)) { How(at) {} }

@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(Screen.Title)
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(Screen.Title, best = "1;1240;2;3", kept = played(7, 2600), ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Leaf(0)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo2() = Leaf(1)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo3() = Leaf(2)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo4() = Leaf(3)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo5() = Leaf(4)
@Preview(widthDp = 914, heightDp = 411) @Composable fun HowToWide() = Leaf(2)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(Screen.Title, "settings", best = "1;1240;2;3")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(Screen.Title, "settings", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(Screen.Title, "settings", best = "1;1240;2;3", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(Screen.Title, "credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(Screen.Title, best = "1;1240;2;3", kept = played(7, 2600), ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(Screen.Title, best = "1;1240;2;3", kept = played(7, 2600), ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.5f) @Composable fun MenuLarge() = Shell(Screen.Title, best = "1;1240;2;3", ads = Band)

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the name standing on the ice between the fish and the penguin of the title. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    Image(ImageBitmap.imageResource(R.drawable.title), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, .66f)); Box(Modifier.align(BiasAlignment(-.1f, -.1f))) { Name(172.dp, null, true) }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell(Screen.Title, best = "1;1240;2;3")
@Preview(device = PHONE) @Composable fun Store2() = Field({ played(7, 2600) }, best = { "1;1240;2;3" })
@Preview(device = PHONE) @Composable fun Store3() = Field({ played(3, 5200, sheets = 3) }, best = { "1;1240;2;3" })
@Preview(device = PHONE) @Composable fun Store4() = Leaf(2)
@Preview(device = PHONE) @Composable fun Store5() = Field({ given(played(3, 5200, sheets = 3)) }, best = { "1;${it.score};${it.sheet};4" }, record = true)
