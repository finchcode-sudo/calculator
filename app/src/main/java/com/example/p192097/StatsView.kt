package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 统计页：用下面的键盘一个个录入数据，结果实时更新 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val clipboard = LocalClipboardManager.current
    var data by rememberSaveable { mutableStateOf("") } // 已录入的数，空格分隔
    var input by rememberSaveable { mutableStateOf("") }
    val numbers = data.split(' ').filter { it.isNotEmpty() }
    val rows = remember(data) { Stats.of(data) }

    fun add() {
        val n = input.removeSuffix(".")
        if (n.isNotEmpty() && n != "-") data = (numbers + n).joinToString(" ")
        input = ""
    }
    fun paste() {
        val found = clipboard.getText()?.text.orEmpty().replace('−', '-')
            .split(Regex("[\\s,，、;；]+"))
            .filter { it.toDoubleOrNull()?.isFinite() == true }
        if (found.isNotEmpty()) data = (numbers + found).joinToString(" ")
    }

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
            Text("统计", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
            Text(
                "粘贴",
                color = Yellow,
                fontSize = 16.sp,
                modifier = Modifier.align(Alignment.CenterEnd).clickable { paste() }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // 已录入的数据，点一下删掉
        val scroll = rememberScrollState()
        LaunchedEffect(numbers.size, scroll.maxValue) { scroll.animateScrollTo(scroll.maxValue) }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(min = 64.dp, max = 132.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BgKey)
                .verticalScroll(scroll)
                .padding(10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (numbers.isEmpty()) {
                Text("还没有数据", color = TextGray, fontSize = 15.sp)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    numbers.forEachIndexed { i, n ->
                        Text(
                            "$n  ×",
                            color = TextLight,
                            fontSize = 17.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(BgMain)
                                .clickable { data = numbers.filterIndexed { j, _ -> j != i }.joinToString(" ") }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 结果，两列
        // weight 要放在 Box 上：SelectionContainer 会丢掉它，把键盘挤扁
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SelectionContainer {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    rows.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (name, value) ->
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(BgKey).padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(name, color = TextGray, fontSize = 13.sp)
                                    Text(value, color = TextLight, fontSize = if (value.length > 12) 14.sp else 18.sp)
                                }
                            }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 正在输入的数
        Box(Modifier.fillMaxWidth().background(BgKey).padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.CenterEnd) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    input.ifEmpty { "输入一个数，按“添加”" },
                    color = if (input.isEmpty()) TextGray else TextLight,
                    fontSize = if (input.isEmpty()) 16.sp else 28.sp
                )
                Box(Modifier.padding(start = 2.dp).size(2.dp, 26.dp).background(Yellow))
            }
        }

        fun press(key: String) {
            val last = key == "⌫" && input.removePrefix("-").length <= 1
            input = if (last) "" else Units.type(input.ifEmpty { "0" }, key)
        }
        Row(Modifier.fillMaxWidth().height(240.dp).background(BgKey)) {
            Column(Modifier.weight(3f)) {
                listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("±", "0", ".")).forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        row.forEach { k -> Key(k, Modifier.weight(1f).fillMaxHeight()) { press(k) } }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Key("⌫", Modifier.fillMaxWidth().weight(1f)) { press("⌫") }
                Key("清空", Modifier.fillMaxWidth().weight(1f)) { data = ""; input = "" }
                Key("添加", Modifier.fillMaxWidth().weight(2f), primary = true) { add() }
            }
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.padding(0.5.dp).background(if (primary) Yellow else BgMain.copy(alpha = 0.35f)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.Black else TextLight, fontSize = if (label.length > 1) 19.sp else 24.sp)
    }
}
