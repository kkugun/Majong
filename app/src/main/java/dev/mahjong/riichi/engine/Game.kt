package dev.mahjong.riichi.engine

import kotlin.random.Random

data class PondTile(val id: Int, val riichi: Boolean, val tsumogiri: Boolean, var called: Boolean = false)

class PlayerState(val seat: Int, val name: String) {
    var score = 25000
    val hand = mutableListOf<Int>()
    val melds = mutableListOf<Meld>()
    val pond = mutableListOf<PondTile>()
    val discardTypes = mutableSetOf<Int>()   // 후리텐 판정용 (울려간 패 포함)
    val safeTypes = mutableSetOf<Int>()      // 이 사람 리치 이후 누군가 버린 패
    var riichi = false
    var doubleRiichi = false
    var ippatsu = false
    var tempFuriten = false
    var riichiFuriten = false
    var drawn = -1
    var firstTurnDone = false
    var forbidden: Set<Int> = emptySet()     // 쿠이카에 금지
    val menzen: Boolean get() = melds.all { it.type == MeldType.ANKAN }

    fun resetHand() {
        hand.clear(); melds.clear(); pond.clear(); discardTypes.clear(); safeTypes.clear()
        riichi = false; doubleRiichi = false; ippatsu = false
        tempFuriten = false; riichiFuriten = false
        drawn = -1; firstTurnDone = false; forbidden = emptySet()
    }
}

sealed class TurnAction {
    data object Tsumo : TurnAction()
    data class Discard(val id: Int, val riichi: Boolean = false) : TurnAction()
    data class Kan(val type: MeldType, val tileType: Int) : TurnAction()
    /** 구종구패 유국 선언 */
    data object Kyuushu : TurnAction()
}

data class TurnOptions(
    val canTsumo: Boolean,
    val discardable: List<Int>,
    val riichiDiscards: List<Int>,
    val kans: List<Pair<MeldType, Int>>,
    val inRiichi: Boolean,
    val drawn: Int,
    val canKyuushu: Boolean = false,
)

sealed class CallAction {
    data object Pass : CallAction()
    data object Ron : CallAction()
    data object Pon : CallAction()
    data object Kan : CallAction()
    data class Chi(val ids: List<Int>) : CallAction()
}

data class CallOptions(
    val tile: Int,
    val from: Int,
    val canRon: Boolean,
    val canPon: Boolean,
    val canKan: Boolean,
    val chi: List<List<Int>>,
    val chankan: Boolean = false,
) {
    val any: Boolean get() = canRon || canPon || canKan || chi.isNotEmpty()
}

class WinInfo(
    val winner: Int, val from: Int, val hand: List<Int>, val melds: List<Meld>, val winTile: Int,
    val result: WinResult, val deltas: IntArray, val dora: List<Int>, val ura: List<Int>,
)

/** reason != null 이면 도중유국(구종구패 등). nagashi = 유국만관 달성자 */
class DrawInfo(val tenpai: List<Boolean>, val deltas: IntArray, val reason: String? = null, val nagashi: List<Int> = emptyList())

/** 국 시작 시점 상태 (이어하기용) */
data class GameStart(
    val roundWind: Int, val roundNumber: Int, val dealer: Int,
    val honba: Int, val sticks: Int, val scores: List<Int>,
)

sealed class GameEvent {
    data object HandStart : GameEvent()
    data class Drew(val p: Int) : GameEvent()
    data class Discarded(val p: Int, val id: Int, val riichi: Boolean) : GameEvent()
    data class Called(val p: Int, val meld: Meld) : GameEvent()
    data class Won(val info: WinInfo) : GameEvent()
    data class Exhausted(val info: DrawInfo) : GameEvent()
    data class GameOver(val ranking: List<Int>) : GameEvent()
}

interface Agent {
    suspend fun turn(g: Game, me: Int, opt: TurnOptions): TurnAction
    suspend fun call(g: Game, me: Int, opt: CallOptions): CallAction
}

interface Observer {
    suspend fun event(g: Game, e: GameEvent)
}

