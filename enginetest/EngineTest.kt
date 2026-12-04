import dev.mahjong.riichi.engine.*
import kotlin.coroutines.*
import kotlin.random.Random

fun <T> runSync(block: suspend () -> T): T {
    var r: Result<T>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { r = it })
    return r!!.getOrThrow()
}

/** "123m456p0s11z" -> 패 ID 목록 (0 = 적5, z: 1-7 = 동남서북백발중) */
fun parse(s: String): List<Int> {
    val used = IntArray(34)
    val out = mutableListOf<Int>()
    val digits = mutableListOf<Char>()
    for (ch in s) {
        if (ch.isDigit()) { digits += ch; continue }
        val base = when (ch) { 'm' -> 0; 'p' -> 9; 's' -> 18; 'z' -> 27; else -> error("bad") }
        for (d in digits) {
            if (d == '0') { out += (base + 4) * 4; continue }
            val t = base + (d - '1')
            used[t]++
            out += t * 4 + used[t] % 4 // copy 1,2,3,0
        }
        digits.clear()
    }
    return out
}

var fails = 0
fun check(name: String, cond: Boolean, info: Any? = null) {
    if (!cond) { fails++; println("FAIL: $name  $info") } else println("ok  : $name")
}

fun ev(hand: String, win: String, tsumo: Boolean, seat: Int = Tiles.SOUTH, round: Int = Tiles.EAST, riichi: Boolean = false, melds: List<Meld> = emptyList()): WinResult? {
    val h = parse(hand); val w = parse(win).map { it - 0 }.first().let { id ->
        // 손패와 ID 충돌 방지
        var x = id; while (x in h) x = (x / 4) * 4 + (x % 4 + 1) % 4; x
    }
    return Scoring.evaluate(WinContext(h + w, melds, w, tsumo, seat, round, riichi = riichi))
}

