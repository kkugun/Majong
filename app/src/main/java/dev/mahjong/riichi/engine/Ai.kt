package dev.mahjong.riichi.engine

import kotlin.random.Random

/**
 * AI (level 0 = 쉬움, 1 = 보통, 2 = 어려움)
 * - 공격: 샹텐 최소 → 유효패 최대 → 고립패(자패/노두패) 우선 타패
 * - 텐파이(멘젠)면 리치, 화료 가능하면 항상 화료
 * - 수비: 리치가 걸렸고 손이 멀면 현물 → 스지 → 자패 순으로 안전패 타패
 * - 울기: 역패 퐁, 이미 울었거나 탕야오/혼일색이 보이면 전진하는 울기
 * - 쉬움: 가끔 엉뚱한 패를 버리고 수비를 거의 안 함
 * - 어려움: 울어서 텐파이 냄새 나는 상대도 경계, 손 가치에 따라 밀고 당김,
 *          비싼 손은 다마텐, 오라스 순위 고려
 */
/**
 * AI 성격
 * fold: +1 일찍 접음, -1 끝까지 밈 / call: +1 많이 욺, -1 거의 안 욺
 * dama: +1 역 있으면 다마, -1 무조건 리치 / bigHand: 혼일색·도라를 고집
 * speed: 탕야오·역패로 빠르게
 */
data class AiStyle(
    val id: Int,
    val name: String,
    val desc: String,
    val fold: Int,
    val call: Int,
    val dama: Int,
    val bigHand: Boolean,
    val speed: Boolean,
    val riichiLine: String,
    val callLine: String,
    val winLine: String,
)

object AiStyles {
    val BALANCED = AiStyle(0, "균형형", "상황에 맞게 공격과 수비", 0, 0, 0, false, false, "리치 갈게요", "받을게요", "좋아요!")
    val AGGRO = AiStyle(1, "공격형", "무조건 리치, 리치를 받아도 밀어붙임", -1, 0, -1, false, false, "밀어붙인다!", "가져간다!", "봤지?")
    val DEFENSE = AiStyle(2, "수비형", "위험하면 바로 접고, 역 있으면 다마", 1, 0, 1, false, false, "조심스럽게, 리치", "이건 필요해요", "기다린 보람이 있네요")
    val SPEED = AiStyle(3, "스피드형", "탕야오·역패로 많이 울어 빠르게", 0, 1, 1, false, true, "벌써 텐파이!", "빠르게 간다!", "선수필승!")
    val BIG = AiStyle(4, "큰손형", "혼일색·도라를 모아 한 방", -1, -1, -1, true, false, "크게 간다!", "큰 그림이야", "한 방이다!")
    val all = listOf(BALANCED, AGGRO, DEFENSE, SPEED, BIG)
    fun of(id: Int) = all.getOrElse(id) { BALANCED }
}

