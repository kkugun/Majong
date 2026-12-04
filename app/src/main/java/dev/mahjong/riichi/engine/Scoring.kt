package dev.mahjong.riichi.engine

enum class MeldType { CHI, PON, MINKAN, ANKAN, KAKAN }

data class Meld(val type: MeldType, val tiles: List<Int>, val called: Int = -1, val from: Int = -1) {
    val base: Int get() = tiles.minOf { Tiles.type(it) }
    val isOpen: Boolean get() = type != MeldType.ANKAN
    val isKan: Boolean get() = type == MeldType.MINKAN || type == MeldType.ANKAN || type == MeldType.KAKAN
}

data class Yaku(val name: String, val han: Int, val yakuman: Int = 0)

data class WinContext(
    val concealed: List<Int>, // 화료패 포함
    val melds: List<Meld>,
    val winTile: Int,
    val tsumo: Boolean,
    val seatWind: Int,
    val roundWind: Int,
    val riichi: Boolean = false,
    val doubleRiichi: Boolean = false,
    val ippatsu: Boolean = false,
    val haitei: Boolean = false,
    val houtei: Boolean = false,
    val rinshan: Boolean = false,
    val chankan: Boolean = false,
    val tenhou: Boolean = false,
    val chiihou: Boolean = false,
    val doraIndicators: List<Int> = emptyList(),
    val uraIndicators: List<Int> = emptyList(),
)

data class WinResult(
    val yaku: List<Yaku>,
    val han: Int,      // 역 판수 (도라 제외)
    val fu: Int,
    val dora: Int,
    val aka: Int,
    val ura: Int,
    val yakuman: Int,
    val basic: Int,    // 기본점
) {
    val totalHan: Int get() = han + dora + aka + ura
    val limitName: String
        get() = when {
            yakuman > 1 -> "${yakuman}배 역만"
            yakuman == 1 -> "역만"
            totalHan >= 13 -> "헤아림 역만"
            basic >= 6000 -> "삼배만"
            basic >= 4000 -> "배만"
            basic >= 3000 -> "하네만"
            basic >= 2000 -> "만관"
            else -> ""
        }
}

object Scoring {
    fun ceil100(x: Int) = (x + 99) / 100 * 100

    private data class Grp(val isSeq: Boolean, val tile: Int)
    private data class Decomp(val pair: Int, val groups: List<Grp>)
    private enum class Wait { TANKI, SHANPON, KANCHAN, PENCHAN, RYANMEN }
    private data class WA(val kind: Wait, val groupIndex: Int)
    private class S(val seq: Boolean, val tile: Int, val open: Boolean, val kan: Boolean, val concealedTriplet: Boolean)

    private val GREEN = setOf(19, 20, 21, 23, 25, Tiles.HATSU)