fun main() {
    // ---------------- 샹텐: 가지치기 결과를 무작위 손패로 교차 확인 (치또이/국사 제외 일반형)
    run {
        val rnd = Random(1)
        var bad = 0
        repeat(3000) {
            val ids = (0 until 136).shuffled(rnd).take(13)
            val c = Tiles.counts(ids)
            val s1 = Shanten.normal(c, 0)
            val s2 = bruteNormal(c)
            if (s1 != s2) { bad++; if (bad < 5) println("shanten mismatch ${ids.map { Tiles.name(Tiles.type(it)) }} $s1 vs $s2") }
        }
        check("shanten pruning matches brute force", bad == 0, bad)
    }

    // ---------------- 점수 계산
    // 핑후 쯔모 (자가): 23m 456m 345p 678s 99s + 1m, 20부 2판 → 400/700
    ev("23m456m345p678s99s", "1m", true)!!.let {
        check("pinfu tsumo 20fu 2han", it.fu == 20 && it.han == 2 && it.basic == 320, "${it.yaku} ${it.fu}fu")
    }
    // 핑후 탕야오 론: 23m → 4m 승리 (4m 포함 전부 중장패)
    ev("23m456m345p678s88s", "4m", false)!!.let {
        check("pinfu tanyao ron 30fu 2han = 2000", it.fu == 30 && it.han == 2 && Scoring.ceil100(it.basic * 4) == 2000, "${it.yaku} ${it.fu}")
    }
    // 치또이 리치 론: 25부 3판 → 3200
    ev("1133m5577p22s4466z".let { "1133m5577p22s446z" }, "6z", false, riichi = true).let {
        // 위 손패는 13장: 11 33m 55 77p 22s 44z 6z → 6z 단기
        check("chiitoi riichi 25fu 3han = 3200", it != null && it.fu == 25 && it.han == 3 && Scoring.ceil100(it.basic * 4) == 3200, it)
    }
    // 국사무쌍
    ev("19m19p19s1234567z", "1m", false).let {
        check("kokushi yakuman", it != null && it.yakuman == 1 && it.basic == 8000, it)
    }
    // 역 없음: 깡짱 대기, 울지 않음, 론, 역 없음 → null
    ev("13m456p789p234s99m", "2m", false).let {
        check("no yaku ron -> null", it == null, it)
    }
    // 역패 중 + 샨폰
    ev("777z55m234p678s11s", "5m", false)!!.let {
        check("yakuhai chun ron", it.yaku.any { y -> y.name.startsWith("역패") } && it.han == 1, "${it.yaku} ${it.fu}")
        // 20 + 10(멘젠론) + 중 암각 8 + 5m 명각(론) 2 = 40
        check("fu 40", it.fu == 40, it.fu)
    }
    // 청일색 + 일기통관: 123456789m 11m 234m + ...
    ev("1234567892344m", "4m", false)!!.let {
        check("chinitsu + ittsu", it.yaku.any { y -> y.name == "청일색" } && it.yaku.any { y -> y.name == "일기통관" }, it.yaku)
    }
    // 스안커 쯔모
    ev("111m222p333s444z5z", "5z", true)!!.let {
        check("suuankou", it.yakuman >= 1, it.yaku)
    }
    // 구련보등
    ev("1112345678999m", "5m", false)!!.let {
        check("chuuren", it.yaku.any { y -> y.name == "구련보등" }, it.yaku)
    }
    // 울고 탕야오(쿠이탕) + 30부 1판 → 1000
    run {
        val chi = Meld(MeldType.CHI, parse("234p"), -1, 0)
        val r = ev("567m345s678s5p", "5p", false, melds = listOf(chi))
        // 567m 345s 678s 55p + 5p? → 5p는 암각? 55p+5p = 555p 샨폰 대기가 아님: 손패 10장 + 1
        check("open tanyao", r != null && r.yaku.any { it.name == "탕야오" }, r)
    }
    // 적도라 계산
    ev("23m406m345p678s88s".replace("406m", "406m"), "4m", false).let {
        check("aka dora counted", it != null && it.aka == 1, it)
    }

    // ---------------- 힌트를 그대로 따르는 플레이어 (Advisor 검증용)
    class AdvisorAgent : Agent {
        var hints = 0; var bad = 0; var style = 0
        override suspend fun turn(g: Game, me: Int, opt: TurnOptions): TurnAction {
            val h = Advisor.turn(g, me, opt, style); hints++
            if (h.tsumo) return TurnAction.Tsumo
            if (h.kyuushu) return TurnAction.Kyuushu
            val d = h.discard
            if (d == null) {
                if (!opt.inRiichi) bad++
                return TurnAction.Discard(opt.discardable.first())
            }
            if (d !in opt.discardable) bad++
            if (h.riichi && d !in opt.riichiDiscards) bad++
            return TurnAction.Discard(d, riichi = h.riichi)
        }
        override suspend fun call(g: Game, me: Int, opt: CallOptions): CallAction = Advisor.call(g, me, opt, style).action
    }

    // ---------------- 자동 대국 (난이도 섞어서)
    val obs = object : Observer {
        var wins = 0; var draws = 0; var hands = 0
        val yakuFreq = mutableMapOf<String, Int>()
        val aborts = mutableMapOf<String, Int>()
        var nagashi = 0; var multiRon = 0; var extGames = 0
        var lastWonHandNo = -1; var handNo = 0
        val winsBySeat = IntArray(4)
        var sawExt = false
        override suspend fun event(g: Game, e: GameEvent) {
            when (e) {
                is GameEvent.HandStart -> { hands++; handNo++; if (g.inExtension) sawExt = true }
                is GameEvent.Won -> {
                    wins++; winsBySeat[e.info.winner]++
                    if (lastWonHandNo == handNo) multiRon++
                    lastWonHandNo = handNo
                    e.info.result.yaku.forEach { yakuFreq.merge(it.name, 1, Int::plus) }
                }
                is GameEvent.Exhausted -> {
                    draws++
                    e.info.reason?.let { aborts.merge(it, 1, Int::plus) }
                    if (e.info.nagashi.isNotEmpty()) nagashi++
                }
                is GameEvent.GameOver -> { if (sawExt) extGames++; sawExt = false }
                else -> {}
            }
            // 불변식: 패 수 확인
            for (p in g.players) {
                val n = p.hand.size + p.melds.size * 3
                check(n == 13 || n == 14) { "hand size $n for ${p.seat} ${p.hand} ${p.melds}" }
            }
            val total = g.players.sumOf { it.score } + g.sticks * 1000
            check(total == 100000) { "score total $total" }
        }
    }
    val start = System.currentTimeMillis()
    val games = 80
    var maxGameMs = 0L
    val adv = AdvisorAgent()
    repeat(games) { i ->
        val t0 = System.currentTimeMillis()
        runSync {
            // 자리 0: 힌트 따르기(스타일 돌아가며), 1: 쉬움, 2: 보통, 3: 어려움 (성격도 돌아가며)
            adv.style = i % 4
            val sty = AiStyles.all
            val agents = listOf(adv, SimpleAi(Random(i * 10 + 1), 0, sty[i % 5]), SimpleAi(Random(i * 10 + 2), 1, sty[(i + 1) % 5]), SimpleAi(Random(i * 10 + 3), 2, sty[(i + 2) % 5]))
            Game(agents, obs, listOf("A", "B", "C", "D"), hanchan = i % 2 == 1, rng = Random(i)).run()
        }
        maxGameMs = maxOf(maxGameMs, System.currentTimeMillis() - t0)
    }
    val ms = System.currentTimeMillis() - start
    println("games=$games hands=${obs.hands} wins=${obs.wins} draws=${obs.draws} time=${ms}ms maxGame=${maxGameMs}ms perHand=${ms / obs.hands}ms")
    println("win rate ${"%.1f".format(obs.wins * 100.0 / obs.hands)}%  wins by seat (힌트/쉬움/보통/어려움) ${obs.winsBySeat.toList()}")
    println("aborts=${obs.aborts} nagashi=${obs.nagashi} multiRon=${obs.multiRon} extensionGames=${obs.extGames}")
    println(obs.yakuFreq.entries.sortedByDescending { it.value }.take(12).joinToString { "${it.key}:${it.value}" })
    check("advisor hints legal", adv.bad == 0, "${adv.bad}/${adv.hints}")

    // ---------------- 이어하기: 국 시작 상태로 새 게임을 만들면 그 상태에서 시작
    run {
        val st = GameStart(Tiles.SOUTH, 2, 2, 3, 2, listOf(30000, 20000, 25000, 23000))
        var first: GameStart? = null
        val o2 = object : Observer {
            override suspend fun event(g: Game, e: GameEvent) { if (e is GameEvent.HandStart && first == null) first = g.snapshot() }
        }
        runSync { Game(List(4) { SimpleAi(Random(it), 1) }, o2, listOf("A", "B", "C", "D"), hanchan = true, rng = Random(5), start = st).run() }
        check("resume from snapshot", first == st, first)
    }

    // ---------------- 난이도별 강도 비교 (쉬움 vs 어려움 순위)
    run {
        val rankSum = IntArray(3)
        val counts = IntArray(3)
        repeat(40) { i ->
            val levels = listOf(0, 1, 2, i % 3).shuffled(Random(i))
            var result: List<Int> = emptyList()
            val o3 = object : Observer {
                override suspend fun event(g: Game, e: GameEvent) { if (e is GameEvent.GameOver) result = e.ranking }
            }
            runSync { Game(levels.mapIndexed { s, lv -> SimpleAi(Random(i * 7 + s), lv) }, o3, listOf("A", "B", "C", "D"), hanchan = false, rng = Random(1000 + i)).run() }
            result.forEachIndexed { rank, seat -> rankSum[levels[seat]] += rank + 1; counts[levels[seat]]++ }
        }
        val avg = (0..2).map { rankSum[it].toDouble() / counts[it] }
        println("avg rank easy/normal/hard = ${avg.map { "%.2f".format(it) }}")
        check("hard beats easy on average", avg[2] < avg[0], avg)
    }
    println(if (fails == 0) "ALL CHECKS PASSED" else "FAILS: $fails")
}

