package dev.mahjong.riichi

import android.content.Context
import dev.mahjong.riichi.engine.GameStart

/** 테마 이름과 테마별 AI 이름 */
val THEME_NAMES = listOf("클래식", "네온 아케이드", "고급 테이블", "캐릭터")
val THEME_AI_NAMES = listOf(
    listOf("AI 1", "AI 2", "AI 3"),
    listOf("하나", "렌", "미르"),
    listOf("유키", "겐", "사쿠라"),
    listOf("보리", "콩떡", "몽실"),
)
/** 테마별 AI 성격 (AiStyles id: 0 균형, 1 공격, 2 수비, 3 스피드, 4 큰손) */
val THEME_AI_STYLES = listOf(
    listOf(1, 2, 3),
    listOf(3, 1, 4),
    listOf(2, 1, 4),
    listOf(3, 1, 2),
)

/** level: 0 쉬움, 1 보통, 2 어려움 / speed: 0 빠르게, 1 보통, 2 느리게 / theme: THEME_NAMES 순서 */
data class Settings(
    val level: Int = 1,
    val hints: Boolean = true,
    val speed: Int = 1,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val theme: Int = 0,
    /** 내 힌트 스타일: Advisor.STYLE_NAMES 순서 */
    val adviceStyle: Int = 0,
    /** AI 성격을 판마다 무작위로 */
    val randomStyles: Boolean = false,
    /** 패 디자인: TILE_SKIN_NAMES 순서 (0 글자패) */
    val tileSkin: Int = 1,
)

data class Stats(
    val games: Int = 0,
    val ranks: List<Int> = listOf(0, 0, 0, 0),
    val hands: Int = 0,
    val wins: Int = 0,
    val dealIns: Int = 0,
    val riichis: Int = 0,
    val winPoints: Long = 0,
    val scoreSum: Long = 0,
)

data class SavedGame(val hanchan: Boolean, val level: Int, val start: GameStart)

/** 설정 · 전적 · 이어하기를 기기에 저장 */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("riichi", Context.MODE_PRIVATE)

    fun loadSettings() = Settings(
        level = sp.getInt("level", 1),
        hints = sp.getBoolean("hints", true),
        speed = sp.getInt("speed", 1),
        sound = sp.getBoolean("sound", true),
        vibrate = sp.getBoolean("vibrate", true),
        theme = sp.getInt("theme", 0),
        adviceStyle = sp.getInt("adviceStyle", 0),
        randomStyles = sp.getBoolean("randomStyles", false),
        tileSkin = sp.getInt("tileSkin", 1),
    )

    fun saveSettings(s: Settings) {
        sp.edit()
            .putInt("level", s.level).putBoolean("hints", s.hints).putInt("speed", s.speed)
            .putBoolean("sound", s.sound).putBoolean("vibrate", s.vibrate).putInt("theme", s.theme)
            .putInt("adviceStyle", s.adviceStyle).putBoolean("randomStyles", s.randomStyles)
            .putInt("tileSkin", s.tileSkin)
            .apply()
    }

    fun loadStats(): Stats {
        val ranks = (sp.getString("st_ranks", null) ?: "0,0,0,0").split(",").mapNotNull { it.toIntOrNull() }
        return Stats(
            games = sp.getInt("st_games", 0),
            ranks = if (ranks.size == 4) ranks else listOf(0, 0, 0, 0),
            hands = sp.getInt("st_hands", 0),
            wins = sp.getInt("st_wins", 0),
            dealIns = sp.getInt("st_dealins", 0),
            riichis = sp.getInt("st_riichis", 0),
            winPoints = sp.getLong("st_winpts", 0),
            scoreSum = sp.getLong("st_scores", 0),
        )
    }

    fun saveStats(s: Stats) {
        sp.edit()
            .putInt("st_games", s.games).putString("st_ranks", s.ranks.joinToString(","))
            .putInt("st_hands", s.hands).putInt("st_wins", s.wins).putInt("st_dealins", s.dealIns)
            .putInt("st_riichis", s.riichis).putLong("st_winpts", s.winPoints).putLong("st_scores", s.scoreSum)
            .apply()
    }

    fun loadGame(): SavedGame? {
        val v = (sp.getString("save", null) ?: return null).split(",").map { it.toIntOrNull() ?: return null }
        if (v.size != 11) return null
        return SavedGame(
            hanchan = v[0] == 1, level = v[1],
            start = GameStart(v[2], v[3], v[4], v[5], v[6], v.subList(7, 11).toList()),
        )
    }

    fun saveGame(g: SavedGame) {
        val s = g.start
        val v = listOf(if (g.hanchan) 1 else 0, g.level, s.roundWind, s.roundNumber, s.dealer, s.honba, s.sticks) + s.scores
        sp.edit().putString("save", v.joinToString(",")).apply()
    }

    fun clearGame() {
        sp.edit().remove("save").apply()
    }
}
