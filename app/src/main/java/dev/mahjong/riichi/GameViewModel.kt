package dev.mahjong.riichi

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mahjong.riichi.engine.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUi(
    val name: String, val score: Int, val wind: Int, val hand: List<Int>, val melds: List<Meld>,
    val pond: List<PondTile>, val riichi: Boolean, val drawn: Int,
)

data class UiState(
    val players: List<PlayerUi>, val round: String, val honba: Int, val sticks: Int, val wallLeft: Int,
    val dora: List<Int>, val current: Int, val lastDiscarder: Int, val dealer: Int, val extension: Boolean,
)

sealed class Prompt {
    class Turn(val opt: TurnOptions, val d: CompletableDeferred<TurnAction>) : Prompt()
    class Call(val opt: CallOptions, val d: CompletableDeferred<CallAction>) : Prompt()
}

/** seq: 같은 글자가 연달아 나와도 애니메이션을 다시 하기 위한 번호 */
data class Cutin(val text: String, val seat: Int, val seq: Int, val line: String = "")

sealed class ResultUi {
    class Win(val info: WinInfo) : ResultUi()
    class Draw(val info: DrawInfo) : ResultUi()
    class Over(val ranking: List<Int>, val scores: List<Int>) : ResultUi()
}

class GameViewModel(app: Application) : AndroidViewModel(app) {
    enum class Screen { TITLE, GAME, SETTINGS, STATS, YAKU }

    private val store = Store(app)

    var screen by mutableStateOf(Screen.TITLE); private set
    var ui by mutableStateOf<UiState?>(null); private set
    var prompt by mutableStateOf<Prompt?>(null); private set
    var result by mutableStateOf<ResultUi?>(null); private set
    var selected by mutableStateOf<Int?>(null)
    var riichiMode by mutableStateOf(false)

    var settings by mutableStateOf(store.loadSettings()); private set
    var stats by mutableStateOf(store.loadStats()); private set
    var saved by mutableStateOf(store.loadGame()); private set
    var turnHint by mutableStateOf<TurnHint?>(null); private set
    var callHint by mutableStateOf<CallHint?>(null); private set
    /** 대국 중 역 도감 팝업 */
    var showYaku by mutableStateOf(false)
    /** 지금 대국의 난이도 */
    var gameLevel by mutableStateOf(1); private set

    /** 지금 대국의 이름 (테마에 따라 AI 이름이 다름) */
    var names by mutableStateOf(listOf("나") + THEME_AI_NAMES[0]); private set
    /** 지금 대국의 AI 성격 (자리 1~3, 0번은 나라서 null) */
    var styles by mutableStateOf<List<AiStyle?>>(listOf(null, null, null, null)); private set
    /** 리치·퐁·론 등 화면 가운데 컷인 */
    var cutin by mutableStateOf<Cutin?>(null); private set
    private var cutinSeq = 0
    private var job: Job? = null
    private var ack: CompletableDeferred<Unit>? = null
    private var hanchan = false

    private val tone: ToneGenerator? = try { ToneGenerator(AudioManager.STREAM_MUSIC, 70) } catch (e: Exception) { null }
    private val vibrator: Vibrator? = try { app.getSystemService(Vibrator::class.java) } catch (e: Exception) { null }

    // ------------------------------------------------------------ 화면 이동 · 설정

    fun go(s: Screen) {
        if (s == Screen.TITLE) saved = store.loadGame()
        screen = s
    }

    fun updateSettings(s: Settings) {
        settings = s
        store.saveSettings(s)
    }

    fun resetStats() {
        stats = Stats()
        store.saveStats(stats)
    }

    private fun updateStats(f: (Stats) -> Stats) {
        stats = f(stats)
        store.saveStats(stats)
    }

    fun start(hanchan: Boolean) = launchGame(hanchan, settings.level, null)

    fun resume() {
        val s = saved ?: return
        launchGame(s.hanchan, s.level, s.start)
    }

