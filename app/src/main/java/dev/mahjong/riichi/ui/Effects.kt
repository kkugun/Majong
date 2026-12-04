package dev.mahjong.riichi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mahjong.riichi.Cutin

/** 지금 테마 (Composable 안에서만) */
internal val T: GameTheme
    @Composable get() = LocalTheme.current

/** key 가 처음 나타날 때 0.4 → 1 로 튕기듯 커지는 배율 */
@Composable
fun rememberPop(key: Any): Float {
    val a = remember(key) { Animatable(0.4f) }
    LaunchedEffect(key) { a.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f)) }
    return a.value
}

/** 캐릭터 테마의 동그란 얼굴 */
@Composable
fun Face(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val ink = T.ink
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension
        drawCircle(color)
        drawCircle(ink, style = Stroke(width = r * 0.07f))
        drawOval(ink, topLeft = Offset(r * 0.28f, r * 0.36f), size = Size(r * 0.11f, r * 0.17f))
        drawOval(ink, topLeft = Offset(r * 0.61f, r * 0.36f), size = Size(r * 0.11f, r * 0.17f))
    }
}

/** 리치! 퐁! 론! 같은 큰 글씨 연출 */
@Composable
fun CutinOverlay(c: Cutin, names: List<String>) {
    val theme = T
    val anim = remember(c.seq) { Animatable(0f) }
    LaunchedEffect(c.seq) { anim.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f)) }
    val v = anim.value
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = 0.5f + 0.5f * v
                    scaleY = 0.5f + 0.5f * v
                    alpha = v.coerceIn(0f, 1f)
                    rotationZ = theme.cutinTilt
                }
                .background(theme.cutinBg)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(c.text, color = theme.cutinText, fontSize = 52.sp, fontWeight = theme.titleWeight, lineHeight = 56.sp)
                val who = names.getOrElse(c.seat) { "" }
                Text(if (c.line.isNotEmpty()) "$who · \"${c.line}\"" else who, color = theme.cutinText, fontSize = 15.sp)
            }
        }
    }
}
