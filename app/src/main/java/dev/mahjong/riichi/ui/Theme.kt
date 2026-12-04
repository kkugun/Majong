package dev.mahjong.riichi.ui

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.mahjong.riichi.THEME_NAMES

/** 화면 테마: 색, 패 모양, 글꼴, 연출 */
@Immutable
data class GameTheme(
    val name: String,
    val light: Boolean,
    /** 화면 바탕 */
    val bg: Color,
    /** 테이블(강) 바탕 */
    val felt: Color,
    /** 테이블 가운데 정보판 */
    val feltDark: Color,
    /** 상대 카드 등 패널 */
    val panel: Color,
    /** 테이블·패널 테두리 (null 이면 없음) */
    val outline: Color?,
    val text: Color,
    val sub: Color,
    val accent: Color,
    val hint: Color,
    val dealer: Color,
    val recommend: Color,
    val chipOn: Color,
    val chipOnText: Color,
    val chipOff: Color,
    // 패
    val tileFace: Color,
    val tileFaceRed: Color,
    val tileEdge: Color,
    /** 패 아래 두께 (0 이면 평면) */
    val tileShadow: Color,
    val tileDepth: Float,
    val tileBack: Color,
    val tileBackEdge: Color,
    val tileRadius: Float,
    val man: Color,
    val pin: Color,
    val sou: Color,
    val ink: Color,
    // 글꼴
    val font: FontFamily,
    val titleWeight: FontWeight,
    // 결과 · 연출
    val overlay: Color,
    val resultBg: Color,
    val cutinBg: Color,
    val cutinText: Color,
    val cutinTilt: Float,
    /** 캐릭터 얼굴 색 (나, AI1, AI2, AI3). null 이면 얼굴 없음 */
    val faces: List<Color>?,
)