    fun evaluate(ctx: WinContext): WinResult? {
        val c = Tiles.counts(ctx.concealed)
        if (Shanten.calc(c, ctx.melds.size) != -1) return null
        val w = Tiles.type(ctx.winTile)
        val menzen = ctx.melds.all { it.type == MeldType.ANKAN }
        val allIds = ctx.concealed + ctx.melds.flatMap { it.tiles }
        val allTypes = allIds.map { Tiles.type(it) }

        var dora = 0
        for (ind in ctx.doraIndicators) {
            val d = Tiles.doraFromIndicator(Tiles.type(ind)); dora += allTypes.count { it == d }
        }
        val aka = allIds.count { Tiles.isRed(it) }
        var ura = 0
        if (ctx.riichi) for (ind in ctx.uraIndicators) {
            val d = Tiles.doraFromIndicator(Tiles.type(ind)); ura += allTypes.count { it == d }
        }

        val candidates = mutableListOf<WinResult>()

        // 국사무쌍
        if (ctx.melds.isEmpty() && Shanten.kokushi(c) == -1) {
            val y = situationalYakuman(ctx)
            y += Yaku("국사무쌍", 0, 1)
            make(y, 0, 0, 0, 0)?.let { candidates += it }
        }
        // 치또이츠
        if (ctx.melds.isEmpty() && Shanten.chiitoi(c) == -1) {
            val ym = situationalYakuman(ctx)
            if (allTypes.all { Tiles.isHonor(it) }) ym += Yaku("자일색", 0, 1)
            if (ym.isNotEmpty()) make(ym, 0, 0, 0, 0)?.let { candidates += it }
            else {
                val y = situational(ctx, menzen)
                y += Yaku("치또이츠", 2)
                if (allTypes.all { Tiles.isSimple(it) }) y += Yaku("탕야오", 1)
                if (allTypes.all { Tiles.isYaochu(it) }) y += Yaku("혼노두", 2)
                flush(allTypes, menzen)?.let { y += it }
                make(y, 25, dora, aka, ura)?.let { candidates += it }
            }
        }
        // 일반형
        for (d in decompose(c)) for (wa in waitAssignments(d, w)) {
            normal(ctx, d, wa, menzen, allTypes, dora, aka, ura)?.let { candidates += it }
        }

        return candidates.maxWithOrNull(compareBy<WinResult>({ it.basic }, { it.han }, { it.fu }))
    }

    private fun make(y: List<Yaku>, fu: Int, dora: Int, aka: Int, ura: Int): WinResult? {
        val ym = y.sumOf { it.yakuman }
        if (ym > 0) return WinResult(y.filter { it.yakuman > 0 }, 0, 0, 0, 0, 0, ym, 8000 * ym)
        val han = y.sumOf { it.han }
        if (han == 0) return null
        val total = han + dora + aka + ura
        val basic = when {
            total >= 13 -> 8000
            total >= 11 -> 6000
            total >= 8 -> 4000
            total >= 6 -> 3000
            total >= 5 -> 2000
            else -> minOf(2000, fu * (1 shl (2 + total)))
        }
        return WinResult(y, han, fu, dora, aka, ura, 0, basic)
    }

    private fun situational(ctx: WinContext, menzen: Boolean): MutableList<Yaku> {
        val y = mutableListOf<Yaku>()
        if (ctx.doubleRiichi) y += Yaku("더블 리치", 2) else if (ctx.riichi) y += Yaku("리치", 1)
        if (ctx.ippatsu) y += Yaku("일발", 1)
        if (menzen && ctx.tsumo) y += Yaku("멘젠쯔모", 1)
        if (ctx.haitei) y += Yaku("해저로월", 1)
        if (ctx.houtei) y += Yaku("하저로어", 1)
        if (ctx.rinshan) y += Yaku("영상개화", 1)
        if (ctx.chankan) y += Yaku("창깡", 1)
        return y
    }

    private fun situationalYakuman(ctx: WinContext): MutableList<Yaku> {
        val y = mutableListOf<Yaku>()
        if (ctx.tenhou) y += Yaku("천화", 0, 1)
        if (ctx.chiihou) y += Yaku("지화", 0, 1)
        return y
    }

    private fun flush(allTypes: List<Int>, menzen: Boolean): Yaku? {
        val suits = allTypes.filter { it < 27 }.map { it / 9 }.toSet()
        if (suits.size != 1) return null
        val honors = allTypes.any { it >= 27 }
        return if (honors) Yaku("혼일색", if (menzen) 3 else 2) else Yaku("청일색", if (menzen) 6 else 5)
    }

    private fun decompose(c: IntArray): List<Decomp> {
        val res = mutableListOf<Decomp>()
        val cc = c.copyOf()
        for (p in 0 until 34) if (cc[p] >= 2) {
            cc[p] -= 2
            rec(cc, 0, mutableListOf(), p, res)
            cc[p] += 2
        }
        return res
    }