class Game(
    private val agents: List<Agent>,
    private val observer: Observer,
    names: List<String>,
    val hanchan: Boolean,
    private val rng: Random = Random.Default,
    start: GameStart? = null,
) {
    val players = List(4) { PlayerState(it, names[it]) }
    var roundWind = Tiles.EAST; private set
    var roundNumber = 0; private set
    var dealer = 0; private set
    var honba = 0; private set
    var sticks = 0; private set
    var current = 0; private set
    var lastDiscard = -1; private set
    var lastDiscarder = -1; private set

    private var live = mutableListOf<Int>()
    private val rinshan = mutableListOf<Int>()
    private var doraInd = listOf<Int>()
    private var uraInd = listOf<Int>()
    private var doraCount = 1
    private var kanCount = 0
    private var noCalls = true
    private val kanBy = mutableListOf<Int>()

    init {
        if (start != null) {
            roundWind = start.roundWind; roundNumber = start.roundNumber; dealer = start.dealer
            honba = start.honba; sticks = start.sticks
            start.scores.forEachIndexed { i, sc -> players[i].score = sc }
        }
    }

    val lastWind: Int get() = if (hanchan) Tiles.SOUTH else Tiles.EAST
    val wallLeft: Int get() = live.size
    val doraIndicators: List<Int> get() = doraInd.take(doraCount)
    /** 서입(연장) 중인가 */
    val inExtension: Boolean get() = roundWind > lastWind
    fun snapshot() = GameStart(roundWind, roundNumber, dealer, honba, sticks, players.map { it.score })
    fun seatWind(p: Int) = Tiles.EAST + (p - dealer + 4) % 4
    fun roundLabel() = "${Tiles.honorChar(roundWind)}${roundNumber + 1}국"

    private class HandEnd(val renchan: Boolean, val draw: Boolean)

    suspend fun run() {
        while (true) {
            val isLast = roundWind == lastWind && roundNumber == 3
            val end = playHand()
            honba = if (end.draw || end.renchan) honba + 1 else 0
            if (players.any { it.score < 0 }) break
            // 서입 중에는 누군가 30000점 이상이면 바로 종료
            if (inExtension && players.any { it.score >= TARGET }) break
            if (end.renchan) {
                if (isLast) {
                    val top = players.maxOf { it.score }
                    if (top >= TARGET && players[dealer].score == top && players.count { it.score == top } == 1) break
                }
            } else {
                dealer = (dealer + 1) % 4
                roundNumber++
                if (roundNumber == 4) {
                    roundNumber = 0; roundWind++
                }
                // 정규 국 종료: 30000점 넘는 사람이 없으면 다음 바람으로 서입
                if (roundWind > lastWind) {
                    if (players.any { it.score >= TARGET } || roundWind > lastWind + 1 || roundWind > Tiles.NORTH) break
                }
            }
        }
        val ranking = ranking()
        players[ranking[0]].score += sticks * 1000
        sticks = 0
        observer.event(this, GameEvent.GameOver(ranking))
    }

    fun ranking(): List<Int> = (0..3).sortedWith(compareByDescending<Int> { players[it].score }.thenBy { it })

    // ------------------------------------------------------------------ 한 국

    private suspend fun playHand(): HandEnd {
        players.forEach { it.resetHand() }
        val wall = (0 until 136).shuffled(rng).toMutableList()
        val dead = wall.takeLast(14)
        repeat(14) { wall.removeAt(wall.size - 1) }
        doraInd = dead.subList(0, 5).toList()
        uraInd = dead.subList(5, 10).toList()
        rinshan.clear(); rinshan.addAll(dead.subList(10, 14))
        doraCount = 1; kanCount = 0; noCalls = true; kanBy.clear()
        live = wall
        repeat(13) { for (i in 0 until 4) players[(dealer + i) % 4].hand.add(live.removeAt(0)) }
        lastDiscard = -1; lastDiscarder = -1
        current = dealer
        observer.event(this, GameEvent.HandStart)

        var mode = DRAW_NORMAL
        while (true) {
            val p = players[current]
            var rinshanFlag = false
            when (mode) {
                DRAW_NORMAL -> {
                    if (live.isEmpty()) return exhaustive()
                    val t = live.removeAt(0); p.hand.add(t); p.drawn = t
                }
                DRAW_RINSHAN -> { drawRinshan(p); rinshanFlag = true }
                else -> p.drawn = -1
            }
            val afterCall = mode == DRAW_NONE
            observer.event(this, GameEvent.Drew(current))

            // --- 손번 행동 (깡은 반복 가능)
            var discard: TurnAction.Discard
            var opt: TurnOptions
            while (true) {
                opt = turnOptions(p, afterCall, rinshanFlag)
                val act = agents[current].turn(this, current, opt)
                if (act is TurnAction.Tsumo && opt.canTsumo) return settleTsumo(p, rinshanFlag)
                if (act is TurnAction.Kyuushu && opt.canKyuushu) return abortive("구종구패")
                if (act is TurnAction.Kan && opt.kans.contains(act.type to act.tileType)) {
                    val chankan = doKan(p, act)
                    if (chankan != null) return chankan
                    drawRinshan(p); rinshanFlag = true
                    observer.event(this, GameEvent.Drew(current))
                    continue
                }
                discard = if (act is TurnAction.Discard && act.id in opt.discardable) act
                else TurnAction.Discard(if (p.drawn in opt.discardable) p.drawn else opt.discardable.last())
                break
            }

            // --- 타패
            val id = discard.id
            val isRiichi = discard.riichi && id in opt.riichiDiscards
            p.hand.remove(id)
            val tsumogiri = id == p.drawn
            if (p.ippatsu && !isRiichi) p.ippatsu = false
            if (isRiichi) {
                p.riichi = true; p.ippatsu = true
                if (noCalls && !p.firstTurnDone) p.doubleRiichi = true
            }
            p.firstTurnDone = true
            p.tempFuriten = false
            p.forbidden = emptySet()
            p.drawn = -1
            p.pond += PondTile(id, isRiichi, tsumogiri)
            p.discardTypes += Tiles.type(id)
            for (q in players) if (q.riichi && q !== p) q.safeTypes += Tiles.type(id)
            lastDiscard = id; lastDiscarder = current
            observer.event(this, GameEvent.Discarded(current, id, isRiichi))

            // --- 울기/론
            val call = handleCalls(current, id, false)
            if (call is CallRes.Rons) {
                if (isRiichi) { p.riichi = false; p.doubleRiichi = false; p.ippatsu = false }
                if (call.winners.size == 3) return abortive("삼가화")
                return settleRons(call.winners, current, id, false)
            }
            if (isRiichi) { p.score -= 1000; sticks++ }
            abortReason(call == null)?.let { return abortive(it) }
            if (call == null) {
                current = (current + 1) % 4; mode = DRAW_NORMAL; continue
            }
            val q = (call as CallRes.Claim).q
            val a = call.a
            val caller = players[q]
            p.pond.last().called = true
            noCalls = false
            players.forEach { it.ippatsu = false }
            val t = Tiles.type(id)
            val meld: Meld = when (a) {
                is CallAction.Pon -> {
                    val use = caller.hand.filter { Tiles.type(it) == t }.sortedByDescending { Tiles.isRed(it) }.take(2)
                    caller.hand.removeAll(use)
                    caller.forbidden = setOf(t)
                    Meld(MeldType.PON, use + id, id, current)
                }
                is CallAction.Chi -> {
                    caller.hand.removeAll(a.ids)
                    caller.forbidden = kuikae(t, a.ids.map { Tiles.type(it) })
                    Meld(MeldType.CHI, (a.ids + id).sortedBy { Tiles.type(it) }, id, current)
                }
                else -> {
                    val use = caller.hand.filter { Tiles.type(it) == t }
                    caller.hand.removeAll(use)
                    kanCount++; kanBy += q; doraCount = minOf(5, doraCount + 1)
                    Meld(MeldType.MINKAN, use + id, id, current)
                }
            }
            caller.melds += meld
            current = q
            observer.event(this, GameEvent.Called(q, meld))
            mode = if (a is CallAction.Kan) DRAW_RINSHAN else DRAW_NONE
        }
    }

    private fun drawRinshan(p: PlayerState) {
        val t = rinshan.removeAt(0)
        p.hand.add(t); p.drawn = t
        if (live.isNotEmpty()) live.removeAt(live.size - 1)
    }

    /** 깡 처리. 창깡 론이면 그 국의 결과를 반환 */
    private suspend fun doKan(p: PlayerState, act: TurnAction.Kan): HandEnd? {
        val t = act.tileType
        val meld: Meld
        if (act.type == MeldType.ANKAN) {
            val ids = p.hand.filter { Tiles.type(it) == t }
            p.hand.removeAll(ids)
            meld = Meld(MeldType.ANKAN, ids)
            p.melds += meld
        } else {
            val idx = p.melds.indexOfFirst { it.type == MeldType.PON && it.base == t }
            val add = p.hand.first { Tiles.type(it) == t }
            p.hand.remove(add)
            val old = p.melds[idx]
            meld = Meld(MeldType.KAKAN, old.tiles + add, old.called, old.from)
            p.melds[idx] = meld
            observer.event(this, GameEvent.Called(p.seat, meld))
            val r = handleCalls(p.seat, add, true)
            if (r is CallRes.Rons) return if (r.winners.size == 3) abortive("삼가화") else settleRons(r.winners, p.seat, add, true)
        }
        p.drawn = -1
        kanCount++
        kanBy += p.seat
        doraCount = minOf(5, doraCount + 1)
        noCalls = false
        players.forEach { it.ippatsu = false }
        if (act.type == MeldType.ANKAN) observer.event(this, GameEvent.Called(p.seat, meld))
        return null
    }

    private fun kuikae(called: Int, used: List<Int>): Set<Int> {
        val s = mutableSetOf(called)
        val lo = used.min(); val hi = used.max()
        if (lo == called + 1 && called % 9 <= 5) s += called + 3
        if (hi == called - 1 && called % 9 >= 3) s += called - 3
        return s
    }

    // ------------------------------------------------------------------ 선택지

    private fun winCtx(p: PlayerState, winId: Int, tsumo: Boolean, rinshanFlag: Boolean, chankan: Boolean): WinContext {
        val concealed = if (tsumo) p.hand.toList() else p.hand + winId
        val first = noCalls && !p.firstTurnDone && tsumo && !rinshanFlag
        return WinContext(
            concealed = concealed, melds = p.melds.toList(), winTile = winId, tsumo = tsumo,
            seatWind = seatWind(p.seat), roundWind = roundWind,
            riichi = p.riichi, doubleRiichi = p.doubleRiichi, ippatsu = p.ippatsu,
            haitei = tsumo && live.isEmpty() && !rinshanFlag,
            houtei = !tsumo && live.isEmpty() && !chankan,
            rinshan = rinshanFlag, chankan = chankan,
            tenhou = first && p.seat == dealer, chiihou = first && p.seat != dealer,
            doraIndicators = doraIndicators, uraIndicators = uraInd.take(doraCount),
        )
    }

    private fun turnOptions(p: PlayerState, afterCall: Boolean, rinshanFlag: Boolean): TurnOptions {
        if (afterCall) {
            val d = p.hand.filter { Tiles.type(it) !in p.forbidden }.ifEmpty { p.hand.toList() }
            return TurnOptions(false, d, emptyList(), emptyList(), false, -1)
        }
        val m = p.melds.size
        val canTsumo = p.drawn >= 0 && Shanten.calc(Tiles.counts(p.hand), m) == -1 &&
            Scoring.evaluate(winCtx(p, p.drawn, true, rinshanFlag, false)) != null
        val canKan = kanCount < 4 && live.isNotEmpty()
        if (p.riichi) {
            val kans = mutableListOf<Pair<MeldType, Int>>()
            val dt = Tiles.type(p.drawn)
            if (canKan && p.hand.count { Tiles.type(it) == dt } == 4) {
                val before = HandUtil.waits(p.hand - p.drawn, m)
                val after = HandUtil.waits(p.hand.filter { Tiles.type(it) != dt }, m + 1)
                if (before.isNotEmpty() && before == after) kans += MeldType.ANKAN to dt
            }
            return TurnOptions(canTsumo, listOf(p.drawn), emptyList(), kans, true, p.drawn)
        }
        val canKyuushu = noCalls && !p.firstTurnDone && p.drawn >= 0 && !rinshanFlag &&
            (0 until 34).count { t -> Tiles.isYaochu(t) && p.hand.any { Tiles.type(it) == t } } >= 9
        val riichiDiscards = mutableListOf<Int>()
        if (p.menzen && p.score >= 1000 && live.size >= 4) {
            val checked = mutableMapOf<Int, Boolean>()
            for (id in p.hand) {
                val t = Tiles.type(id)
                val ok = checked.getOrPut(t) { Shanten.calc(Tiles.counts(p.hand - id), m) == 0 }
                if (ok) riichiDiscards += id
            }
        }
        val kans = mutableListOf<Pair<MeldType, Int>>()
        if (canKan) {
            val c = Tiles.counts(p.hand)
            for (t in 0 until 34) if (c[t] == 4) kans += MeldType.ANKAN to t
            for (meld in p.melds) if (meld.type == MeldType.PON && c[meld.base] > 0) kans += MeldType.KAKAN to meld.base
        }
        return TurnOptions(canTsumo, p.hand.toList(), riichiDiscards, kans, false, p.drawn, canKyuushu)
    }

    private fun canRon(q: Int, id: Int, chankan: Boolean): Boolean {
        val p = players[q]
        if (p.riichiFuriten || p.tempFuriten) return false
        val waits = HandUtil.waits(p.hand, p.melds.size)
        if (Tiles.type(id) !in waits) return false
        if (waits.any { it in p.discardTypes }) return false
        return Scoring.evaluate(winCtx(p, id, false, false, chankan)) != null
    }

    private fun callOptions(q: Int, from: Int, id: Int, chankan: Boolean): CallOptions {
        val p = players[q]
        val t = Tiles.type(id)
        val ron = canRon(q, id, chankan)
        if (chankan) return CallOptions(id, from, ron, false, false, emptyList(), true)
        val allowed = !p.riichi && live.isNotEmpty()
        val cnt = p.hand.count { Tiles.type(it) == t }
        val canPon = allowed && cnt >= 2 && p.hand.any { Tiles.type(it) != t }
        val canKan = allowed && cnt >= 3 && kanCount < 4
        val chi = mutableListOf<List<Int>>()
        if (allowed && q == (from + 1) % 4 && t < 27) {
            val base = t / 9 * 9
            for ((a, b) in listOf(t - 2 to t - 1, t - 1 to t + 1, t + 1 to t + 2)) {
                if (a < base || b > base + 8) continue
                val ia = p.hand.filter { Tiles.type(it) == a }.maxByOrNull { if (Tiles.isRed(it)) 1 else 0 } ?: continue
                val ib = p.hand.filter { Tiles.type(it) == b }.maxByOrNull { if (Tiles.isRed(it)) 1 else 0 } ?: continue
                val forb = kuikae(t, listOf(a, b))
                val rest = p.hand - ia - ib
                if (rest.any { Tiles.type(it) !in forb }) chi += listOf(ia, ib)
            }
        }
        return CallOptions(id, from, ron, canPon, canKan, chi)
    }

    private sealed class CallRes {
        /** 론한 사람들 (선하가 가까운 순) */
        class Rons(val winners: List<Int>) : CallRes()
        class Claim(val q: Int, val a: CallAction) : CallRes()
    }

    private suspend fun handleCalls(from: Int, id: Int, chankan: Boolean): CallRes? {
        val t = Tiles.type(id)
        val responses = mutableListOf<Pair<Int, CallAction>>()
        val rons = mutableListOf<Int>()
        for (k in 1..3) {
            val q = (from + k) % 4
            val p = players[q]
            val completes = t in HandUtil.waits(p.hand, p.melds.size)
            val opt = callOptions(q, from, id, chankan)
            if (!opt.any) {
                if (completes) passedWin(p)
                continue
            }
            val a = validate(agents[q].call(this, q, opt), opt)
            if (a is CallAction.Ron) { rons += q; continue }
            if (completes) passedWin(p)
            if (a != CallAction.Pass) responses += q to a
        }
        if (rons.isNotEmpty()) return CallRes.Rons(rons)
        if (chankan) return null
        val claim = responses.firstOrNull { it.second is CallAction.Pon || it.second is CallAction.Kan }
            ?: responses.firstOrNull { it.second is CallAction.Chi }
            ?: return null
        return CallRes.Claim(claim.first, claim.second)
    }

    /** 타패 후 도중유국 판정 */
    private fun abortReason(noCall: Boolean): String? {
        if (players.all { it.riichi }) return "사가리치"
        if (kanCount >= 4 && kanBy.distinct().size > 1) return "사개깡"
        if (noCall && noCalls && players.all { it.pond.size == 1 }) {
            val t = Tiles.type(players[0].pond[0].id)
            if (Tiles.isWind(t) && players.all { Tiles.type(it.pond[0].id) == t }) return "사풍연타"
        }
        return null
    }

    private suspend fun abortive(reason: String): HandEnd {
        observer.event(this, GameEvent.Exhausted(DrawInfo(List(4) { false }, IntArray(4), reason)))
        return HandEnd(true, true)
    }

    private fun passedWin(p: PlayerState) {
        p.tempFuriten = true
        if (p.riichi) p.riichiFuriten = true
    }

    private fun validate(a: CallAction, o: CallOptions): CallAction = when (a) {
        CallAction.Ron -> if (o.canRon) a else CallAction.Pass
        CallAction.Pon -> if (o.canPon) a else CallAction.Pass
        CallAction.Kan -> if (o.canKan) a else CallAction.Pass
        is CallAction.Chi -> if (o.chi.contains(a.ids)) a else CallAction.Pass
        CallAction.Pass -> a
    }

    // ------------------------------------------------------------------ 정산

    private suspend fun settleTsumo(p: PlayerState, rinshanFlag: Boolean): HandEnd {
        val r = Scoring.evaluate(winCtx(p, p.drawn, true, rinshanFlag, false))!!
        val deltas = IntArray(4)
        val isDealer = p.seat == dealer
        for (q in 0..3) if (q != p.seat) {
            val pay = if (isDealer || q == dealer) Scoring.ceil100(r.basic * 2) else Scoring.ceil100(r.basic)
            val total = pay + honba * 100
            deltas[q] -= total; deltas[p.seat] += total
        }
        deltas[p.seat] += sticks * 1000
        sticks = 0
        for (q in 0..3) players[q].score += deltas[q]
        val info = WinInfo(
            p.seat, -1, p.hand.toList(), p.melds.toList(), p.drawn, r, deltas,
            doraIndicators, if (p.riichi) uraInd.take(doraCount) else emptyList(),
        )
        observer.event(this, GameEvent.Won(info))
        return HandEnd(isDealer, false)
    }

    /** 론 정산 (더블론 포함). 본장은 각자, 공탁은 선하가 가까운 사람에게 */
    private suspend fun settleRons(winners: List<Int>, from: Int, id: Int, chankan: Boolean): HandEnd {
        // 먼저 모두의 결과를 계산 (점수 변동 전 상태 기준)
        val results = winners.map { Scoring.evaluate(winCtx(players[it], id, false, false, chankan))!! }
        // 론 당한 패는 강에서 표시만 흐리게
        players[from].pond.lastOrNull()?.let { if (it.id == id) it.called = true }
        var renchan = false
        winners.forEachIndexed { i, winner ->
            val p = players[winner]
            val r = results[i]
            val deltas = IntArray(4)
            val isDealer = winner == dealer
            if (isDealer) renchan = true
            val pay = Scoring.ceil100(r.basic * if (isDealer) 6 else 4) + honba * 300
            deltas[from] -= pay
            deltas[winner] += pay + if (i == 0) sticks * 1000 else 0
            if (i == 0) sticks = 0
            for (q in 0..3) players[q].score += deltas[q]
            val info = WinInfo(
                winner, from, p.hand + id, p.melds.toList(), id, r, deltas,
                doraIndicators, if (p.riichi) uraInd.take(doraCount) else emptyList(),
            )
            observer.event(this, GameEvent.Won(info))
        }
        return HandEnd(renchan, false)
    }

    private suspend fun exhaustive(): HandEnd {
        val tenpai = players.map { Shanten.calc(Tiles.counts(it.hand), it.melds.size) == 0 }
        val k = tenpai.count { it }
        val deltas = IntArray(4)
        // 유국만관: 버린 패가 전부 요구패이고 하나도 울려가지 않음
        val nagashi = players.filter { p ->
            p.pond.isNotEmpty() && p.pond.all { Tiles.isYaochu(Tiles.type(it.id)) && !it.called }
        }.map { it.seat }
        if (nagashi.isNotEmpty()) {
            for (n in nagashi) for (q in 0..3) if (q != n) {
                val pay = if (n == dealer || q == dealer) 4000 else 2000
                deltas[q] -= pay; deltas[n] += pay
            }
        } else if (k in 1..3) for (q in 0..3) deltas[q] = if (tenpai[q]) 3000 / k else -3000 / (4 - k)
        for (q in 0..3) players[q].score += deltas[q]
        observer.event(this, GameEvent.Exhausted(DrawInfo(tenpai, deltas, null, nagashi)))
        return HandEnd(tenpai[dealer], true)
    }

    companion object {
        private const val DRAW_NORMAL = 0
        private const val DRAW_RINSHAN = 1
        private const val DRAW_NONE = 2
        const val TARGET = 30000
    }
}