    private fun launchGame(hanchan: Boolean, level: Int, start: GameStart?) {
        job?.cancel()
        result = null; prompt = null; selected = null; riichiMode = false
        turnHint = null; callHint = null; showYaku = false
        this.hanchan = hanchan
        gameLevel = level
        screen = Screen.GAME
        cutin = null
        names = listOf("나") + THEME_AI_NAMES.getOrElse(settings.theme) { THEME_AI_NAMES[0] }
        val styleIds = if (settings.randomStyles) AiStyles.all.map { it.id }.shuffled().take(3)
        else THEME_AI_STYLES.getOrElse(settings.theme) { THEME_AI_STYLES[0] }
        val aiStyles = styleIds.map { AiStyles.of(it) }
        styles = listOf<AiStyle?>(null) + aiStyles
        val agents: List<Agent> = listOf<Agent>(human) + aiStyles.map { BgAgent(SimpleAi(level = level, style = it)) }
        job = viewModelScope.launch { Game(agents, observer, names, hanchan, start = start).run() }
    }

    fun toTitle() {
        job?.cancel(); job = null
        prompt = null; result = null; ui = null; cutin = null
        turnHint = null; callHint = null; showYaku = false
        go(Screen.TITLE)
    }

    // ------------------------------------------------------------ 플레이어 입력

    fun act(a: TurnAction) {
        val p = prompt as? Prompt.Turn ?: return
        selected = null; riichiMode = false
        prompt = null; turnHint = null
        p.d.complete(a)
    }

    fun call(a: CallAction) {
        val p = prompt as? Prompt.Call ?: return
        prompt = null; callHint = null
        p.d.complete(a)
    }

    fun next() {
        ack?.complete(Unit)
    }

    // ------------------------------------------------------------ 소리 · 진동

    private fun beep(type: Int, ms: Int) {
        if (!settings.sound) return
        try { tone?.startTone(type, ms) } catch (e: Exception) { }
    }

