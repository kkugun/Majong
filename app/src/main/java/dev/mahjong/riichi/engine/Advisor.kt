package dev.mahjong.riichi.engine

import kotlin.random.Random

/** 텐파이 대기 하나의 정보 */
data class WaitInfo(
    val type: Int,
    /** 아직 안 보이는 장수 */
    val left: Int,
    /** 리치 없이 론했을 때 판수 (역 없으면 -1) */
    val ronHan: Int,
    /** 리치 없이 론했을 때 점수 (역 없으면 0) */
    val ronPoints: Int,
)

object HandEval {
    /** rest(타패 후 손패)로 텐파이일 때 각 대기패 정보 */
    fun waits(g: Game, me: Int, rest: List<Int>, visible: IntArray): List<WaitInfo> {
        val p = g.players[me]
        val isDealer = me == g.dealer
        return HandUtil.waits(rest, p.melds.size).map { t ->
            val wid = listOf(t * 4 + 1, t * 4 + 2, t * 4 + 3, t * 4).first { it !in rest }
            val r = Scoring.evaluate(
                WinContext(
                    concealed = rest + wid, melds = p.melds.toList(), winTile = wid, tsumo = false,
                    seatWind = g.seatWind(me), roundWind = g.roundWind,
                    doraIndicators = g.doraIndicators,
                )
            )
            WaitInfo(
                t, maxOf(0, 4 - visible[t]),
                r?.let { if (it.yakuman > 0) 13 else it.totalHan } ?: -1,
                r?.let { Scoring.ceil100(it.basic * if (isDealer) 6 else 4) } ?: 0,
            )
        }
    }
}

/** 내 차례 힌트 */
data class TurnHint(
    /** 추천 버림패 ID (없으면 null) */
    val discard: Int?,
    val riichi: Boolean = false,
    val tsumo: Boolean = false,
    val kyuushu: Boolean = false,
    val text: String = "",
    /** 리치/텐파이 상대가 있을 때 손패 ID별 위험도 (0 안전 ~ 10 매우 위험) */
    val danger: Map<Int, Int> = emptyMap(),
)

/** 울기 힌트: action 이 추천 행동 */
data class CallHint(val action: CallAction, val text: String)

/** 사람 플레이어를 위한 실시간 조언 (어려움 AI의 판단을 재사용) */
object Advisor {
    /** 추천 스타일: 이름, 설명, 쓰는 AI 성격 */
    val STYLE_NAMES = listOf("균형", "스피드", "고득점", "안전")
    val STYLE_DESCS = listOf(
        "상황에 맞게 공격과 수비",
        "울기·다마로 싸더라도 빨리 화료",
        "리치·혼일색·도라로 크게",
        "위험하면 바로 접어 방총 줄이기",
    )
    private val STYLE_AI = listOf(AiStyles.BALANCED, AiStyles.SPEED, AiStyles.BIG, AiStyles.DEFENSE)
    private val ais = STYLE_AI.map { SimpleAi(Random(7), level = 2, style = it) }
    private fun aiFor(style: Int) = ais.getOrElse(style) { ais[0] }

    fun dangerLabel(d: Int): String = when {
        d <= 0 -> "안전"
        d <= 3 -> "조금 위험"
        d <= 6 -> "위험"
        else -> "매우 위험"
    }

