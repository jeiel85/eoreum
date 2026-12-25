package com.jeiel85.eoreum.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.eoreum.core.*
import kotlin.random.Random

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nothing moves by itself in any of them. */
@Composable
private fun Screen(at: () -> Game, best: (Game) -> String = { "" }, open: String = "", paused: Boolean = false, word: Boolean = false, record: Boolean = false) {
    val sound = remember { object : Sounds { override fun plank() {}; override fun wall() {}; override fun crack() {}; override fun broke() {}; override fun fish() {}; override fun dropped() {}; override fun cleared() {}; override fun end() {} } }
    MaterialTheme(lightColorScheme(primary = BLUE, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        val game = remember { at() }
        Rink(remember { Best(best(game)) }, sound, true, {}, {}, open = open, at = game, paused = paused, word = word, record = record, frozen = true)
    }
}

/** A game played, as the rule test plays it (the plank kept under the snowball, each time a little to another side), to a sheet and then so many ticks on. */
private fun played(seed: Int, ticks: Int, sheets: Int = 0): Game {
    val g = Game(seed); val chance = Random(5); var off = 0f; var n = 0
    while (n < ticks && !g.over) { if (g.resting) g.send(); val did = g.tick(g.x + off); if (did and PLANKED != 0) off = chance.nextFloat() * 16f - 8f; if (g.cleared && g.fish.isEmpty()) g.next(); if (g.sheet >= sheets) n++ }
    return g
}
/** A game lost: the plank left standing. */
private fun lost(seed: Int): Game { val g = Game(seed); var n = 0; while (!g.over && n < 200000) { if (g.resting) g.send(); g.tick(Float.NaN); if (g.cleared) g.next(); n++ }; return g }

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Screen({ Game(7) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Screen({ played(7, 2600) }, best = { "1;1240;2;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Second() = Screen({ played(7, 70, sheets = 1) }, best = { "1;1240;2;3" }, word = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Later() = Screen({ played(3, 5200, sheets = 3) }, best = { "1;1240;2;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Screen({ played(7, 2600) }, best = { "1;1240;2;3" }, paused = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Over() = Screen({ lost(3) }, best = { "1;${it.score};${it.sheet};4" }, record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Screen({ Game(7) }, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Screen({ played(7, 2600) }, best = { "1;1240;2;3" })
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen({ played(7, 900) })
