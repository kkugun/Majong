package dev.mahjong.riichi.engine

/**
 * 패 표현
 * - 패 ID: 0..135 (같은 종류 4장)
 * - 패 종류(type): 0..33  (0-8 만수, 9-17 통수, 18-26 삭수, 27-30 동남서북, 31-33 백발중)
 * - 적5: 5만/5통/5삭의 첫 번째 ID
 */
object Tiles {
    const val EAST = 27
    const val SOUTH = 28
    const val WEST = 29
    const val NORTH = 30
    const val HAKU = 31
    const val HATSU = 32
    const val CHUN = 33

    private val RED_IDS = setOf(16, 52, 88)

    fun type(id: Int) = id shr 2
    fun isRed(id: Int) = id in RED_IDS
    fun isHonor(t: Int) = t >= 27
    fun isWind(t: Int) = t in 27..30
    fun isDragon(t: Int) = t >= 31
    fun isTerminal(t: Int) = t < 27 && (t % 9 == 0 || t % 9 == 8)
    fun isYaochu(t: Int) = t >= 27 || t % 9 == 0 || t % 9 == 8
    fun isSimple(t: Int) = !isYaochu(t)
    fun suit(t: Int) = t / 9
    fun num(t: Int) = t % 9 + 1

    fun doraFromIndicator(t: Int): Int = when {
        t < 27 -> t / 9 * 9 + (t % 9 + 1) % 9
        t <= 30 -> if (t == 30) 27 else t + 1
        else -> if (t == 33) 31 else t + 1
    }

    fun counts(ids: Collection<Int>): IntArray {
        val c = IntArray(34)
        for (i in ids) c[i shr 2]++
        return c
    }

    private val HONOR_NAMES = listOf("동", "남", "서", "북", "백", "발", "중")
    private val HONOR_CHARS = listOf("東", "南", "西", "北", "白", "發", "中")

    /** 사람이 읽는 이름: 1만, 5통, 동, 중 ... */
    fun name(t: Int): String =
        if (t < 27) "${t % 9 + 1}${listOf("만", "통", "삭")[t / 9]}" else HONOR_NAMES[t - 27]

    fun honorChar(t: Int): String = HONOR_CHARS[t - 27]
}
