package com.jeiel85.eoreum.core

import kotlin.math.min
import kotlin.math.pow

/** Every balance number is here. One unit of length is one cell of ice; y goes down from the top of the field. */
object Rules {
    const val COLS = 11
    /** Snowballs are thrown from here and land here. */
    const val FLOOR = 17.4f
    /** The glacier may come down this far; ice below it after a turn crushes the camp. */
    const val LINE = 14f
    /** How much of a new glacier hangs into the field. */
    const val SHOWN = 8

    const val BALL_R = .24f
    const val SPEED = 25f
    /** A volley that takes long is hurried along, and in the end called back. */
    const val HURRY_AFTER = 3.5f
    const val HURRY_MAX = 2.4f
    const val PULL_AFTER = 9f
    /** Snowballs that meet no ice for so long are called back at once: nobody wants to watch them. */
    const val IDLE = .75f
    const val CALLED = 46f
    /** Of its speed, at least this part goes up or down. */
    const val STEEP = .1f
    /** Aim is kept this far from flat (radians). */
    const val FLATTEST = .14f

    const val FALL = 46f

    fun hp(stage: Int, kind: Kind) = when (kind) {
        // Necks are of snow: whoever finds them brings down what hangs on them. Chipping at the lumps themselves is the long way.
        Kind.SNOW -> 2f
        Kind.ICE -> 6f
        Kind.DEEP -> 14f
        Kind.ROCK, Kind.FIND, Kind.NONE -> Float.MAX_VALUE
    } * (if (kind.breaks) HARDER.pow(stage - 1) * (if (stage == 1) .6f else if (stage == 2) .8f else 1f) else 1f)
    const val HARDER = 1.32f
    /** How many rows the glacier comes down after a volley. */
    fun creep(stage: Int) = if (stage < 4) 1 else if (stage < 14) 2 else 3

    const val BALLS = 16
    /** What a card of more snowballs adds. */
    const val MORE = 3
    const val DAMAGE = 1f

    /** The stomp gauge: a broken cell fills it by one, a dropped one by more the bigger the piece it was in. */
    const val GAUGE = 150f
    const val GAUGE_STAGE = 12f
    fun dropCharge(cells: Int) = cells * (1f + min(1.5f, cells / 30f))
    /** A stomp takes this part of what whole ice of the stage can bear: enough for the necks, not for the lumps. */
    const val STOMP = .5f

    fun dropScore(cells: Int) = cells * 20 + cells * cells
    const val CARDS = 3

    /** From the second glacier on a gull comes by after one throw in so many, if there is so much room under the ice; it stays for so many throws. */
    const val VISITS = 5
    const val ROOM = 4.6f
    const val STAYS = 2
    const val GULL = 2.6f
    /** So large a part of the snowballs of one throw must hit it, or it keeps its bag: with dozens of them under way some always do. */
    const val STUBBORN = .65f
    /** How near a snowball has to come, and what is in the bag. */
    const val WIDE = .85f
    const val LOOT_FISH = 4
    const val LOOT_SNOW = 2
    const val LOOT_SCORE = 500
}

enum class Kind(val breaks: Boolean) { NONE(false), SNOW(true), ICE(true), DEEP(true), ROCK(false), FIND(false) }

/** What is frozen into a cell and comes loose when it breaks. */
enum class Item { NONE, BOMB, SPLIT, PLUS, FISH, RAY }
