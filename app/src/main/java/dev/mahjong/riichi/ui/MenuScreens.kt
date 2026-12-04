package dev.mahjong.riichi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mahjong.riichi.GameViewModel
import dev.mahjong.riichi.THEME_AI_NAMES
import dev.mahjong.riichi.THEME_AI_STYLES
import dev.mahjong.riichi.engine.Advisor
import dev.mahjong.riichi.engine.AiStyles
import dev.mahjong.riichi.THEME_NAMES
import dev.mahjong.riichi.engine.Tiles


val LEVEL_NAMES = listOf("쉬움", "보통", "어려움")
private val SPEED_NAMES = listOf("빠르게", "보통", "느리게")

// ======================================================================= 타이틀

@Composable
fun TitleScreen(vm: GameViewModel) {
    Column(
        Modifier.fillMaxSize().background(T.bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(4 * 33, 4 * 27, 1 * 4 + 1, 16, 4 * 22 + 1).forEach { TileFace(it, 44.dp) }
        }
        Spacer(Modifier.height(24.dp))
        Text("리치 마작", color = T.text, fontSize = 36.sp, fontWeight = T.titleWeight)
        Text("나 vs AI 3명 · AI ${LEVEL_NAMES[vm.settings.level]}", color = T.sub, fontSize = 16.sp)
        Spacer(Modifier.height(32.dp))
        vm.saved?.let { s ->
            val st = s.start
            val label = "이어하기 · ${Tiles.honorChar(st.roundWind)}${st.roundNumber + 1}국 · ${st.scores[0]}점"
            Button(
                onClick = { vm.resume() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF6C00), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth(0.8f).height(52.dp),
            ) { Text(label, fontSize = 16.sp) }
            Spacer(Modifier.height(12.dp))
        }
        Button(onClick = { vm.start(false) }, modifier = Modifier.fillMaxWidth(0.8f).height(52.dp)) {
            Text("동풍전 시작", fontSize = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { vm.start(true) }, modifier = Modifier.fillMaxWidth(0.8f).height(52.dp)) {
            Text("반장전 시작", fontSize = 18.sp, color = T.text)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { vm.go(GameViewModel.Screen.SETTINGS) }) { Text("설정", color = T.text, fontSize = 16.sp) }
            TextButton(onClick = { vm.go(GameViewModel.Screen.STATS) }) { Text("전적", color = T.text, fontSize = 16.sp) }
            TextButton(onClick = { vm.go(GameViewModel.Screen.YAKU) }) { Text("역 도감", color = T.text, fontSize = 16.sp) }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "25000점 시작 · 적도라 3장 · 쿠이탕 있음 · 더블론\n도중유국 · 유국만관 · 30000점 미만이면 서입",
            color = T.sub, fontSize = 12.sp, lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
    }
}

// ======================================================================= 공통

@Composable
private fun MenuPage(title: String, vm: GameViewModel, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(T.bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.go(GameViewModel.Screen.TITLE) }) { Text("← 뒤로", color = T.text, fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            Text(title, color = T.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Choices(names: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        names.forEachIndexed { i, n ->
            if (i == selected) {
                Button(onClick = { onPick(i) }) { Text(n) }
            } else {
                OutlinedButton(onClick = { onPick(i) }) { Text(n, color = T.text) }
            }
        }
    }
}

@Composable
private fun GridChoices(names: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        names.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    if (i == selected) {
                        Button(onClick = { onPick(i) }, modifier = Modifier.weight(1f)) { Text(names[i]) }
                    } else {
                        OutlinedButton(onClick = { onPick(i) }, modifier = Modifier.weight(1f)) { Text(names[i], color = T.text) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, sub: String? = null) {
    Spacer(Modifier.height(14.dp))
    Text(text, color = T.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    if (sub != null) Text(sub, color = T.sub, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SwitchRow(label: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = T.text, fontSize = 16.sp)
            Text(sub, color = T.sub, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ======================================================================= 설정

@Composable
fun SettingsScreen(vm: GameViewModel) {
    val s = vm.settings
    MenuPage("설정", vm) {
        SectionTitle("테마", "색, 패 모양, 연출, AI 이름이 바뀌어요")
        GridChoices(THEME_NAMES, s.theme) { vm.updateSettings(s.copy(theme = it)) }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            T.faces?.let { Face(it[0], 30.dp); Spacer(Modifier.width(6.dp)) }
            listOf(4 * 1, 4 * 13, 4 * 22 + 1, 4 * 31, 4 * 33).forEach { TileFace(it, 30.dp) }
            TileBack(30.dp)
        }
        SectionTitle("패 디자인", "패 그림만 바뀌어요. 테마와 따로 고를 수 있어요")
        GridChoices(TILE_SKIN_NAMES, s.tileSkin) { vm.updateSettings(s.copy(tileSkin = it)) }
        SectionTitle("AI 성격", "같은 난이도라도 성격마다 치는 방식이 달라요")
        val ti = s.theme.coerceIn(0, 3)
        THEME_AI_NAMES[ti].forEachIndexed { i, n ->
            val sty = AiStyles.of(THEME_AI_STYLES[ti][i])
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(n, color = T.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
                Text(sty.name, color = T.accent, fontSize = 13.sp, modifier = Modifier.width(64.dp))
                Text(sty.desc, color = T.sub, fontSize = 12.sp)
            }
        }
        SwitchRow("판마다 무작위 성격", "공격·수비·스피드·큰손·균형 중 무작위 3명", s.randomStyles) { vm.updateSettings(s.copy(randomStyles = it)) }
        SectionTitle("AI 난이도", "새로 시작하는 대국부터 적용돼요")
        Choices(LEVEL_NAMES, s.level) { vm.updateSettings(s.copy(level = it)) }
        Text(
            when (s.level) {
                0 -> "가끔 엉뚱한 패를 버리고 수비를 거의 안 해요"
                1 -> "패효율 중심, 리치가 걸리면 기본 수비"
                else -> "울은 상대도 경계, 비싼 손은 다마텐, 오라스 순위 고려"
            },
            color = T.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
        )
        SectionTitle("AI 속도")
        Choices(SPEED_NAMES, s.speed) { vm.updateSettings(s.copy(speed = it)) }
        SectionTitle("도움")
        SwitchRow("실시간 힌트", "추천 버림패, 대기패, 리치·울기 추천, 위험패 표시", s.hints) { vm.updateSettings(s.copy(hints = it)) }
        Text("추천 스타일", color = T.text, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
        GridChoices(Advisor.STYLE_NAMES, s.adviceStyle) { vm.updateSettings(s.copy(adviceStyle = it)) }
        Text(Advisor.STYLE_DESCS[s.adviceStyle.coerceIn(0, 3)], color = T.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text("대국 중 '힌트' 버튼을 누를 때마다 스타일이 바뀌어요", color = T.sub, fontSize = 11.sp)
        SectionTitle("소리 · 진동")
        SwitchRow("효과음", "타패·울기·화료 소리", s.sound) { vm.updateSettings(s.copy(sound = it)) }
        SwitchRow("진동", "화료할 수 있을 때와 화료했을 때", s.vibrate) { vm.updateSettings(s.copy(vibrate = it)) }
    }
}

// ======================================================================= 전적

@Composable
fun StatsScreen(vm: GameViewModel) {
    val st = vm.stats
    var confirm by remember { mutableStateOf(false) }
    fun pct(a: Int, b: Int) = if (b == 0) "-" else "%.1f%%".format(a * 100.0 / b)
    MenuPage("전적", vm) {
        if (st.games == 0 && st.hands == 0) {
            Text("아직 기록이 없어요. 한 판 끝내면 여기에 쌓여요.", color = T.sub, fontSize = 14.sp)
        }
        StatLine("대국 수", "${st.games}판")
        val avgRank = if (st.games == 0) "-" else "%.2f".format(st.ranks.mapIndexed { i, c -> (i + 1) * c }.sum().toDouble() / st.games)
        StatLine("평균 순위", avgRank)
        st.ranks.forEachIndexed { i, c -> StatLine("${i + 1}위", "${c}회 (${pct(c, st.games)})") }
        StatLine("평균 최종 점수", if (st.games == 0) "-" else "${st.scoreSum / st.games}점")
        Spacer(Modifier.height(10.dp))
        StatLine("국 수", "${st.hands}국")
        StatLine("화료율", pct(st.wins, st.hands))
        StatLine("방총률", pct(st.dealIns, st.hands))
        StatLine("리치율", pct(st.riichis, st.hands))
        StatLine("평균 화료 점수", if (st.wins == 0) "-" else "${st.winPoints / st.wins}점")
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = { confirm = true }) { Text("전적 초기화", color = Color(0xFFE57373)) }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("전적 초기화") },
            text = { Text("지금까지의 기록을 모두 지울까요?") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.resetStats() }) { Text("지우기") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = T.text, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = T.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

// ======================================================================= 역 도감

private class YakuEntry(val name: String, val han: String, val desc: String)

private val YAKU_GROUPS: List<Pair<String, List<YakuEntry>>> = listOf(
    "1판" to listOf(
        YakuEntry("리치", "1판 · 멘젠", "멘젠 텐파이에서 1000점을 걸고 선언"),
        YakuEntry("일발", "1판 · 리치", "리치 후 한 바퀴 안에 화료 (울기가 나오면 무효)"),
        YakuEntry("멘젠쯔모", "1판 · 멘젠", "울지 않고 쯔모 화료"),
        YakuEntry("탕야오", "1판", "2~8 수패만으로 완성 (울어도 됨)"),
        YakuEntry("핑후", "1판 · 멘젠", "몸통이 전부 슌쯔, 역패 아닌 머리, 양면 대기"),
        YakuEntry("이페코", "1판 · 멘젠", "같은 슌쯔 2개 (예: 234만 234만)"),
        YakuEntry("역패", "1판", "백·발·중, 자풍, 장풍의 커쯔(3장)"),
        YakuEntry("영상개화", "1판", "깡 후 영상패로 쯔모 화료"),
        YakuEntry("창깡", "1판", "남이 가깡한 패로 론"),
        YakuEntry("해저로월 / 하저로어", "1판", "마지막 패로 쯔모 / 마지막 버림패로 론"),
    ),
    "2판" to listOf(
        YakuEntry("더블 리치", "2판 · 멘젠", "첫 순에 울기 없이 리치"),
        YakuEntry("치또이츠", "2판 · 멘젠", "서로 다른 또이츠 7개"),
        YakuEntry("또이또이", "2판", "몸통이 전부 커쯔"),
        YakuEntry("산안커", "2판", "울지 않은 커쯔 3개"),
        YakuEntry("삼색동순", "2판 (울면 1판)", "만·통·삭 같은 숫자 슌쯔 (예: 345 세 종류)"),
        YakuEntry("삼색동각", "2판", "만·통·삭 같은 숫자 커쯔"),
        YakuEntry("일기통관", "2판 (울면 1판)", "한 종류로 123 456 789"),
        YakuEntry("찬타", "2판 (울면 1판)", "모든 몸통과 머리에 요구패(1·9·자패) 포함"),
        YakuEntry("산깡쯔", "2판", "깡 3개"),
        YakuEntry("소삼원", "2판", "삼원패 중 2개 커쯔 + 1개 머리"),
        YakuEntry("혼노두", "2판", "1·9·자패만으로 완성"),
    ),
    "3판 이상" to listOf(
        YakuEntry("혼일색", "3판 (울면 2판)", "한 종류 수패 + 자패"),
        YakuEntry("준찬타", "3판 (울면 2판)", "모든 몸통과 머리에 1·9 포함, 자패 없음"),
        YakuEntry("량페코", "3판 · 멘젠", "이페코 2개"),
        YakuEntry("청일색", "6판 (울면 5판)", "한 종류 수패만으로 완성"),
    ),
    "역만" to listOf(
        YakuEntry("국사무쌍", "역만", "1·9·자패 13종 모두 + 그중 하나 한 장 더"),
        YakuEntry("스안커", "역만", "울지 않은 커쯔 4개"),
        YakuEntry("대삼원", "역만", "백·발·중 모두 커쯔"),
        YakuEntry("소사희 / 대사희", "역만", "동남서북 중 3개 커쯔+1개 머리 / 4개 모두 커쯔"),
        YakuEntry("자일색", "역만", "자패만으로 완성"),
        YakuEntry("청노두", "역만", "1·9 수패만으로 완성"),
        YakuEntry("녹일색", "역만", "2·3·4·6·8삭과 발만으로 완성"),
        YakuEntry("구련보등", "역만", "한 종류로 1112345678999 + 아무거나 한 장"),
        YakuEntry("스깡쯔", "역만", "깡 4개"),
        YakuEntry("천화 / 지화", "역만", "친이 배패로 화료 / 자가 첫 쯔모로 화료"),
    ),
    "알아두면 좋은 규칙" to listOf(
        YakuEntry("도라", "판수에 더함", "도라 표시패의 다음 패. 적5와 뒷도라(리치 화료 시)도 1판씩"),
        YakuEntry("후리텐", "론 불가", "내가 버린 패로 완성되는 대기면 론 못 함 (쯔모는 가능)"),
        YakuEntry("유국만관", "만관", "유국 때 버린 패가 전부 1·9·자패이고 울려가지 않음"),
        YakuEntry("도중유국", "다시", "구종구패, 사풍연타, 사가리치, 사개깡, 삼가화"),
    ),
)

@Composable
fun YakuList() {
    Column {
        for ((group, list) in YAKU_GROUPS) {
            Spacer(Modifier.height(10.dp))
            Text(group, color = T.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            for (y in list) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row {
                        Text(y.name, color = T.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(y.han, color = T.hint, fontSize = 13.sp)
                    }
                    Text(y.desc, color = T.sub, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun YakuScreen(vm: GameViewModel) {
    MenuPage("역 도감", vm) { YakuList() }
}
