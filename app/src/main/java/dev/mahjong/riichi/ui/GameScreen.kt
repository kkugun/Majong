package dev.mahjong.riichi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mahjong.riichi.GameViewModel
import dev.mahjong.riichi.PlayerUi
import dev.mahjong.riichi.Prompt
import dev.mahjong.riichi.ResultUi
import dev.mahjong.riichi.UiState
import dev.mahjong.riichi.engine.*


// ======================================================================= 대국 화면

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameScreen(vm: GameViewModel) {
    val ui = vm.ui
    BoxWithConstraints(Modifier.fillMaxSize().background(T.bg)) {
        if (ui == null) return@BoxWithConstraints
        val handW = minOf(34.dp, (maxWidth - 20.dp) / 14.6f)
        val boardSize = minOf(maxWidth - 8.dp, 360.dp)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 6.dp)) {
            // 상대 3명 (왼쪽=상가, 가운데=대면, 오른쪽=하가)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (s in listOf(3, 2, 1)) OpponentCard(ui, s, vm.styles.getOrNull(s)?.name, Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val boardShape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .clip(boardShape)
                        .background(T.felt)
                        .then(T.outline?.let { Modifier.border(2.dp, it, boardShape) } ?: Modifier)
                        .padding(5.dp),
                ) { Board(ui, boardSize - 10.dp) }
            }
            SelfBar(vm, ui)
            ActionBar(vm, ui)
            HandRow(vm, ui, handW)
            Spacer(Modifier.height(8.dp))
        }
        vm.cutin?.let { CutinOverlay(it, vm.names) }
        vm.result?.let { ResultOverlay(vm, ui, it) }
        if (vm.showYaku) {
            AlertDialog(
                onDismissRequest = { vm.showYaku = false },
                title = { Text("역 도감") },
                text = { Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) { YakuList() } },
                confirmButton = { TextButton(onClick = { vm.showYaku = false }) { Text("닫기") } },
            )
        }
    }
}

private fun windChar(w: Int) = Tiles.honorChar(w)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpponentCard(ui: UiState, seat: Int, style: String?, modifier: Modifier) {
    val p = ui.players[seat]
    val active = ui.current == seat
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(T.panel)
            .border(
                if (active) 2.dp else if (T.outline != null) 1.dp else 0.dp,
                if (active) T.accent else T.outline ?: Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .padding(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T.faces?.let { Face(it[seat], 20.dp); Spacer(Modifier.width(4.dp)) }
            Text(windChar(p.wind), color = if (seat == ui.dealer) T.dealer else T.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.width(4.dp))
            Text(p.name, color = T.text, fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            if (p.riichi) Badge("리치", Color(0xFFD32F2F))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${p.score}", color = T.accent, fontWeight = T.titleWeight, fontSize = 15.sp)
            if (style != null) {
                Spacer(Modifier.width(4.dp))
                Text(style, color = T.sub, fontSize = 10.sp, maxLines = 1)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TileBack(9.dp)
            Text(" ×${p.hand.size}", color = T.sub, fontSize = 11.sp)
        }
        if (p.melds.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                p.melds.forEach { MeldView(it, 11.dp) }
            }
        }
    }
}

@Composable
private fun Board(ui: UiState, size: Dp) {
    val tw = size / 17f
    val th = tw * 1.36f
    val pondW = tw * 6
    val pondH = th * 4
    Box(Modifier.size(size)) {
        // 아래(나)
        Box(Modifier.align(Alignment.BottomCenter).size(pondW, pondH)) { Pond(ui, 0, tw) }
        // 오른쪽(하가)
        Box(Modifier.align(Alignment.CenterEnd).size(pondH, pondW), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(pondW, pondH).rotate(-90f)) { Pond(ui, 1, tw) }
        }
        // 위(대면)
        Box(Modifier.align(Alignment.TopCenter).size(pondW, pondH).rotate(180f)) { Pond(ui, 2, tw) }
        // 왼쪽(상가)
        Box(Modifier.align(Alignment.CenterStart).size(pondH, pondW), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(pondW, pondH).rotate(90f)) { Pond(ui, 3, tw) }
        }
        // 가운데 정보
        Column(
            Modifier.align(Alignment.Center).size(pondW).clip(RoundedCornerShape(8.dp)).background(T.feltDark)
                .then(T.outline?.let { Modifier.border(1.5.dp, it, RoundedCornerShape(8.dp)) } ?: Modifier).padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(ui.round, color = T.text, fontWeight = T.titleWeight, fontSize = 16.sp)
            Text("${ui.honba}본장 · 공탁 ${ui.sticks}", color = T.sub, fontSize = 10.sp)
            if (ui.extension) Text("서입 · 3만점 넘으면 끝", color = T.dealer, fontSize = 9.sp)
            Text("남은 패 ${ui.wallLeft}", color = T.accent, fontSize = 11.sp)
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                ui.dora.forEach { TileFace(it, tw * 0.85f) }
            }
            Text("도라 표시패", color = T.sub, fontSize = 9.sp)
        }
    }
}

