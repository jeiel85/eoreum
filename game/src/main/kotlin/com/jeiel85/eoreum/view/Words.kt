package com.jeiel85.eoreum.view

import com.jeiel85.eoreum.core.Card
import com.jeiel85.eoreum.core.Fusion
import com.jeiel85.eoreum.core.Gear
import com.jeiel85.eoreum.core.Goal
import com.jeiel85.eoreum.core.Mood
import com.jeiel85.eoreum.core.Watch

/** What things are called and what they do, as the player reads it. */
object Words {
    val finds = listOf("새끼 매머드", "검치호 새끼", "경비행기", "보물 상자", "티라노사우루스 머리뼈", "잠수정", "바이킹 배", "도도새", "그랜드 피아노", "증기 기관차", "암모나이트", "고철 로봇", "털코뿔소", "이층 버스", "대왕오징어", "축음기", "비행접시", "눈사람 임금님")
    fun name(m: Mood) = when (m) { Mood.PLAIN -> ""; Mood.BOMBS -> "폭약 창고"; Mood.FISH -> "물고기 떼"; Mood.OLD -> "묵은 빙하"; Mood.LONG -> "큰 빙하" }
    fun name(c: Card) = when (c) {
        Card.MORE -> "눈덩이 더"; Card.POWER -> "센 팔"; Card.BIG -> "왕눈덩이"; Card.SPLIT -> "갈라지기"; Card.BOLT -> "번개"; Card.BLAST -> "폭발"; Card.CRACK -> "번지는 금"
        Card.HEAVY -> "무거운 얼음"; Card.STOMP -> "발구르기"; Card.BOUNCE -> "되튀기"; Card.ICICLE -> "고드름"; Card.HOT -> "불덩이"
    }
    /** What a card does once it is at a level. */
    fun effect(c: Card, level: Int) = when (c) {
        Card.MORE -> "한 번에 +${level * 3}개"
        Card.POWER -> "세기 +${level * 35}%"
        Card.BIG -> "크기 +${level * 22}%"
        Card.SPLIT -> "깰 때 ${level * 5}% 갈라짐"
        Card.BOLT -> "${16 - level * 2}번 맞히면 번개"
        Card.BLAST -> "깰 때 ${"%.1f".format(java.util.Locale.ROOT, level * 3.5f).removeSuffix(".0")}% 폭발"
        Card.CRACK -> "금이 ${2 + level}칸 번짐"
        Card.HEAVY -> "낙하 충격 ${level}배"
        Card.STOMP -> "충전 +${level * 20}%"
        Card.BOUNCE -> "${level * 20}% 다시 튐"
        Card.ICICLE -> "꿰뚫는 고드름 ${level}개"
        Card.HOT -> "${maxOf(2, 7 - level)}개마다 하나"
    }
    fun goal(g: Goal) = when (g) {
        Goal.BREAK_100 -> "얼음 ${g.need}칸 깨거나 떨어뜨리기"; Goal.FALL_12, Goal.FALL_25, Goal.FALL_40 -> "한 번에 ${g.need}칸 떨어뜨리기"; Goal.COMBO_80, Goal.COMBO_200 -> "한 번 던져 ${g.need}칸 부수기"; Goal.BOMB_5 -> "다이너마이트 ${g.need}개 터뜨리기"
        Goal.STAGE_1, Goal.STAGE_2, Goal.STAGE_4, Goal.STAGE_6, Goal.STAGE_8, Goal.STAGE_10, Goal.STAGE_13 -> "한 번 나가서 빙하 ${g.need}개 뚫기"; Goal.QUICK_1 -> "${Watch.FEW}번 안에 던져 빙하 뚫기"; Goal.QUICK_3 -> "한 번 나가서 ${Watch.FEW}번 안에 뚫기 ${g.need}번"
        Goal.FISH_10, Goal.FISH_80 -> "물고기 ${g.need}마리 모으기"; Goal.PLUS_3 -> "눈덩이 ${g.need}개 줍기"; Goal.STOMP_2 -> "발구르기 ${g.need}번"; Goal.GULL_1, Goal.GULL_5 -> "도둑갈매기 ${g.need}마리 맞히기"; Goal.SCORE_20, Goal.SCORE_100 -> "한 번 나가서 ${commas(g.need)}점"
        Goal.FIND_6, Goal.FIND_12, Goal.FIND_18 -> "유물 ${g.need}가지 모으기"; Goal.FUSE_1 -> "카드 융합하기"; Goal.FUSE_2 -> "한 번 나가서 카드 융합 ${g.need}번"; Goal.CARD_6 -> "카드 하나를 ${g.need}단계까지"
    }
    fun name(f: Fusion) = when (f) { Fusion.THUNDER -> "벼락 폭탄"; Fusion.AVALANCHE -> "눈사태"; Fusion.SWARM -> "눈덩이 떼"; Fusion.LANCE -> "얼음 창"; Fusion.METEOR -> "불타는 별" }
    fun effect(f: Fusion) = when (f) { Fusion.THUNDER -> "번개 맞은 곳이 폭발"; Fusion.AVALANCHE -> "낙하 충전 두 배"; Fusion.SWARM -> "갈라지고 또 갈라짐"; Fusion.LANCE -> "고드름 자리에 금"; Fusion.METEOR -> "뚫을수록 커짐" }
    fun name(g: Gear) = when (g) { Gear.POUCH -> "눈덩이 주머니"; Gear.MITTEN -> "벙어리장갑"; Gear.BOOTS -> "무쇠 장화"; Gear.NET -> "촘촘한 그물"; Gear.MAP -> "낡은 지도" }
    fun effect(g: Gear, level: Int) = when (g) { Gear.POUCH -> "시작 눈덩이 +$level"; Gear.MITTEN -> "세기 +${level * 6}%"; Gear.BOOTS -> "발구르기 ${level * 12}% 채우고 시작"; Gear.NET -> "물고기 +${level * 25}%"; Gear.MAP -> "높은 단계 카드 +${level * 6}%" }
    fun picture(g: Gear) = when (g) { Gear.POUCH -> "card0"; Gear.MITTEN -> "card1"; Gear.BOOTS -> "card8"; Gear.NET -> "item3"; Gear.MAP -> "item5" }
}