fun bruteNormal(c: IntArray): Int {
    var best = 8
    val cc = c.copyOf()
    fun dfs(m: Int, t: Int, pair: Boolean) {
        var i = 0
        while (i < 34 && cc[i] == 0) i++
        if (i == 34) { best = minOf(best, 8 - 2 * m - minOf(t, 4 - m) - if (pair) 1 else 0); return }
        if (cc[i] >= 3) { cc[i] -= 3; dfs(m + 1, t, pair); cc[i] += 3 }
        if (i < 27 && i % 9 <= 6 && cc[i + 1] > 0 && cc[i + 2] > 0) { cc[i]--; cc[i + 1]--; cc[i + 2]--; dfs(m + 1, t, pair); cc[i]++; cc[i + 1]++; cc[i + 2]++ }
        if (cc[i] >= 2) { cc[i] -= 2; if (!pair) dfs(m, t, true); dfs(m, t + 1, pair); cc[i] += 2 }
        if (i < 27 && i % 9 <= 7 && cc[i + 1] > 0) { cc[i]--; cc[i + 1]--; dfs(m, t + 1, pair); cc[i]++; cc[i + 1]++ }
        if (i < 27 && i % 9 <= 6 && cc[i + 2] > 0) { cc[i]--; cc[i + 2]--; dfs(m, t + 1, pair); cc[i]++; cc[i + 2]++ }
        cc[i]--; dfs(m, t, pair); cc[i]++
    }
    dfs(0, 0, false)
    return best
}