    private fun rec(c: IntArray, start: Int, groups: MutableList<Grp>, pair: Int, res: MutableList<Decomp>) {
        var i = start
        while (i < 34 && c[i] == 0) i++
        if (i == 34) {
            res += Decomp(pair, groups.toList()); return
        }
        if (c[i] >= 3) {
            c[i] -= 3; groups += Grp(false, i)
            rec(c, i, groups, pair, res)
            groups.removeAt(groups.size - 1); c[i] += 3
        }
        if (i < 27 && i % 9 <= 6 && c[i + 1] > 0 && c[i + 2] > 0) {
            c[i]--; c[i + 1]--; c[i + 2]--; groups += Grp(true, i)
            rec(c, i, groups, pair, res)
            groups.removeAt(groups.size - 1); c[i]++; c[i + 1]++; c[i + 2]++
        }
    }

    private fun waitAssignments(d: Decomp, w: Int): List<WA> {
        val r = mutableListOf<WA>()
        if (d.pair == w) r += WA(Wait.TANKI, -1)
        d.groups.forEachIndexed { i, g ->
            if (!g.isSeq) {
                if (g.tile == w) r += WA(Wait.SHANPON, i)
            } else if (w >= g.tile && w <= g.tile + 2) {
                val pos = w - g.tile
                val k = when {
                    pos == 1 -> Wait.KANCHAN
                    pos == 0 && g.tile % 9 == 6 -> Wait.PENCHAN
                    pos == 2 && g.tile % 9 == 0 -> Wait.PENCHAN
                    else -> Wait.RYANMEN
                }
                r += WA(k, i)
            }
        }
        return r
    }

