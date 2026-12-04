package dev.mahjong.riichi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.mahjong.riichi.ui.GameScreen
import dev.mahjong.riichi.ui.LocalTheme
import dev.mahjong.riichi.ui.LocalTileSkin
import dev.mahjong.riichi.ui.themeOf
import dev.mahjong.riichi.ui.themedTypography
import dev.mahjong.riichi.ui.SettingsScreen
import dev.mahjong.riichi.ui.StatsScreen
import dev.mahjong.riichi.ui.TitleScreen
import dev.mahjong.riichi.ui.YakuScreen

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val theme = themeOf(vm.settings.theme)
            MaterialTheme(
                colorScheme = if (theme.light) lightColorScheme() else darkColorScheme(),
                typography = themedTypography(theme.font),
            ) {
              CompositionLocalProvider(LocalTheme provides theme, LocalTileSkin provides vm.settings.tileSkin) {
                when (vm.screen) {
                    GameViewModel.Screen.TITLE -> TitleScreen(vm)
                    GameViewModel.Screen.SETTINGS -> {
                        BackHandler { vm.go(GameViewModel.Screen.TITLE) }
                        SettingsScreen(vm)
                    }
                    GameViewModel.Screen.STATS -> {
                        BackHandler { vm.go(GameViewModel.Screen.TITLE) }
                        StatsScreen(vm)
                    }
                    GameViewModel.Screen.YAKU -> {
                        BackHandler { vm.go(GameViewModel.Screen.TITLE) }
                        YakuScreen(vm)
                    }
                    GameViewModel.Screen.GAME -> {
                        var confirmExit by remember { mutableStateOf(false) }
                        BackHandler { confirmExit = true }
                        GameScreen(vm)
                        if (confirmExit) {
                            AlertDialog(
                                onDismissRequest = { confirmExit = false },
                                title = { Text("대국 그만두기") },
                                text = { Text("처음 화면으로 갈까요? 지금 국의 처음부터 '이어하기'로 다시 할 수 있어요.") },
                                confirmButton = { TextButton(onClick = { confirmExit = false; vm.toTitle() }) { Text("그만두기") } },
                                dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("계속하기") } },
                            )
                        }
                    }
                }
              }
            }
        }
    }
}