class SimpleAi(
    private val rng: Random = Random.Default,
    val level: Int = 1,
    val style: AiStyle = AiStyles.BALANCED,
) : Agent {

    override suspend fun turn(g: Game, me: Int, opt: TurnOptions): TurnAction {
        if (opt.canTsumo) return TurnAction.Tsumo
        if (opt.canKyuushu) {
            val kinds = (0 until 34).count { t -> Tiles.isYaochu(t) && g.players[me].hand.any { Tiles.type(it) == t } }
            if (level == 0 || kinds <= 10) return TurnAction.Kyuushu
        }
        val p = g.players[me]
        if (opt.inRiichi) {
            opt.kans.firstOrNull()?.let { return TurnAction.Kan(it.first, it.second) }
            return TurnAction.Discard(opt.discardable.first())
        }
        val m = p.melds.size
        val foes = threats(g, me)
        val visible = visibleCounts(g, me)

        // 깡
        if (foes.isEmpty() && opt.kans.isNotEmpty()) {
            val cur = Shanten.calc(Tiles.counts(p.hand), m)
            for ((type, t) in opt.kans) {
                val after = if (type == MeldType.ANKAN) {
                    Shanten.calc(Tiles.counts(p.hand.filter { Tiles.type(it) != t }), m + 1)
                } else {
                    val rest = p.hand.toMutableList(); rest.remove(rest.first { Tiles.type(it) == t })
                    Shanten.calc(Tiles.counts(rest), m)
                }
                if (after <= cur) return TurnAction.Kan(type, t)
            }
        }

        // 후보별 평가
        data class Cand(val id: Int, val shanten: Int, val ukeire: Int, val value: Int, val keep: Int)
        val byType = opt.discardable.groupBy { Tiles.type(it) }
        val cands = byType.map { (t, ids) ->
            val id = ids.firstOrNull { !Tiles.isRed(it) } ?: ids.first()
            val rest = p.hand.toMutableList(); rest.remove(id)
            val c = Tiles.counts(rest)
            val s = Shanten.calc(c, m)
            Cand(id, s, ukeire(c, m, s, visible), tileValue(g, me, t, id, c), styleKey(g, me, t, id))
        }
        val sorted = cands.sortedWith(compareBy<Cand>({ it.shanten }, { it.keep }, { -it.ukeire }, { it.value }))
        // 쉬움: 30% 확률로 상위 후보 중 아무거나
        val best = if (level == 0 && sorted.size > 1 && rng.nextInt(10) < 3) sorted[rng.nextInt(minOf(4, sorted.size))] else sorted.first()

        // 수비
        if (foes.isNotEmpty() && level >= 1) {
            val bestDanger = danger(g, best.id, foes, visible)
            val f = style.fold
            val fold = if (level >= 2) {
                val value = handValue(g, p)
                val stance = stance(g, me)   // 1 = 지키기, -1 = 밀기
                when {
                    best.shanten >= 2 -> if (f < 0) bestDanger >= 8 && stance >= 0 else stance >= 0 || bestDanger >= 8
                    best.shanten == 1 -> (bestDanger >= 6 - 2 * f && value < 2 + f) || (stance > 0 && bestDanger >= 4)
                    else -> f >= 0 && bestDanger >= 10 - 4 * f && value < 1 + f && stance >= 0
                }
            } else {
                when {
                    best.shanten >= 2 -> f >= 0 || bestDanger >= 8
                    best.shanten == 1 -> bestDanger >= 6 - 2 * f
                    else -> when {
                        f > 0 -> bestDanger >= 8
                        f < 0 -> false
                        else -> bestDanger >= 10 && rng.nextInt(3) == 0
                    }
                }
            }
            if (fold) {
                val safe = cands.sortedWith(compareBy<Cand>({ danger(g, it.id, foes, visible) }, { it.shanten }, { -it.ukeire })).first()
                return TurnAction.Discard(safe.id)
            }
        }

        // 리치
        if (opt.riichiDiscards.isNotEmpty()) {
            val pick = opt.riichiDiscards.distinctBy { Tiles.type(it) }.maxByOrNull { id ->
                val rest = p.hand.toMutableList(); rest.remove(id)
                HandUtil.waits(rest, m).sumOf { maxOf(0, 4 - visible[it]) }
            }
            if (pick != null) {
                val rest = p.hand.toMutableList(); rest.remove(pick)
                val live = HandUtil.waits(rest, m).sumOf { maxOf(0, 4 - visible[it]) }
                if (live > 0) {
                    // 다마텐 판단: 어려움은 3판 이상이면, 다마 선호 성격은 역만 있으면
                    if (style.dama >= 0 && (level >= 2 || style.dama > 0)) {
                        val infos = HandEval.waits(g, me, rest, visible)
                        val minHan = infos.minOfOrNull { it.ronHan } ?: -1
                        val need = if (style.dama > 0) 1 else 3
                        if (minHan >= need || (minHan >= 1 && level >= 2 && stance(g, me) > 0)) return TurnAction.Discard(pick)
                    }
                    return TurnAction.Discard(pick, riichi = true)
                }
            }
        }
        return TurnAction.Discard(best.id)
    }

    override suspend fun call(g: Game, me: Int, opt: CallOptions): CallAction {
        if (opt.canRon) return CallAction.Ron
        if (opt.chankan) return CallAction.Pass
        val p = g.players[me]
        val m = p.melds.size
        val threat = threats(g, me).isNotEmpty()
        val t = Tiles.type(opt.tile)
        val cur = Shanten.calc(Tiles.counts(p.hand), m)
        val yakuhai = Tiles.isDragon(t) || t == g.seatWind(me) || t == g.roundWind
        val hasYakuhaiMeld = p.melds.any { it.type != MeldType.CHI && isYakuhai(g, me, it.base) }

        if (level == 0) {
            // 쉬움: 역패는 무조건 퐁, 치는 반반 확률로 막 운다
            if (opt.canPon && yakuhai) return CallAction.Pon
            for (ch in opt.chi) {
                val after = Shanten.calc(Tiles.counts(p.hand - ch.toSet()), m + 1)
                if (after < cur && rng.nextBoolean()) return CallAction.Chi(ch)
            }
            return CallAction.Pass
        }
        // 큰손형: 혼일색 길만, 수비형: 역패만 (그것도 손이 가까울 때)
        val pathOk: (List<Int>, List<Int>) -> Boolean = { rest, meld ->
            when {
                style.bigHand -> flushPath(p, rest, meld)
                else -> hasYakuhaiMeld || yakuPath(p, rest, meld)
            }
        }
        // 스피드형은 상대가 위협적이어도 1샹텐 이내로 가는 울기는 함
        val canPush = { after: Int -> !threat || (style.call > 0 && after <= 1) }
        if (opt.canPon) {
            val rest = p.hand.toMutableList()
            repeat(2) { rest.remove(rest.first { Tiles.type(it) == t }) }
            val after = Shanten.calc(Tiles.counts(rest), m + 1)
            val yakuhaiOk = yakuhai && after <= cur && !(threat && after >= 2) &&
                !(style.call < 0 && !style.bigHand && cur >= 3)
            if (yakuhaiOk) return CallAction.Pon
            if (style.call >= 0 || style.bigHand) {
                if (canPush(after) && after < cur && pathOk(rest, listOf(t, t, t))) return CallAction.Pon
            }
        }
        if (style.call >= 0 || style.bigHand) for (ch in opt.chi) {
            val rest = p.hand - ch.toSet()
            val after = Shanten.calc(Tiles.counts(rest), m + 1)
            if (!canPush(after)) continue
            val meldTypes = (ch + opt.tile).map { Tiles.type(it) }
            // 큰손형은 1샹텐 이내일 때만 치
            if (style.bigHand && after > 1) continue
            if (after < cur && pathOk(rest, meldTypes)) return CallAction.Chi(ch)
        }
        return CallAction.Pass
    }

    /** 경계할 상대: 리치 + (어려움·수비형) 울어서 텐파이가 의심되는 상대 */
    internal fun threats(g: Game, me: Int): List<PlayerState> = g.players.filter {
        it.seat != me && (it.riichi || ((level >= 2 || style.fold > 0) && looksTenpaiOpen(it)))
    }

    /** 혼일색으로 갈 수 있는 주 색 (없으면 -1): 그 색 + 자패가 10장 이상 */
    internal fun flushSuit(p: PlayerState): Int {
        val types = p.hand.map { Tiles.type(it) } + p.melds.flatMap { m -> m.tiles.map { Tiles.type(it) } }
        val honors = types.count { it >= 27 }
        val best = (0..2).maxBy { s -> types.count { it < 27 && it / 9 == s } }
        val inSuit = types.count { it < 27 && it / 9 == best }
        val meldsOk = p.melds.all { m -> m.tiles.all { Tiles.type(it) >= 27 || Tiles.type(it) / 9 == best } }
        return if (inSuit + honors >= 10 && meldsOk) best else -1
    }

    /**
     * 성격별로 남기고 싶은 패면 1 (같은 샹텐이면 유효패 수보다 우선)
     * 큰손형: 혼일색 색·자패·도라 / 스피드형: 2~8 수패와 역패
     */
    internal fun styleKey(g: Game, me: Int, t: Int, id: Int): Int {
        if (style.bigHand) {
            val doras = g.doraIndicators.map { Tiles.doraFromIndicator(Tiles.type(it)) }
            if (t in doras || Tiles.isRed(id)) return 1
            val fs = flushSuit(g.players[me])
            if (fs >= 0 && (t >= 27 || t / 9 == fs)) return 1
            return 0
        }
        if (style.speed) return if (Tiles.isSimple(t) || isYakuhai(g, me, t)) 1 else 0
        return 0
    }

    /** 울어도 혼일색(또는 역패)으로 역을 만들 수 있는지 */
    private fun flushPath(p: PlayerState, restHand: List<Int>, newMeld: List<Int>): Boolean {
        val types = restHand.map { Tiles.type(it) } + p.melds.flatMap { m -> m.tiles.map { Tiles.type(it) } } + newMeld
        val suitCount = types.filter { it < 27 }.groupingBy { it / 9 }.eachCount()
        if (suitCount.isEmpty()) return true
        val main = suitCount.maxBy { it.value }.key
        val off = types.count { it < 27 && it / 9 != main }
        val meldOk = (newMeld + p.melds.flatMap { m -> m.tiles.map { Tiles.type(it) } }).all { it >= 27 || it / 9 == main }
        return off <= 1 && meldOk
    }

    private fun looksTenpaiOpen(p: PlayerState): Boolean {
        val open = p.melds.count { it.isOpen }
        return open >= 3 || (open >= 2 && p.pond.size >= 9)
    }

    /** 대략적인 손 가치: 도라 + 적도라 + 역패 울기 수 */
    private fun handValue(g: Game, p: PlayerState): Int {
        val doras = g.doraIndicators.map { Tiles.doraFromIndicator(Tiles.type(it)) }
        val all = p.hand + p.melds.flatMap { it.tiles }
        var v = all.count { Tiles.type(it) in doras } + all.count { Tiles.isRed(it) }
        v += p.melds.count { it.type != MeldType.CHI && isYakuhai(g, p.seat, it.base) }
        return v
    }

    /** 오라스 판단: 1 = 1등 굳히기(지키기), -1 = 꼴찌 탈출(밀기), 0 = 보통 */
    private fun stance(g: Game, me: Int): Int {
        val allLast = g.roundWind >= g.lastWind && g.roundNumber == 3
        if (!allLast) return 0
        val rank = g.ranking()
        val myScore = g.players[me].score
        return when {
            rank[0] == me && myScore - g.players[rank[1]].score >= 8000 -> 1
            rank[3] == me -> -1
            else -> 0
        }
    }

    private fun isYakuhai(g: Game, me: Int, t: Int) = Tiles.isDragon(t) || t == g.seatWind(me) || t == g.roundWind

    /** 울어도 탕야오/혼일색으로 역을 만들 수 있을지 대략 판단 */
    private fun yakuPath(p: PlayerState, restHand: List<Int>, newMeld: List<Int>): Boolean {
        val types = restHand.map { Tiles.type(it) } + p.melds.flatMap { m -> m.tiles.map { Tiles.type(it) } } + newMeld
        val nonSimple = types.count { !Tiles.isSimple(it) }
        if (nonSimple <= 1 && newMeld.all { Tiles.isSimple(it) } && p.melds.all { m -> m.tiles.all { Tiles.isSimple(Tiles.type(it)) } }) return true
        val suitCount = types.filter { it < 27 }.groupingBy { it / 9 }.eachCount()
        if (suitCount.isEmpty()) return true
        val main = suitCount.maxBy { it.value }.key
        val off = types.count { it < 27 && it / 9 != main }
        val meldOk = (newMeld + p.melds.flatMap { m -> m.tiles.map { Tiles.type(it) } }).all { it >= 27 || it / 9 == main }
        return off <= 1 && meldOk
    }

    internal fun visibleCounts(g: Game, me: Int): IntArray {
        val v = IntArray(34)
        for (id in g.players[me].hand) v[Tiles.type(id)]++
        for (pl in g.players) {
            for (pt in pl.pond) if (!pt.called) v[Tiles.type(pt.id)]++
            for (m in pl.melds) for (id in m.tiles) v[Tiles.type(id)]++
        }
        for (id in g.doraIndicators) v[Tiles.type(id)]++
        return v
    }

    internal fun ukeire(c: IntArray, m: Int, s: Int, visible: IntArray): Int {
        var u = 0
        for (t in 0 until 34) {
            val left = 4 - visible[t]
            if (left <= 0) continue
            c[t]++
            if (Shanten.calc(c, m) < s) u += left
            c[t]--
        }
        return u
    }

    /** 낮을수록 먼저 버림 */
    internal fun tileValue(g: Game, me: Int, t: Int, id: Int, restCounts: IntArray): Int {
        val doras = g.doraIndicators.map { Tiles.doraFromIndicator(Tiles.type(it)) }
        var v = when {
            Tiles.isHonor(t) -> if (isYakuhai(g, me, t)) 2 else 0
            Tiles.isTerminal(t) -> 3
            t % 9 == 1 || t % 9 == 7 -> 5
            else -> 6
        }
        // 주변 패와 연결되어 있으면 가치 상승
        if (t < 27) {
            for (d in -2..2) {
                if (d == 0) continue
                val n = t + d
                if (n / 9 == t / 9 && n in 0..26 && restCounts[n] > 0) v += if (d == 1 || d == -1) 2 else 1
            }
        }
        if (restCounts[t] > 0) v += 3
        if (t in doras) v += 4
        if (Tiles.isRed(id)) v += 4
        return v
    }

    internal fun danger(g: Game, id: Int, threats: List<PlayerState>, visible: IntArray): Int {
        val t = Tiles.type(id)
        var worst = 0
        for (r in threats) {
            val safe = r.discardTypes + r.safeTypes
            val d = when {
                t in safe -> 0
                Tiles.isHonor(t) -> when {
                    visible[t] >= 3 -> 1
                    visible[t] == 2 -> 3
                    else -> 6
                }
                else -> {
                    val n = t % 9
                    val lowSafe = n >= 3 && (t - 3) in safe
                    val highSafe = n <= 5 && (t + 3) in safe
                    val suji = when {
                        n <= 2 -> highSafe
                        n >= 6 -> lowSafe
                        else -> lowSafe && highSafe
                    }
                    when {
                        suji -> if (Tiles.isTerminal(t)) 2 else 4
                        Tiles.isTerminal(t) -> 6
                        n == 1 || n == 7 -> 8
                        else -> 10
                    }
                }
            }
            worst = maxOf(worst, d)
        }
        return worst
    }
}
