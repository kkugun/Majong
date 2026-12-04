package dev.mahjong.riichi.engine

/** 샹텐 계산. -1 = 화료형, 0 = 텐파이 */
object Shanten {
    fun calc(c: IntArray, meldCount: Int): Int {
        var s = normal(c, meldCount)
        if (meldCount == 0) s = minOf(s, chiitoi(c), kokushi(c))
        return s
    }

    fun chiitoi(c: IntArray): Int {
        var pairs = 0
        var kinds = 0
        for (x in c) {
            if (x >= 1) kinds++
            if (x >= 2) pairs++
        }
        return 6 - pairs + maxOf(0, 7 - kinds)
    }

    fun kokushi(c: IntArray): Int {
        var kinds = 0
        var pair = false
        for (t in 0 until 34) if (Tiles.isYaochu(t) && c[t] > 0) {
            kinds++
            if (c[t] >= 2) pair = true
        }
        return 13 - kinds - if (pair) 1 else 0
    }

    fun normal(c: IntArray, meldCount: Int): Int = Search(c.copyOf(), meldCount).run()

    private class Search(val c: IntArray, val base: Int) {
        var best = 8

        fun run(): Int {
            dfs(0, base, 0, false)
            for (i in 0 until 34) if (c[i] >= 2) {
                c[i] -= 2
                dfs(0, base, 0, true)
                c[i] += 2
            }
            return best
        }

        fun dfs(start: Int, m: Int, t: Int, pair: Boolean) {
            if (best == -1) return
            var i = start
            while (i < 34 && c[i] == 0) i++
            if (i >= 34) {
                val tt = minOf(t, 4 - m)
                val s = 8 - 2 * m - tt - if (pair) 1 else 0
                if (s < best) best = s
                return
            }
            // 가지치기: 남은 패를 모두 최선으로 써도 best 를 못 넘으면 중단
            val mm = minOf(4, m + remaining(i) / 3)
            val optimistic = 8 - 2 * mm - minOf(t + 1, 4 - mm) - if (pair) 1 else 0
            if (optimistic >= best) return

            if (c[i] >= 3) {
                c[i] -= 3; dfs(i, m + 1, t, pair); c[i] += 3
            }
            if (i < 27 && i % 9 <= 6 && c[i + 1] > 0 && c[i + 2] > 0) {
                c[i]--; c[i + 1]--; c[i + 2]--
                dfs(i, m + 1, t, pair)
                c[i]++; c[i + 1]++; c[i + 2]++
            }
            if (m + t < 4) {
                if (c[i] >= 2) {
                    c[i] -= 2; dfs(i, m, t + 1, pair); c[i] += 2
                }
                if (i < 27 && i % 9 <= 7 && c[i + 1] > 0) {
                    c[i]--; c[i + 1]--; dfs(i, m, t + 1, pair); c[i]++; c[i + 1]++
                }
                if (i < 27 && i % 9 <= 6 && c[i + 2] > 0) {
                    c[i]--; c[i + 2]--; dfs(i, m, t + 1, pair); c[i]++; c[i + 2]++
                }
            }
            c[i]--; dfs(i, m, t, pair); c[i]++
        }

        private fun remaining(from: Int): Int {
            var s = 0
            for (k in from until 34) s += c[k]
            return s
        }
    }
}

object HandUtil {
    /** 13장(울은 만큼 적음) 손패의 대기패 종류 */
    fun waits(hand: List<Int>, meldCount: Int): List<Int> {
        val c = Tiles.counts(hand)
        val r = mutableListOf<Int>()
        for (t in 0 until 34) {
            if (c[t] >= 4) continue
            c[t]++
            if (Shanten.calc(c, meldCount) == -1) r += t
            c[t]--
        }
        return r
    }
}
