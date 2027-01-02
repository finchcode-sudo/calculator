package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val REPO = "github.com/finchcode-sudo/calculator"

private class Lib(val name: String, val license: String, val use: String, val url: String)

private val LIBS = listOf(
    Lib("Kotlin · Jetpack Compose · AndroidX", "Apache-2.0", "语言与界面框架、Material 3", "github.com/androidx/androidx"),
    Lib("Chaquopy", "MIT", "在 Android 上运行 Python", "github.com/chaquo/chaquopy"),
    Lib("Python", "PSF", "脚本运行环境", "github.com/python/cpython"),
    Lib("SymPy", "BSD-3-Clause", "符号计算与解方程", "github.com/sympy/sympy"),
    Lib("mpmath", "BSD-3-Clause", "高精度数值计算", "github.com/mpmath/mpmath"),
    Lib("2048", "MIT", "小游戏 © Gabriele Cirulli", "github.com/gabrielecirulli/2048"),
    Lib("Sudoku", "MIT", "数独 © Rob McGuire-Dale", "github.com/robatron/sudoku.js")
)

/** 关于：版本、源码、开源许可 */
@Composable
internal fun AboutView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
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
            Text("关于", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Section("本应用") {
                Text("版本 $version", color = TextLight, fontSize = 16.sp)
                Link(REPO)
            }
            Section("功能") {
                listOf(
                    "科学计算：分数、乘方、开方、对数、三角与度分秒",
                    "解方程、方程组、不等式，绘制函数图像",
                    "微积分、矩阵、复数、集合、统计",
                    "单位转换、日期计算、历史记录"
                ).forEach { Text(it, color = TextSoft, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
            Section("小游戏") {
                Text("俄罗斯方块、合成、叠牌消、飞跃、倒水、节奏、24点、扫雷、贪吃蛇、华容道为本应用自带实现", color = TextSoft, fontSize = 15.sp)
                Text("2048、数独来自开源项目，见下方致谢", color = TextGray, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Section("开源许可与致谢") {
                LIBS.forEach {
                    Text("${it.name}（${it.license}）", color = TextLight, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp))
                    Text(it.use, color = TextGray, fontSize = 14.sp)
                    Link(it.url)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BgKey)
            .padding(14.dp)
    ) {
        Text(title, color = Yellow, fontSize = 18.sp, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
private fun Link(url: String) {
    val uri = LocalUriHandler.current
    Text(
        url,
        color = TextSoft,
        fontSize = 14.sp,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier.clickable { runCatching { uri.openUri("https://$url") } }.padding(vertical = 4.dp)
    )
}