@Composable
private fun Pond(ui: UiState, seat: Int, tw: Dp) {
    val pond = ui.players[seat].pond
    val rows = if (pond.size <= 18) pond.chunked(6) else pond.take(18).chunked(6) + listOf(pond.drop(18))
    Column {
        rows.forEachIndexed { ri, row ->
            Row {
                row.forEachIndexed { ci, pt ->
                    val isLast = ui.lastDiscarder == seat && ri == rows.size - 1 && ci == row.size - 1 && !pt.called
                    val pop = rememberPop(pt.id)
                    TileFace(
                        pt.id, tw,
                        modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop },
                        dim = pt.called,
                        highlight = isLast,
                        mark = if (pt.riichi) Color(0xFFD32F2F) else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelfBar(vm: GameViewModel, ui: UiState) {
    val p = ui.players[0]
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T.faces?.let { Face(it[0], 24.dp); Spacer(Modifier.width(6.dp)) }
        Text(windChar(p.wind), color = if (ui.dealer == 0) T.dealer else T.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.width(6.dp))
        Text("${p.score}", color = T.accent, fontWeight = T.titleWeight, fontSize = 16.sp)
        if (p.riichi) { Spacer(Modifier.width(6.dp)); Badge("리치", Color(0xFFD32F2F)) }
        Spacer(Modifier.width(8.dp))
        // 탭할 때마다: 끄기 → 균형 → 스피드 → 고득점 → 안전 → 끄기
        val st = vm.settings
        SmallChip(if (st.hints) "힌트 " + Advisor.STYLE_NAMES[st.adviceStyle.coerceIn(0, 3)] else "힌트 OFF", st.hints) {
            vm.updateSettings(
                when {
                    !st.hints -> st.copy(hints = true, adviceStyle = 0)
                    st.adviceStyle >= Advisor.STYLE_NAMES.size - 1 -> st.copy(hints = false)
                    else -> st.copy(adviceStyle = st.adviceStyle + 1)
                }
            )
        }
        Spacer(Modifier.width(4.dp))
        SmallChip("역", false) { vm.showYaku = true }
        Spacer(Modifier.weight(1f))
        MeldsRow(p.melds, 17.dp)
    }
}

@Composable
private fun SmallChip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (on) T.chipOnText else T.text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) T.chipOn else T.chipOff)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun ActionBar(vm: GameViewModel, ui: UiState) {
    Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.CenterStart) {
        when (val pr = vm.prompt) {
            is Prompt.Turn -> TurnButtons(vm, ui, pr)
            is Prompt.Call -> CallButtons(vm, ui, pr)
            null -> {
                val cur = ui.current
                val text = if (cur == 0) "" else "${ui.players[cur].name} 차례…"
                Text(text, color = T.sub, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ActionButton(text: String, color: Color, rec: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        border = if (rec) BorderStroke(2.5.dp, T.accent) else null,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.height(40.dp),
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

@Composable
private fun TurnButtons(vm: GameViewModel, ui: UiState, pr: Prompt.Turn) {
    val o = pr.opt
    val th = if (vm.settings.hints) vm.turnHint else null
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (o.canTsumo) ActionButton("쯔모", Color(0xFFD32F2F), rec = th?.tsumo == true) { vm.act(TurnAction.Tsumo) }
        if (o.canKyuushu) ActionButton("구종구패", Color(0xFF546E7A), rec = th?.kyuushu == true) { vm.act(TurnAction.Kyuushu) }
        if (o.riichiDiscards.isNotEmpty()) {
            ActionButton(if (vm.riichiMode) "리치 취소" else "리치", Color(0xFFEF6C00), rec = th?.riichi == true && !vm.riichiMode) {
                vm.riichiMode = !vm.riichiMode; vm.selected = null
            }
        }
        for ((type, t) in o.kans) {
            ActionButton("깡 ${Tiles.name(t)}", Color(0xFF6A1B9A)) { vm.act(TurnAction.Kan(type, t)) }
        }
        // 선택한 패를 버렸을 때 대기 안내
        val sel = vm.selected
        val hintText = th?.text ?: ""
        val fromHint = sel == null && !vm.riichiMode && hintText.isNotEmpty()
        val riichiPick: Int? = if (th != null && th.riichi) th.discard else null
        val hint = when {
            vm.riichiMode && sel == null -> "리치할 패를 고르세요" +
                (if (riichiPick != null) " · 추천: ${Tiles.name(Tiles.type(riichiPick))}" else "")
            sel != null -> {
                val p = ui.players[0]
                val waits = HandUtil.waits(p.hand - sel, p.melds.size)
                val danger = th?.danger?.get(sel)?.let { " · ${Advisor.dangerLabel(it)}" } ?: ""
                (if (waits.isNotEmpty()) "대기: " + waits.joinToString(" ") { Tiles.name(it) } + " · " else "") +
                    "한 번 더 눌러 버리기$danger"
            }
            fromHint -> hintText
            o.inRiichi -> "쯔모하거나 패를 눌러 버리세요"
            o.canTsumo || o.kans.isNotEmpty() || o.riichiDiscards.isNotEmpty() -> ""
            else -> "버릴 패를 고르세요"
        }
        if (hint.isNotEmpty()) {
            Text(
                hint, color = if (fromHint) T.hint else T.text, fontSize = 12.sp, maxLines = 3, lineHeight = 15.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CallButtons(vm: GameViewModel, ui: UiState, pr: Prompt.Call) {
    val o = pr.opt
    val hint = if (vm.settings.hints) vm.callHint else null
    val rec = hint?.action
    Column {
        if (hint != null) Text(hint.text, color = T.hint, fontSize = 11.sp, maxLines = 1, lineHeight = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            TileFace(o.tile, 24.dp)
            if (o.canRon) ActionButton("론", Color(0xFFD32F2F), rec = rec == CallAction.Ron) { vm.call(CallAction.Ron) }
            if (o.canPon) ActionButton("퐁", Color(0xFF1565C0), rec = rec == CallAction.Pon) { vm.call(CallAction.Pon) }
            if (o.canKan) ActionButton("깡", Color(0xFF6A1B9A)) { vm.call(CallAction.Kan) }
            for (ch in o.chi) {
                val chiRec = rec == CallAction.Chi(ch)
                Button(
                    onClick = { vm.call(CallAction.Chi(ch)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B), contentColor = Color.White),
                    border = if (chiRec) BorderStroke(2.5.dp, T.accent) else null,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text("치 ", fontWeight = FontWeight.Bold)
                    ch.forEach { TileFace(it, 15.dp) }
                }
            }
            if (rec == CallAction.Pass) {
                OutlinedButton(
                    onClick = { vm.call(CallAction.Pass) }, modifier = Modifier.height(40.dp),
                    border = BorderStroke(2.5.dp, T.accent), contentPadding = PaddingValues(horizontal = 10.dp),
                ) { Text("패스", color = T.text) }
            } else {
                OutlinedButton(onClick = { vm.call(CallAction.Pass) }, modifier = Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("패스", color = T.text)
                }
            }
        }
    }
}

@Composable
private fun HandRow(vm: GameViewModel, ui: UiState, w: Dp) {
    val p = ui.players[0]
    val turn = vm.prompt as? Prompt.Turn
    val allowed: Set<Int> = when {
        turn == null -> emptySet()
        vm.riichiMode -> turn.opt.riichiDiscards.toSet()
        else -> turn.opt.discardable.toSet()
    }
    val drawn = if (p.drawn >= 0 && p.hand.contains(p.drawn)) p.drawn else -1
    val main = (if (drawn >= 0) p.hand - drawn else p.hand).sorted()
    Row(
        Modifier.fillMaxWidth().height(w * 1.36f + 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        main.forEach { HandTile(vm, it, w, allowed, turn) }
        if (drawn >= 0) {
            Spacer(Modifier.width(w * 0.35f))
            HandTile(vm, drawn, w, allowed, turn)
        }
    }
}

@Composable
private fun HandTile(vm: GameViewModel, id: Int, w: Dp, allowed: Set<Int>, turn: Prompt.Turn?) {
    val enabled = turn != null && id in allowed
    val selected = vm.selected == id
    val th = if (vm.settings.hints && turn != null) vm.turnHint else null
    val recommended = th?.discard == id && !selected
    val danger = th?.danger?.get(id) ?: 0
    val src = remember { MutableInteractionSource() }
    val lift by animateDpAsState(if (selected) (-10).dp else 0.dp, label = "lift")
    TileFace(
        id, w,
        recommend = recommended,
        mark = if (danger >= 7) Color(0xFFD32F2F) else null,
        modifier = Modifier
            .offset(y = lift)
            .clickable(interactionSource = src, indication = null, enabled = enabled) {
                if (vm.selected == id) vm.act(TurnAction.Discard(id, riichi = vm.riichiMode))
                else vm.selected = id
            },
        dim = turn != null && !enabled,
        highlight = selected,
    )
}

// ======================================================================= 결과

@Composable
private fun ResultOverlay(vm: GameViewModel, ui: UiState, r: ResultUi) {
    Box(
        Modifier.fillMaxSize().background(T.overlay)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth(0.94f).clip(RoundedCornerShape(14.dp)).background(T.resultBg)
                .then(T.outline?.let { Modifier.border(1.5.dp, it, RoundedCornerShape(14.dp)) } ?: Modifier)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (r) {
                is ResultUi.Win -> WinContent(vm, ui, r.info)
                is ResultUi.Draw -> DrawContent(vm, ui, r.info)
                is ResultUi.Over -> OverContent(vm, r)
            }
        }
    }
}

@Composable
private fun WinContent(vm: GameViewModel, ui: UiState, info: WinInfo) {
    val names = vm.names
    val res = info.result
    val title = if (info.from < 0) "${names[info.winner]} 쯔모!" else "${names[info.winner]} 론!  ← ${names[info.from]}"
    Text(title, color = T.accent, fontSize = 22.sp, fontWeight = T.titleWeight)
    Spacer(Modifier.height(10.dp))
    val concealed = (info.hand - info.winTile).sorted() + info.winTile
    val tw = 22.dp
    TileRow(concealed, tw, gapBeforeLast = true)
    if (info.melds.isNotEmpty()) { Spacer(Modifier.height(4.dp)); MeldsRow(info.melds, tw) }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("도라 ", color = T.text, fontSize = 12.sp)
        info.dora.forEach { TileFace(it, 16.dp) }
        if (info.ura.isNotEmpty()) {
            Text("   뒷도라 ", color = T.text, fontSize = 12.sp)
            info.ura.forEach { TileFace(it, 16.dp) }
        }
    }
    Spacer(Modifier.height(10.dp))
    // 역을 한 줄씩 보여 주고, 마지막에 점수를 세어 올림
    val lines = buildList {
        for (y in res.yaku) add(y.name to if (y.yakuman > 0) "역만" else "${y.han}판")
        if (res.dora > 0) add("도라" to "${res.dora}판")
        if (res.aka > 0) add("적도라" to "${res.aka}판")
        if (res.ura > 0) add("뒷도라" to "${res.ura}판")
    }
    var shown by remember(info) { mutableIntStateOf(0) }
    val gained = info.deltas[info.winner]
    val counter = remember(info) { Animatable(0f) }
    LaunchedEffect(info) {
        for (i in 1..lines.size) { kotlinx.coroutines.delay(260); shown = i }
        kotlinx.coroutines.delay(250)
        shown = lines.size + 1
        counter.animateTo(gained.toFloat(), tween(700))
    }
    Column(Modifier.fillMaxWidth(0.8f)) {
        lines.forEachIndexed { i, (n, v) ->
            if (i < shown) {
                val pop = rememberPop("yaku$i")
                Box(Modifier.graphicsLayer { scaleX = pop; scaleY = pop }) { YakuLine(n, v) }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    if (shown > lines.size) {
        val pop = rememberPop("head")
        Column(Modifier.graphicsLayer { scaleX = pop; scaleY = pop }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (res.limitName.isNotEmpty()) {
                Text(res.limitName, color = T.accent, fontSize = 40.sp, fontWeight = T.titleWeight, lineHeight = 44.sp)
            }
            if (res.yakuman == 0) Text("${res.fu}부 ${res.totalHan}판", color = T.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("+${counter.value.toInt()}점", color = T.accent, fontSize = 22.sp, fontWeight = T.titleWeight)
        }
    }
    Spacer(Modifier.height(10.dp))
    Deltas(vm, ui, info.deltas)
    Spacer(Modifier.height(12.dp))
    Button(onClick = { vm.next() }, modifier = Modifier.fillMaxWidth(0.6f)) { Text("다음") }
}

@Composable
private fun YakuLine(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(name, color = T.text, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = T.hint, fontSize = 15.sp)
    }
}

@Composable
private fun Deltas(vm: GameViewModel, ui: UiState, deltas: IntArray) {
    Column(Modifier.fillMaxWidth(0.8f)) {
        for (i in 0..3) {
            val d = deltas[i]
            Row(Modifier.fillMaxWidth()) {
                Text(vm.names[i], color = T.text, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text("${ui.players[i].score}", color = T.sub, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (d > 0) "+$d" else if (d < 0) "$d" else "±0",
                    color = if (d > 0) plusColor() else if (d < 0) minusColor() else T.sub,
                    fontSize = 14.sp, modifier = Modifier.width(64.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun plusColor() = if (T.light) Color(0xFF2E7D32) else Color(0xFF81C784)

@Composable
private fun minusColor() = if (T.light) Color(0xFFC62828) else Color(0xFFE57373)

private fun abortText(reason: String) = when (reason) {
    "구종구패" -> "첫 쯔모에 요구패가 9종 이상이라 유국을 선언했어요"
    "사풍연타" -> "첫 순에 네 명이 같은 바람패를 버렸어요"
    "사가리치" -> "네 명 모두 리치했어요"
    "사개깡" -> "두 명 이상이 합쳐서 깡을 4번 했어요"
    "삼가화" -> "세 명이 동시에 론했어요"
    else -> ""
}

@Composable
private fun DrawContent(vm: GameViewModel, ui: UiState, info: DrawInfo) {
    val reason = info.reason
    val title = when {
        reason != null -> "도중유국 · $reason"
        info.nagashi.isNotEmpty() -> "유국만관!"
        else -> "유국"
    }
    Text(title, color = T.accent, fontSize = 22.sp, fontWeight = T.titleWeight)
    Spacer(Modifier.height(10.dp))
    if (reason != null) {
        Text(abortText(reason), color = T.text, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("친이 그대로, 본장 +1", color = T.sub, fontSize = 12.sp)
    } else {
        for (i in 0..3) {
            val p = ui.players[i]
            Row(Modifier.fillMaxWidth(0.9f).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(vm.names[i], color = T.text, fontSize = 14.sp, modifier = Modifier.width(52.dp), maxLines = 1)
                Text(if (info.tenpai[i]) "텐파이" else "노텐", color = if (info.tenpai[i]) plusColor() else T.sub, fontSize = 13.sp, modifier = Modifier.width(52.dp))
                if (i in info.nagashi) {
                    Badge("유국만관", Color(0xFFEF6C00))
                } else if (info.tenpai[i]) {
                    TileRow(p.hand.sorted(), 13.dp)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Deltas(vm, ui, info.deltas)
    Spacer(Modifier.height(12.dp))
    Button(onClick = { vm.next() }, modifier = Modifier.fillMaxWidth(0.6f)) { Text("다음") }
}

@Composable
private fun OverContent(vm: GameViewModel, r: ResultUi.Over) {
    Text("최종 결과", color = T.accent, fontSize = 24.sp, fontWeight = T.titleWeight)
    Spacer(Modifier.height(14.dp))
    r.ranking.forEachIndexed { rank, seat ->
        Row(Modifier.fillMaxWidth(0.8f).padding(vertical = 5.dp)) {
            Text("${rank + 1}위", color = if (rank == 0) T.accent else T.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(52.dp))
            Text(vm.names[seat], color = T.text, fontSize = 18.sp)
            Spacer(Modifier.weight(1f))
            Text("${r.scores[seat]}", color = T.text, fontSize = 18.sp)
        }
    }
    Spacer(Modifier.height(16.dp))
    Button(onClick = { vm.toTitle() }, modifier = Modifier.fillMaxWidth(0.6f)) { Text("처음으로") }
}
