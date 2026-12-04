package dev.mahjong.riichi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mahjong.riichi.engine.Meld
import dev.mahjong.riichi.engine.MeldType
import dev.mahjong.riichi.engine.Tiles


@Composable
fun TileFace(
    id: Int,
    w: Dp,
    modifier: Modifier = Modifier,
    dim: Boolean = false,
    highlight: Boolean = false,
    mark: Color? = null,
    /** 힌트 추천 패 (하늘색 굵은 테두리) */
    recommend: Boolean = false,
) {
    val T = LocalTheme.current
    val t = Tiles.type(id)
    val red = Tiles.isRed(id)
    val shape = RoundedCornerShape(w * T.tileRadius)
    val density = LocalDensity.current
    val h = w * 1.36f
    val depth = w * T.tileDepth
    val MAN = T.man; val PIN = T.pin; val SOU = T.sou; val INK = T.ink
    // 이미지 패 디자인: 그림 위에 표시용 테두리만 덧그림
    val img = tileImage(LocalTileSkin.current, t, red)
    if (img != null) {
        Box(modifier.size(w, h).alpha(if (dim) 0.38f else 1f)) {
            Image(painterResource(img), contentDescription = Tiles.name(t), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            val bw = when {
                highlight -> 2.dp
                recommend -> 2.5.dp
                mark != null -> (w * 0.06f).coerceAtLeast(1.5.dp)
                else -> null
            }
            if (bw != null) Box(
                Modifier.size(w * 0.955f, h * 0.966f).border(
                    bw,
                    when { highlight -> Color(0xFFFFC400); recommend -> T.recommend; else -> mark ?: T.tileEdge },
                    RoundedCornerShape(w * 0.12f),
                ),
            )
        }
        return
    }
    // 두께가 있는 테마: 아래에 패 옆면을 깔고 그 위에 앞면
    Box(modifier.size(w, h).alpha(if (dim) 0.38f else 1f)) {
    if (depth > 0.dp) Box(Modifier.size(w, h).clip(shape).background(T.tileShadow))
    Box(
        Modifier
            .size(w, h - depth)
            .clip(shape)
            .background(if (red) T.tileFaceRed else T.tileFace)
            .border(
                when {
                    highlight -> 2.dp
                    recommend -> 2.5.dp
                    mark != null -> (w * 0.06f).coerceAtLeast(1.5.dp)
                    else -> (w * 0.04f).coerceAtLeast(0.6.dp)
                },
                when {
                    highlight -> Color(0xFFFFC400)
                    recommend -> T.recommend
                    else -> mark ?: T.tileEdge
                },
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (t < 27) {
            val suitColor = when (t / 9) { 0 -> MAN; 1 -> PIN; else -> SOU }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    "${t % 9 + 1}",
                    color = if (red) Color(0xFFE91E1E) else if (t / 9 == 0) INK else suitColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(density) { (w * 0.58f).toSp() },
                    lineHeight = with(density) { (w * 0.62f).toSp() },
                )
                Text(
                    listOf("萬", "筒", "索")[t / 9],
                    color = suitColor,
                    fontSize = with(density) { (w * 0.34f).toSp() },
                    lineHeight = with(density) { (w * 0.38f).toSp() },
                )
            }
        } else if (t == Tiles.HAKU) {
            Box(Modifier.size(w * 0.55f, w * 0.78f).border((w * 0.06f).coerceAtLeast(1.dp), PIN, RoundedCornerShape(w * 0.06f)))
        } else {
            Text(
                Tiles.honorChar(t),
                color = when (t) { Tiles.HATSU -> SOU; Tiles.CHUN -> MAN; else -> INK },
                fontWeight = FontWeight.Bold,
                fontSize = with(density) { (w * 0.66f).toSp() },
            )
        }
    }
    }
}

@Composable
fun TileBack(w: Dp, modifier: Modifier = Modifier) {
    val T = LocalTheme.current
    val shape = RoundedCornerShape(w * T.tileRadius)
    val img = tileBackImage(LocalTileSkin.current)
    if (img != null) {
        Image(painterResource(img), contentDescription = null, modifier = modifier.size(w, w * 1.36f), contentScale = ContentScale.FillBounds)
        return
    }
    Box(
        modifier
            .size(w, w * 1.36f)
            .clip(shape)
            .background(T.tileBack)
            .border(1.dp, T.tileBackEdge, shape),
    )
}

@Composable
fun MeldView(meld: Meld, w: Dp) {
    Row(verticalAlignment = Alignment.Bottom) {
        meld.tiles.forEachIndexed { i, id ->
            if (meld.type == MeldType.ANKAN && (i == 0 || i == 3)) TileBack(w)
            else TileFace(id, w, mark = if (id == meld.called) Color(0xFFE65100) else null)
        }
    }
}

@Composable
fun MeldsRow(melds: List<Meld>, w: Dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(w * 0.25f), verticalAlignment = Alignment.Bottom) {
        melds.forEach { MeldView(it, w) }
    }
}

@Composable
fun TileRow(ids: List<Int>, w: Dp, gapBeforeLast: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom) {
        ids.forEachIndexed { i, id ->
            if (gapBeforeLast && i == ids.size - 1) Spacer(Modifier.width(w * 0.3f))
            TileFace(id, w)
        }
    }
}

@Composable
fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = modifier.clip(RoundedCornerShape(4.dp)).background(color).padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
