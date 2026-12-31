package com.example.p192097

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private class Game(val title: String, val id: String, val icon: String)

private val GAMES = listOf(
    Game("俄罗斯方块", "blocks", "🧱"),
    Game("合成", "merge", "🍉"),
    Game("叠牌消", "stack", "🀄"),
    Game("飞跃", "fly", "🐤"),
    Game("倒水", "water", "🧪"),
    Game("节奏", "beat", "🎵"),
    Game("2048", "2048", "🔢"),
    Game("数独", "sudoku", "✏️"),
    Game("24点", "24", "🃏"),
    Game("扫雷", "mines", "💣"),
    Game("贪吃蛇", "snake", "🐍"),
    Game("华容道", "slide", "🧩")
)

/** 数字游戏：网页游戏打包在 assets/games 里，离线运行（第三方的许可证在各自目录） */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GamesView(onClose: () -> Unit) {
    // 空串表示在游戏列表
    var game by rememberSaveable { mutableStateOf("") }
    val back = { if (game.isEmpty()) onClose() else game = "" }
    BackHandler(onBack = back)

    Column(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp)) {
            Text(
                "←",
                color = TextLight,
                fontSize = 26.sp,
                modifier = Modifier.align(Alignment.CenterStart).clickable { back() }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                GAMES.find { it.id == game }?.title ?: "游戏",
                color = TextLight,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (game.isEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(GAMES) {
                    Column(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BgKey)
                            .clickable { game = it.id },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(it.icon, fontSize = 36.sp)
                        Text(it.title, color = TextLight, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        } else {
            key(game) {
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true // 保存进度
                            settings.mediaPlaybackRequiresUserGesture = false
                            loadUrl("file:///android_asset/games/$game/index.html")
                        }
                    },
                    onRelease = { it.destroy() }
                )
            }
        }
    }
}
