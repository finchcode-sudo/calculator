package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 单位转换器 */
@Composable
internal fun UnitView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var tab by rememberSaveable { mutableStateOf(0) }
    val category = Units.categories[tab]
    var from by rememberSaveable(tab) { mutableStateOf(category.from) }
    var to by rememberSaveable(tab) { mutableStateOf(category.to) }
    var input by rememberSaveable(tab) { mutableStateOf("1") }
    var keypad by rememberSaveable { mutableStateOf(true) }
    val radix = category.name == "进制"
    fun result(unit: Int) = Units.result(category, input, from, unit)
    val shown = if (radix) input else Units.group(input)
    // 换了进制后原来的数字可能不合法
    fun pickFrom(unit: Int) {
        if (radix && !Units.isDigitOf(input, Units.base(category, unit))) input = "1"
        from = unit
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
            Text("单位转换器", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Units.categories.forEachIndexed { i, c ->
                Text(
                    c.name,
                    color = if (i == tab) androidx.compose.ui.graphics.Color.Black else TextSoft,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (i == tab) Yellow else BgMain)
                        .clickable { tab = i }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
        Box(Modifier.fillMaxWidth().background(BgKey), contentAlignment = Alignment.Center) {
            Row(Modifier.fillMaxWidth()) {
                Side(shown, true, category, from) { pickFrom(it) }
                Side(result(to), false, category, to) { to = it }
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(BgMain)
                    .clickable { val t = from; pickFrom(to); to = t },
                contentAlignment = Alignment.Center
            ) { Text("⇄", color = TextLight, fontSize = 22.sp) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            category.units.forEachIndexed { i, unit ->
                if (i != from) {
                    Row(
                        Modifier.fillMaxWidth().clickable { to = i }.padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$shown ${category.units[from].name} = ${result(i)}", color = TextSoft, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text(unit.name, color = TextSoft, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        // 收起 / 展开数字键盘
        Box(
            Modifier.fillMaxWidth().background(BgKey).clickable { keypad = !keypad }.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val ink = TextSoft
            Canvas(Modifier.size(28.dp, 22.dp)) {
                val w = 2.dp.toPx()
                for (row in 0..2) for (col in 0..2) {
                    val x = col * size.width * 0.36f
                    val y = row * size.height * 0.25f + w
                    drawLine(ink, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x + size.width * 0.26f, y), w)
                }
                val tip = androidx.compose.ui.geometry.Offset(size.width / 2, if (keypad) size.height else size.height * 0.78f)
                val arm = if (keypad) -size.height * 0.18f else size.height * 0.18f
                drawLine(ink, tip, androidx.compose.ui.geometry.Offset(tip.x - size.width * 0.16f, tip.y + arm), w)
                drawLine(ink, tip, androidx.compose.ui.geometry.Offset(tip.x + size.width * 0.16f, tip.y + arm), w)
            }
        }
        if (keypad && radix) {
            val base = Units.base(category, from)
            Column(Modifier.fillMaxWidth().height(256.dp).background(BgKey)) {
                listOf(
                    listOf("A", "B", "C", "D"), listOf("7", "8", "9", "E"), listOf("4", "5", "6", "F"),
                    listOf("1", "2", "3", "⌫"), listOf("0", "00", "清空")
                ).forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        row.forEach { k ->
                            val usable = k == "⌫" || k == "清空" || Units.isDigitOf(k, base)
                            Key(k, Modifier.weight(if (k == "清空") 2f else 1f).fillMaxHeight(), usable) {
                                input = Units.typeDigit(input, k, base)
                            }
                        }
                    }
                }
            }
        } else if (keypad) {
            // 温度可以是负数，00 换成 ±
            val extra = if (category.name == "温度") "±" else "00"
            Row(Modifier.fillMaxWidth().height(256.dp).background(BgKey)) {
                Column(Modifier.weight(3f)) {
                    listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("0", extra, ".")).forEach { row ->
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            row.forEach { k -> Key(k, Modifier.weight(1f).fillMaxHeight()) { input = Units.type(input, k) } }
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    listOf("C", "⌫").forEach { k -> Key(k, Modifier.fillMaxWidth().weight(1f)) { input = Units.type(input, k) } }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Side(text: String, active: Boolean, category: Units.Category, unit: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.weight(1f).padding(horizontal = 24.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = TextLight, fontSize = if (text.length > 10) 17.sp else 24.sp, maxLines = 2, modifier = Modifier.weight(1f, fill = false))
            if (active) Box(Modifier.padding(start = 2.dp).size(2.dp, 24.dp).background(Yellow))
        }
        Box {
            Text(
                "${category.units[unit].name} ▾",
                color = TextSoft,
                fontSize = 17.sp,
                modifier = Modifier.clickable { open = true }.padding(top = 10.dp, start = 8.dp, end = 8.dp)
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                category.units.forEachIndexed { i, u ->
                    DropdownMenuItem(text = { Text(u.name) }, onClick = { onPick(i); open = false })
                }
            }
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, usable: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.padding(0.5.dp).background(BgMain.copy(alpha = 0.35f)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (usable) TextLight else TextLight.copy(alpha = 0.25f), fontSize = 24.sp) }
}