val THEMES: List<GameTheme> = listOf(
    GameTheme(
        name = THEME_NAMES[0], light = false,
        bg = Color(0xFF14532D), felt = Color(0xFF14532D), feltDark = Color(0xFF0B3B1F), panel = Color(0x33000000), outline = null,
        text = Color.White, sub = Color(0xCCFFFFFF), accent = Color(0xFFFFD54F), hint = Color(0xFFB2EBF2),
        dealer = Color(0xFFFF8A80), recommend = Color(0xFF00E5FF),
        chipOn = Color(0xFF80DEEA), chipOnText = Color(0xFF00363D), chipOff = Color(0x33FFFFFF),
        tileFace = Color(0xFFFFFBF0), tileFaceRed = Color(0xFFFFE4E4), tileEdge = Color(0xFFB8AE8C),
        tileShadow = Color.Transparent, tileDepth = 0f, tileBack = Color(0xFF2F855A), tileBackEdge = Color(0xFFF6AD55), tileRadius = 0.14f,
        man = Color(0xFFB71C1C), pin = Color(0xFF1565C0), sou = Color(0xFF2E7D32), ink = Color(0xFF212121),
        font = FontFamily.Default, titleWeight = FontWeight.Bold,
        overlay = Color(0xCC000000), resultBg = Color(0xFF1E2A23),
        cutinBg = Color(0xE6C62828), cutinText = Color.White, cutinTilt = 0f, faces = null,
    ),
    GameTheme(
        name = THEME_NAMES[1], light = false,
        bg = Color(0xFF0B0620), felt = Color(0xFF140B33), feltDark = Color(0xFF0B0620), panel = Color(0xFF1A1038), outline = Color(0xFF22E4FF),
        text = Color(0xFFF4F1FF), sub = Color(0xFFB9AEE8), accent = Color(0xFFFFE14D), hint = Color(0xFFCFF8FF),
        dealer = Color(0xFFFF2E88), recommend = Color(0xFF22E4FF),
        chipOn = Color(0xFF22E4FF), chipOnText = Color(0xFF0B0620), chipOff = Color(0x33FFFFFF),
        tileFace = Color(0xFFF4F1FF), tileFaceRed = Color(0xFFFFE3EC), tileEdge = Color(0xFF8B7BD8),
        tileShadow = Color(0xFF8B7BD8), tileDepth = 0.11f, tileBack = Color(0xFF3B2A7A), tileBackEdge = Color(0xFF22E4FF), tileRadius = 0.17f,
        man = Color(0xFFE0245E), pin = Color(0xFF2563EB), sou = Color(0xFF059669), ink = Color(0xFF1A1033),
        font = FontFamily.SansSerif, titleWeight = FontWeight.Black,
        overlay = Color(0xCC05020F), resultBg = Color(0xFF1A1038),
        cutinBg = Color(0xFFFF2E88), cutinText = Color(0xFFFFE14D), cutinTilt = -8f, faces = null,
    ),
    GameTheme(
        name = THEME_NAMES[2], light = false,
        bg = Color(0xFF3B2615), felt = Color(0xFF0F4A37), feltDark = Color(0xFF0A2E22), panel = Color(0xFF0B3A2B), outline = Color(0xFFC9A646),
        text = Color(0xFFF5EBD3), sub = Color(0xFFCDBF9C), accent = Color(0xFFE9CF7A), hint = Color(0xFFB8E6CF),
        dealer = Color(0xFFFF8A65), recommend = Color(0xFF7FE0FF),
        chipOn = Color(0xFFE9CF7A), chipOnText = Color(0xFF0F4A37), chipOff = Color(0x33F5EBD3),
        tileFace = Color(0xFFFBF7EC), tileFaceRed = Color(0xFFFFE9E2), tileEdge = Color(0xFFB9AE8F),
        tileShadow = Color(0xFF2F6B4F), tileDepth = 0.13f, tileBack = Color(0xFF2F6B4F), tileBackEdge = Color(0xFFC9A646), tileRadius = 0.1f,
        man = Color(0xFFB3261E), pin = Color(0xFF1E4E9C), sou = Color(0xFF1F6F43), ink = Color(0xFF222222),
        font = FontFamily.Serif, titleWeight = FontWeight.Bold,
        overlay = Color(0xCC000000), resultBg = Color(0xFF0A2E22),
        cutinBg = Color(0xF20A2E22), cutinText = Color(0xFFE9CF7A), cutinTilt = 0f, faces = null,
    ),
    GameTheme(
        name = THEME_NAMES[3], light = true,
        bg = Color(0xFFFFF4E2), felt = Color(0xFF9ADBC0), feltDark = Color(0xFFFFF4E2), panel = Color.White, outline = Color(0xFF3D3A4B),
        text = Color(0xFF3D3A4B), sub = Color(0xFF6B6577), accent = Color(0xFFD6334A), hint = Color(0xFF1F7A4F),
        dealer = Color(0xFFD6334A), recommend = Color(0xFF3E63DD),
        chipOn = Color(0xFF30A46C), chipOnText = Color.White, chipOff = Color(0x1F3D3A4B),
        tileFace = Color.White, tileFaceRed = Color(0xFFFFE4E6), tileEdge = Color(0xFF3D3A4B),
        tileShadow = Color(0xFF3D3A4B), tileDepth = 0.1f, tileBack = Color(0xFFFF8FA3), tileBackEdge = Color(0xFF3D3A4B), tileRadius = 0.26f,
        man = Color(0xFFE5484D), pin = Color(0xFF3E63DD), sou = Color(0xFF30A46C), ink = Color(0xFF3D3A4B),
        font = FontFamily.Default, titleWeight = FontWeight.Black,
        overlay = Color(0x993D3A4B), resultBg = Color.White,
        cutinBg = Color(0xFF3E63DD), cutinText = Color.White, cutinTilt = 6f,
        faces = listOf(Color(0xFFFFC9D6), Color(0xFFC6F0D8), Color(0xFFFFD6A5), Color(0xFFBEE3F8)),
    ),
)

fun themeOf(i: Int): GameTheme = THEMES.getOrElse(i) { THEMES[0] }

val LocalTheme = staticCompositionLocalOf { THEMES[0] }

/** 테마 글꼴을 Material 글자 스타일 전체에 적용 */
fun themedTypography(f: FontFamily): Typography {
    val b = Typography()
    return b.copy(
        bodyLarge = b.bodyLarge.copy(fontFamily = f),
        bodyMedium = b.bodyMedium.copy(fontFamily = f),
        bodySmall = b.bodySmall.copy(fontFamily = f),
        labelLarge = b.labelLarge.copy(fontFamily = f),
        labelMedium = b.labelMedium.copy(fontFamily = f),
        titleLarge = b.titleLarge.copy(fontFamily = f),
        titleMedium = b.titleMedium.copy(fontFamily = f),
        headlineSmall = b.headlineSmall.copy(fontFamily = f),
    )
}
