package com.jeiel85.eoreum.core

/** What a card can make stronger during a run. `most` is how many times it can be taken. */
enum class Card(val most: Int) {
    /** More snowballs. (Without end: there must always be a card left to offer.) */ MORE(9_999),
    /** Every hit counts for more. */ POWER(12),
    /** Bigger snowballs. */ BIG(4),
    /** A snowball may split when it breaks ice. */ SPLIT(6),
    /** Every so many hits lightning jumps to ice nearby. */ BOLT(6),
    /** Broken ice may blow up. */ BLAST(6),
    /** Cracks run on into the ice around. */ CRACK(6),
    /** Fallen pieces shake what still hangs. */ HEAVY(6),
    /** The stomp fills faster and strikes harder. */ STOMP(6),
    /** A snowball that comes down may bounce up once more. */ BOUNCE(5),
    /** Icicles fly ahead of every volley, straight through. */ ICICLE(5),
    /** Hot snowballs: they melt through soft ice without turning back. */ HOT(5),
}

/** Two cards at level 3 make a new one that changes the rules. */
enum class Fusion(val a: Card, val b: Card) {
    /** Lightning blows up where it strikes. */ THUNDER(Card.BOLT, Card.BLAST),
    /** Fallen pieces charge the stomp twice, and a stomp after a big fall is free. */ AVALANCHE(Card.HEAVY, Card.STOMP),
    /** Split snowballs split again. */ SWARM(Card.SPLIT, Card.MORE),
    /** Icicles crack all they pass. */ LANCE(Card.ICICLE, Card.CRACK),
    /** Hot snowballs grow with every cell they melt. */ METEOR(Card.HOT, Card.BIG),
}
const val FUSE_AT = 3

sealed interface Pick {
    data class Up(val card: Card, val levels: Int) : Pick
    data class Fuse(val fusion: Fusion) : Pick
}

class Deck {
    val level = IntArray(Card.entries.size)
    val fused = HashSet<Fusion>()
    operator fun get(c: Card) = level[c.ordinal]
    fun has(f: Fusion) = f in fused
    fun take(p: Pick) = when (p) {
        is Pick.Up -> level[p.card.ordinal] = (level[p.card.ordinal] + p.levels).coerceAtMost(p.card.most)
        is Pick.Fuse -> { fused += p.fusion; Unit }
    }
    fun copy() = Deck().also { level.copyInto(it.level); it.fused += fused }
}
