package com.example.p192097

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

private val GAMES = listOf(
    "俄罗斯方块" to "blocks", "合成" to "merge", "叠牌消" to "stack", "飞跃" to "fly", "倒水" to "water", "节奏" to "beat",
    "2048" to "2048", "数独" to "sudoku", "24点" to "24", "扫雷" to "mines", "贪吃蛇" to "snake", "华容道" to "slide"
)

/** 数字游戏：网页游戏打包在 assets/games 里，离线运行（第三方的许可证在各自目录） */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GamesView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var game by rememberSaveable { mutableStateOf("blocks") }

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
                modifier = Modifier.align(Alignment.CenterStart).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(
                Modifier.align(Alignment.Center).padding(start = 56.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GAMES.forEach { (title, id) ->
                    Text(
                        title,
                        color = if (game == id) Yellow else TextGray,
                        fontSize = 20.sp,
                        modifier = Modifier.clickable { game = id }.padding(8.dp)
                    )
                }
            }
        }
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
