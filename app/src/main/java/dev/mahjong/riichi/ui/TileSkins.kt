package dev.mahjong.riichi.ui

import androidx.compose.runtime.staticCompositionLocalOf
import dev.mahjong.riichi.R

// 자동 생성된 패 이미지 표 (res/drawable-nodpi/tile_<디자인>_<패>.png)

/** 패 디자인 이름. 0 은 기존 글자패 */
val TILE_SKIN_NAMES = listOf("글자패", "클래식", "모던", "나이트", "파스텔", "로열 골드")

/** 지금 패 디자인 (0 = 글자패) */
val LocalTileSkin = staticCompositionLocalOf { 1 }

/** 디자인별 이미지: [0..33] 패 종류, [34..36] 적5 만/통/삭, [37] 뒷면 */
private val SKINS: List<IntArray> = listOf(
    intArrayOf(
        R.drawable.tile_classic_m1, R.drawable.tile_classic_m2, R.drawable.tile_classic_m3, R.drawable.tile_classic_m4,
        R.drawable.tile_classic_m5, R.drawable.tile_classic_m6, R.drawable.tile_classic_m7, R.drawable.tile_classic_m8,
        R.drawable.tile_classic_m9, R.drawable.tile_classic_p1, R.drawable.tile_classic_p2, R.drawable.tile_classic_p3,
        R.drawable.tile_classic_p4, R.drawable.tile_classic_p5, R.drawable.tile_classic_p6, R.drawable.tile_classic_p7,
        R.drawable.tile_classic_p8, R.drawable.tile_classic_p9, R.drawable.tile_classic_s1, R.drawable.tile_classic_s2,
        R.drawable.tile_classic_s3, R.drawable.tile_classic_s4, R.drawable.tile_classic_s5, R.drawable.tile_classic_s6,
        R.drawable.tile_classic_s7, R.drawable.tile_classic_s8, R.drawable.tile_classic_s9, R.drawable.tile_classic_z1,
        R.drawable.tile_classic_z2, R.drawable.tile_classic_z3, R.drawable.tile_classic_z4, R.drawable.tile_classic_z5,
        R.drawable.tile_classic_z6, R.drawable.tile_classic_z7, R.drawable.tile_classic_m5r, R.drawable.tile_classic_p5r,
        R.drawable.tile_classic_s5r, R.drawable.tile_classic_back,
    ),
    intArrayOf(
        R.drawable.tile_modern_m1, R.drawable.tile_modern_m2, R.drawable.tile_modern_m3, R.drawable.tile_modern_m4,
        R.drawable.tile_modern_m5, R.drawable.tile_modern_m6, R.drawable.tile_modern_m7, R.drawable.tile_modern_m8,
        R.drawable.tile_modern_m9, R.drawable.tile_modern_p1, R.drawable.tile_modern_p2, R.drawable.tile_modern_p3,
        R.drawable.tile_modern_p4, R.drawable.tile_modern_p5, R.drawable.tile_modern_p6, R.drawable.tile_modern_p7,
        R.drawable.tile_modern_p8, R.drawable.tile_modern_p9, R.drawable.tile_modern_s1, R.drawable.tile_modern_s2,
        R.drawable.tile_modern_s3, R.drawable.tile_modern_s4, R.drawable.tile_modern_s5, R.drawable.tile_modern_s6,
        R.drawable.tile_modern_s7, R.drawable.tile_modern_s8, R.drawable.tile_modern_s9, R.drawable.tile_modern_z1,
        R.drawable.tile_modern_z2, R.drawable.tile_modern_z3, R.drawable.tile_modern_z4, R.drawable.tile_modern_z5,
        R.drawable.tile_modern_z6, R.drawable.tile_modern_z7, R.drawable.tile_modern_m5r, R.drawable.tile_modern_p5r,
        R.drawable.tile_modern_s5r, R.drawable.tile_modern_back,
    ),
    intArrayOf(
        R.drawable.tile_night_m1, R.drawable.tile_night_m2, R.drawable.tile_night_m3, R.drawable.tile_night_m4,
        R.drawable.tile_night_m5, R.drawable.tile_night_m6, R.drawable.tile_night_m7, R.drawable.tile_night_m8,
        R.drawable.tile_night_m9, R.drawable.tile_night_p1, R.drawable.tile_night_p2, R.drawable.tile_night_p3,
        R.drawable.tile_night_p4, R.drawable.tile_night_p5, R.drawable.tile_night_p6, R.drawable.tile_night_p7,
        R.drawable.tile_night_p8, R.drawable.tile_night_p9, R.drawable.tile_night_s1, R.drawable.tile_night_s2,
        R.drawable.tile_night_s3, R.drawable.tile_night_s4, R.drawable.tile_night_s5, R.drawable.tile_night_s6,
        R.drawable.tile_night_s7, R.drawable.tile_night_s8, R.drawable.tile_night_s9, R.drawable.tile_night_z1,
        R.drawable.tile_night_z2, R.drawable.tile_night_z3, R.drawable.tile_night_z4, R.drawable.tile_night_z5,
        R.drawable.tile_night_z6, R.drawable.tile_night_z7, R.drawable.tile_night_m5r, R.drawable.tile_night_p5r,
        R.drawable.tile_night_s5r, R.drawable.tile_night_back,
    ),
    intArrayOf(
        R.drawable.tile_pastel_m1, R.drawable.tile_pastel_m2, R.drawable.tile_pastel_m3, R.drawable.tile_pastel_m4,
        R.drawable.tile_pastel_m5, R.drawable.tile_pastel_m6, R.drawable.tile_pastel_m7, R.drawable.tile_pastel_m8,
        R.drawable.tile_pastel_m9, R.drawable.tile_pastel_p1, R.drawable.tile_pastel_p2, R.drawable.tile_pastel_p3,
        R.drawable.tile_pastel_p4, R.drawable.tile_pastel_p5, R.drawable.tile_pastel_p6, R.drawable.tile_pastel_p7,
        R.drawable.tile_pastel_p8, R.drawable.tile_pastel_p9, R.drawable.tile_pastel_s1, R.drawable.tile_pastel_s2,
        R.drawable.tile_pastel_s3, R.drawable.tile_pastel_s4, R.drawable.tile_pastel_s5, R.drawable.tile_pastel_s6,
        R.drawable.tile_pastel_s7, R.drawable.tile_pastel_s8, R.drawable.tile_pastel_s9, R.drawable.tile_pastel_z1,
        R.drawable.tile_pastel_z2, R.drawable.tile_pastel_z3, R.drawable.tile_pastel_z4, R.drawable.tile_pastel_z5,
        R.drawable.tile_pastel_z6, R.drawable.tile_pastel_z7, R.drawable.tile_pastel_m5r, R.drawable.tile_pastel_p5r,
        R.drawable.tile_pastel_s5r, R.drawable.tile_pastel_back,
    ),
    intArrayOf(
        R.drawable.tile_royal_m1, R.drawable.tile_royal_m2, R.drawable.tile_royal_m3, R.drawable.tile_royal_m4,
        R.drawable.tile_royal_m5, R.drawable.tile_royal_m6, R.drawable.tile_royal_m7, R.drawable.tile_royal_m8,
        R.drawable.tile_royal_m9, R.drawable.tile_royal_p1, R.drawable.tile_royal_p2, R.drawable.tile_royal_p3,
        R.drawable.tile_royal_p4, R.drawable.tile_royal_p5, R.drawable.tile_royal_p6, R.drawable.tile_royal_p7,
        R.drawable.tile_royal_p8, R.drawable.tile_royal_p9, R.drawable.tile_royal_s1, R.drawable.tile_royal_s2,
        R.drawable.tile_royal_s3, R.drawable.tile_royal_s4, R.drawable.tile_royal_s5, R.drawable.tile_royal_s6,
        R.drawable.tile_royal_s7, R.drawable.tile_royal_s8, R.drawable.tile_royal_s9, R.drawable.tile_royal_z1,
        R.drawable.tile_royal_z2, R.drawable.tile_royal_z3, R.drawable.tile_royal_z4, R.drawable.tile_royal_z5,
        R.drawable.tile_royal_z6, R.drawable.tile_royal_z7, R.drawable.tile_royal_m5r, R.drawable.tile_royal_p5r,
        R.drawable.tile_royal_s5r, R.drawable.tile_royal_back,
    ),
)

/** 패 앞면 이미지. skin 이 0 이거나 범위 밖이면 null */
fun tileImage(skin: Int, type: Int, red: Boolean): Int? {
    val a = SKINS.getOrNull(skin - 1) ?: return null
    return if (red && type < 27 && type % 9 == 4) a[34 + type / 9] else a[type]
}

/** 패 뒷면 이미지 */
fun tileBackImage(skin: Int): Int? = SKINS.getOrNull(skin - 1)?.get(37)