    private fun buzz(ms: Long) {
        if (!settings.vibrate) return
        try { vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) } catch (e: Exception) { }
    }

    /** AI 속도 설정 반영 */
    private fun d(ms: Long): Long = (ms * when (settings.speed) { 0 -> 0.45; 2 -> 1.8; else -> 1.0 }).toLong()

    override fun onCleared() {
        try { tone?.release() } catch (e: Exception) { }
        super.onCleared()
    }

    // ------------------------------------------------------------ 게임 연결

    private fun snapshot(g: Game) {
        ui = UiState(
            players = g.players.map {
                PlayerUi(
                    it.name, it.score, g.seatWind(it.seat), it.hand.toList(), it.melds.toList(),
                    it.pond.map { pt -> pt.copy() }, it.riichi, it.drawn,
                )
            },
            round = g.roundLabel(), honba = g.honba, sticks = g.sticks, wallLeft = g.wallLeft,
            dora = g.doraIndicators, current = g.current, lastDiscarder = g.lastDiscarder, dealer = g.dealer,
            extension = g.inExtension,
        )
    }

    private suspend fun showCutin(text: String, seat: Int, ms: Long, line: (AiStyle) -> String = { "" }) {
        cutinSeq++
        val st = styles.getOrNull(seat)
        cutin = Cutin(text, seat, cutinSeq, if (st != null) line(st) else "")
        delay(ms)
        cutin = null
    }

    private suspend fun waitAck(r: ResultUi) {
        val waiter = CompletableDeferred<Unit>()
        ack = waiter
        result = r
        waiter.await()
        result = null
    }

    private val observer = object : Observer {
        override suspend fun event(g: Game, e: GameEvent) {
            snapshot(g)
            when (e) {
                is GameEvent.HandStart -> {
                    val sg = SavedGame(hanchan, gameLevel, g.snapshot())
                    store.saveGame(sg); saved = sg
                    updateStats { it.copy(hands = it.hands + 1) }
                    delay(d(400))
                }
                is GameEvent.Drew -> if (e.p != 0) delay(d(200))
                is GameEvent.Discarded -> {
                    if (e.riichi) {
                        beep(ToneGenerator.TONE_PROP_BEEP2, 150)
                        if (e.p == 0) updateStats { it.copy(riichis = it.riichis + 1) }
                        showCutin("리치!", e.p, d(900)) { it.riichiLine }
                    } else {
                        beep(ToneGenerator.TONE_PROP_BEEP, 30)
                        delay(if (e.p == 0) d(150) else d(450))
                    }
                }
                is GameEvent.Called -> {
                    beep(ToneGenerator.TONE_PROP_BEEP2, 100)
                    val text = when (e.meld.type) {
                        MeldType.CHI -> "치!"
                        MeldType.PON -> "퐁!"
                        else -> "깡!"
                    }
                    showCutin(text, e.p, d(800)) { it.callLine }
                }
                is GameEvent.Won -> {
                    val info = e.info
                    if (info.winner == 0) {
                        updateStats { it.copy(wins = it.wins + 1, winPoints = it.winPoints + info.deltas[0]) }
                        buzz(300)
                    }
                    if (info.from == 0) updateStats { it.copy(dealIns = it.dealIns + 1) }
                    beep(ToneGenerator.TONE_PROP_ACK, 300)
                    showCutin(if (info.from < 0) "쯔모!" else "론!", info.winner, 1000) { it.winLine }
                    waitAck(ResultUi.Win(info))
                }
                is GameEvent.Exhausted -> { delay(500); waitAck(ResultUi.Draw(e.info)) }
                is GameEvent.GameOver -> {
                    val rank = e.ranking.indexOf(0)
                    updateStats {
                        it.copy(
                            games = it.games + 1,
                            ranks = it.ranks.mapIndexed { i, c -> if (i == rank) c + 1 else c },
                            scoreSum = it.scoreSum + g.players[0].score,
                        )
                    }
                    store.clearGame(); saved = null
                    result = ResultUi.Over(e.ranking, g.players.map { it.score })
                }
            }
        }
    }

    private val human = object : Agent {
        override suspend fun turn(g: Game, me: Int, opt: TurnOptions): TurnAction {
            snapshot(g)
            // 리치 중에는 화료/깡 선택지가 없으면 자동으로 쯔모기리
            if (opt.inRiichi && !opt.canTsumo && opt.kans.isEmpty()) {
                delay(d(550))
                return TurnAction.Discard(opt.discardable.first())
            }
            val adv = settings.adviceStyle
            turnHint = try { withContext(Dispatchers.Default) { Advisor.turn(g, me, opt, adv) } } catch (e: Exception) { null }
            if (opt.canTsumo) buzz(60)
            val answer = CompletableDeferred<TurnAction>()
            selected = null; riichiMode = false
            prompt = Prompt.Turn(opt, answer)
            return answer.await()
        }

        override suspend fun call(g: Game, me: Int, opt: CallOptions): CallAction {
            snapshot(g)
            val adv = settings.adviceStyle
            callHint = try { withContext(Dispatchers.Default) { Advisor.call(g, me, opt, adv) } } catch (e: Exception) { null }
            if (opt.canRon) buzz(60)
            val answer = CompletableDeferred<CallAction>()
            prompt = Prompt.Call(opt, answer)
            return answer.await()
        }
    }
}

/** AI 계산은 백그라운드 스레드에서 */
private class BgAgent(private val inner: Agent) : Agent {
    override suspend fun turn(g: Game, me: Int, opt: TurnOptions) =
        withContext(Dispatchers.Default) { inner.turn(g, me, opt) }

    override suspend fun call(g: Game, me: Int, opt: CallOptions) =
        withContext(Dispatchers.Default) { inner.call(g, me, opt) }
}