    private fun normal(
        ctx: WinContext, d: Decomp, wa: WA, menzen: Boolean, allTypes: List<Int>,
        dora: Int, aka: Int, ura: Int,
    ): WinResult? {
        val sets = mutableListOf<S>()
        for (m in ctx.melds) sets += when (m.type) {
            MeldType.CHI -> S(true, m.base, true, false, false)
            MeldType.PON -> S(false, m.base, true, false, false)
            MeldType.MINKAN, MeldType.KAKAN -> S(false, m.base, true, true, false)
            MeldType.ANKAN -> S(false, m.base, false, true, true)
        }
        d.groups.forEachIndexed { i, g ->
            val ronTriplet = !g.isSeq && !ctx.tsumo && wa.groupIndex == i && wa.kind == Wait.SHANPON
            sets += S(g.isSeq, g.tile, ronTriplet, false, !g.isSeq && !ronTriplet)
        }
        val pair = d.pair
        val seqs = sets.filter { it.seq }
        val trips = sets.filter { !it.seq }
        val seat = ctx.seatWind
        val round = ctx.roundWind
        fun yakuhaiCount(t: Int) = (if (Tiles.isDragon(t)) 1 else 0) + (if (t == seat) 1 else 0) + (if (t == round) 1 else 0)

        // ---- 역만 ----
        val ym = situationalYakuman(ctx)
        val concealedTrips = trips.count { it.concealedTriplet }
        val dragonTrips = trips.count { Tiles.isDragon(it.tile) }
        val windTrips = trips.count { Tiles.isWind(it.tile) }
        val kans = trips.count { it.kan }
        if (concealedTrips == 4) ym += Yaku("스안커", 0, 1)
        if (dragonTrips == 3) ym += Yaku("대삼원", 0, 1)
        if (windTrips == 4) ym += Yaku("대사희", 0, 1)
        else if (windTrips == 3 && Tiles.isWind(pair)) ym += Yaku("소사희", 0, 1)
        if (allTypes.all { Tiles.isHonor(it) }) ym += Yaku("자일색", 0, 1)
        if (allTypes.all { Tiles.isTerminal(it) }) ym += Yaku("청노두", 0, 1)
        if (allTypes.all { it in GREEN }) ym += Yaku("녹일색", 0, 1)
        if (kans == 4) ym += Yaku("스깡쯔", 0, 1)
        if (menzen && ctx.melds.isEmpty()) {
            val suits = allTypes.map { it / 9 }.toSet()
            if (suits.size == 1 && allTypes[0] < 27) {
                val s = allTypes[0] / 9
                val c = Tiles.counts(ctx.concealed)
                val n = IntArray(9) { c[s * 9 + it] }
                if (n[0] >= 3 && n[8] >= 3 && (1..7).all { n[it] >= 1 }) ym += Yaku("구련보등", 0, 1)
            }
        }
        if (ym.isNotEmpty()) return make(ym, 0, 0, 0, 0)

        // ---- 일반 역 ----
        val y = situational(ctx, menzen)
        val pinfu = menzen && sets.all { it.seq } && yakuhaiCount(pair) == 0 && wa.kind == Wait.RYANMEN
        if (pinfu) y += Yaku("핑후", 1)
        if (allTypes.all { Tiles.isSimple(it) }) y += Yaku("탕야오", 1)
        for (tr in trips) {
            val t = tr.tile
            if (Tiles.isDragon(t)) y += Yaku("역패 ${Tiles.name(t)}", 1)
            if (t == seat) y += Yaku("자풍패 ${Tiles.name(t)}", 1)
            if (t == round) y += Yaku("장풍패 ${Tiles.name(t)}", 1)
        }
        if (menzen) {
            val seqCount = seqs.groupingBy { it.tile }.eachCount()
            val peikou = seqCount.values.sumOf { it / 2 }
            if (peikou == 2) y += Yaku("량페코", 3) else if (peikou == 1) y += Yaku("이페코", 1)
        }
        val seqTiles = seqs.map { it.tile }.toSet()
        val tripTiles = trips.map { it.tile }.toSet()
        if ((0..6).any { it in seqTiles && it + 9 in seqTiles && it + 18 in seqTiles })
            y += Yaku("삼색동순", if (menzen) 2 else 1)
        if ((0..2).any { s -> s * 9 in seqTiles && s * 9 + 3 in seqTiles && s * 9 + 6 in seqTiles })
            y += Yaku("일기통관", if (menzen) 2 else 1)
        if ((0..8).any { it in tripTiles && it + 9 in tripTiles && it + 18 in tripTiles })
            y += Yaku("삼색동각", 2)
        if (seqs.isEmpty()) y += Yaku("또이또이", 2)
        if (concealedTrips == 3) y += Yaku("산안커", 2)
        if (kans == 3) y += Yaku("산깡쯔", 2)
        if (dragonTrips == 2 && Tiles.isDragon(pair)) y += Yaku("소삼원", 2)
        if (allTypes.all { Tiles.isYaochu(it) }) y += Yaku("혼노두", 2)
        val outside = Tiles.isYaochu(pair) && sets.all { s ->
            if (s.seq) s.tile % 9 == 0 || s.tile % 9 == 6 else Tiles.isYaochu(s.tile)
        }
        if (outside && seqs.isNotEmpty()) {
            if (allTypes.any { Tiles.isHonor(it) }) y += Yaku("찬타", if (menzen) 2 else 1)
            else y += Yaku("준찬타", if (menzen) 3 else 2)
        }
        flush(allTypes, menzen)?.let { y += it }

        // ---- 부수 ----
        val fu: Int = if (pinfu) {
            if (ctx.tsumo) 20 else 30
        } else {
            var f = 20
            if (menzen && !ctx.tsumo) f += 10
            if (ctx.tsumo) f += 2
            for (s in trips) {
                var v = 2
                if (Tiles.isYaochu(s.tile)) v *= 2
                if (!s.open) v *= 2
                if (s.kan) v *= 4
                f += v
            }
            f += 2 * yakuhaiCount(pair)
            if (wa.kind == Wait.KANCHAN || wa.kind == Wait.PENCHAN || wa.kind == Wait.TANKI) f += 2
            f = (f + 9) / 10 * 10
            if (f == 20) 30 else f
        }
        return make(y, fu, dora, aka, ura)
    }
}