    fun turn(g: Game, me: Int, opt: TurnOptions, style: Int = 0): TurnHint {
        val ai = aiFor(style)
        val st = ai.style
        val p = g.players[me]
        val m = p.melds.size
        val visible = ai.visibleCounts(g, me)
        val foes = ai.threats(g, me)
        val danger = if (foes.isEmpty()) emptyMap()
        else opt.discardable.associateWith { ai.danger(g, it, foes, visible) }

        if (opt.canTsumo) return TurnHint(null, tsumo = true, text = "화료! 쯔모를 누르세요", danger = danger)
        if (opt.inRiichi) {
            val t = if (opt.kans.isNotEmpty()) "깡 가능 (대기는 그대로예요)" else ""
            return TurnHint(null, text = t)
        }

        data class Cand(val id: Int, val shanten: Int, val ukeire: Int, val value: Int, val keep: Int)
        val cands = opt.discardable.groupBy { Tiles.type(it) }.map { (t, ids) ->
            val id = ids.firstOrNull { !Tiles.isRed(it) } ?: ids.first()
            val rest = p.hand.toMutableList(); rest.remove(id)
            val c = Tiles.counts(rest)
            val s = Shanten.calc(c, m)
            Cand(id, s, ai.ukeire(c, m, s, visible), ai.tileValue(g, me, t, id, c), ai.styleKey(g, me, t, id))
        }
        if (cands.isEmpty()) return TurnHint(null)
        val best = cands.sortedWith(compareBy<Cand>({ it.shanten }, { it.keep }, { -it.ukeire }, { it.value })).first()

        // 구종구패
        if (opt.canKyuushu) {
            val kinds = (0 until 34).count { t -> Tiles.isYaochu(t) && p.hand.any { Tiles.type(it) == t } }
            return if (kinds <= 10) TurnHint(null, kyuushu = true, text = "요구패 ${kinds}종: 구종구패로 유국 추천", danger = danger)
            else TurnHint(best.id, text = "요구패 ${kinds}종: 국사무쌍을 노려볼 만해요", danger = danger)
        }

        // 수비 판단
        if (foes.isNotEmpty()) {
            val bd = danger[best.id] ?: 0
            val fold = when {
                st.fold > 0 -> best.shanten >= 2 || bd >= 4
                st.fold < 0 -> (best.shanten >= 2 && bd >= 8) || (best.shanten == 1 && bd >= 9)
                else -> best.shanten >= 2 || (best.shanten == 1 && bd >= 6)
            }
            if (fold) {
                val safe = cands.sortedWith(compareBy<Cand>({ danger[it.id] ?: 0 }, { it.shanten }, { -it.ukeire })).first()
                val who = if (foes.any { it.riichi }) "리치" else "울은 상대"
                return TurnHint(
                    safe.id,
                    text = "$who 경계! ${Tiles.name(Tiles.type(safe.id))} 버리기 (${dangerLabel(danger[safe.id] ?: 0)}) · 접기 추천",
                    danger = danger,
                )
            }
        }

        val name = Tiles.name(Tiles.type(best.id))
        if (best.shanten == 0) {
            val rest = p.hand.toMutableList(); rest.remove(best.id)
            val infos = HandEval.waits(g, me, rest, visible)
            val live = infos.sumOf { it.left }
            val waitText = infos.joinToString(" ") { "${Tiles.name(it.type)}(${it.left})" }
            if (live == 0) return TurnHint(best.id, text = "$name 버리면 텐파이지만 대기패가 다 나왔어요", danger = danger)
            val hasYaku = infos.all { it.ronHan >= 1 }
            val riichiId = opt.riichiDiscards.firstOrNull { Tiles.type(it) == Tiles.type(best.id) }
            if (!p.menzen && !hasYaku) {
                return TurnHint(best.id, text = "$name 버리면 텐파이 · 대기 $waitText · 역 없음 주의!", danger = danger)
            }
            if (riichiId != null) {
                val minHan = infos.minOf { it.ronHan }
                val dama = hasYaku && when {
                    st.dama > 0 -> true
                    st.dama < 0 -> false
                    else -> minHan >= 3
                }
                return if (dama) {
                    val pts = infos.minOf { it.ronPoints }
                    val why = if (st.dama > 0) "역이 있으니 숨겨서 기다리기" else "${pts}점 이상"
                    TurnHint(best.id, text = "$name 버리고 다마텐 추천 ($why) · 대기 $waitText", danger = danger)
                } else {
                    val why = when {
                        !hasYaku -> "역이 없어 리치 필수"
                        st.dama < 0 -> "리치로 크게"
                        else -> "리치로 점수 올리기"
                    }
                    TurnHint(riichiId, riichi = true, text = "$name 버리고 리치! ($why) · 대기 $waitText", danger = danger)
                }
            }
            val pts = infos.filter { it.ronHan >= 1 }.minOfOrNull { it.ronPoints } ?: 0
            return TurnHint(best.id, text = "$name 버리면 텐파이 · 대기 $waitText" + if (pts > 0) " · ${pts}점~" else "", danger = danger)
        }
        val warn = if ((danger[best.id] ?: 0) >= 7) " · 위험패 주의" else ""
        val fs = ai.flushSuit(p)
        val plan = if (st.bigHand && fs >= 0) " · ${listOf("만수", "통수", "삭수")[fs]} 혼일색 노리기" else ""
        return TurnHint(best.id, text = "추천: $name 버리기 · ${best.shanten}샹텐 · 유효패 ${best.ukeire}장$plan$warn", danger = danger)
    }

    suspend fun call(g: Game, me: Int, opt: CallOptions, style: Int = 0): CallHint {
        if (opt.canRon) return CallHint(CallAction.Ron, "론 하세요!")
        val ai = aiFor(style)
        val a = ai.call(g, me, opt)
        val p = g.players[me]
        val m = p.melds.size
        val cur = Shanten.calc(Tiles.counts(p.hand), m)
        val t = Tiles.type(opt.tile)
        return when (a) {
            is CallAction.Pon -> {
                val yakuhai = Tiles.isDragon(t) || t == g.seatWind(me) || t == g.roundWind
                CallHint(a, if (yakuhai) "퐁 추천: 역패라서 역이 생겨요" else "퐁 추천: 손이 빨라져요")
            }
            is CallAction.Chi -> CallHint(a, if (ai.style.bigHand) "치 추천: 혼일색으로 가요" else "치 추천: 손이 빨라져요")
            else -> {
                val why = when {
                    ai.threats(g, me).isNotEmpty() -> "상대가 위협적이에요"
                    ai.style.call < 0 && !ai.style.bigHand -> "울면 수비가 어려워져요"
                    ai.style.bigHand -> "멘젠으로 크게 키우기"
                    p.menzen && cur <= 1 -> "멘젠으로 리치 노리기"
                    else -> "울어도 역이 없거나 빨라지지 않아요"
                }
                CallHint(CallAction.Pass, "패스 추천: $why")
            }
        }
    }
}
