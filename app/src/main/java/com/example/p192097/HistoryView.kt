package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class HistoryAction { EDIT, GRAPH, SOLVE }

private fun day(time: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(time))

/** 历史记录页：按日期分组，最新的在最下面 */
@Composable
internal fun HistoryView(
    entries: List<Entry>,
    onPick: (Entry, HistoryAction) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var asking by remember { mutableStateOf(false) }
    val today = day(System.currentTimeMillis())
    val yesterday = day(System.currentTimeMillis() - 86_400_000L)
    Column(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        val list = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, entries.size - 1))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
            itemsIndexed(entries) { i, entry ->
                val date = day(entry.time)
                if (i == 0 || day(entries[i - 1].time) != date) {
                    Box(Modifier.fillMaxWidth().background(BgKey).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            when (date) {
                                today -> "今天"
                                yesterday -> "昨天"
                                else -> date
                            },
                            color = TextSoft,
                            fontSize = 16.sp
                        )
                    }
                }
                Item(entry) { onPick(entry, it) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(BgKey))
            }
        }
        if (entries.isEmpty()) {
            Text("还没有记录", color = TextGray, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Button("清空记录") { if (entries.isNotEmpty()) asking = true }
            Button("返回", onClose)
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text("清空全部历史记录？") },
            confirmButton = { TextButton(onClick = { asking = false; onClear() }) { Text("清空") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun Item(entry: Entry, onPick: (HistoryAction) -> Unit) {
    // 只用来显示：光标放到别处，点了也不改
    val shown = remember(entry) {
        Editor().also {
            it.load(entry.formula)
            it.moveTo(Seq(), 0)
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.End
    ) {
        Box(Modifier.clickable { onPick(HistoryAction.EDIT) }.padding(4.dp)) { Pencil() }
        val items = shown.root.items
        val breaks = items.indices.filter { (items[it] as? Atom)?.show == "\n" }
        val lines = (listOf(-1) + breaks).zip(breaks + items.size)
            .map { (a, b) -> a + 1 to b }
            .filter { (from, to) -> to > from }
        lines.forEach { (from, to) -> MathLine(shown, from, to, 0, alignEnd = true) { _, _ -> } }
        val answer = entry.result.trim()
        if ('⟦' in answer || '/' in answer) {
            answer.split("\n").take(6).forEachIndexed { i, line ->
                val text = Markup.fraction(line)
                RichLine(if (i == 0) "=$text" else text, 20.sp, Yellow)
            }
        } else if (entry.result.isNotEmpty()) {
            Text(
                mathText("=" + entry.result.trim()),
                color = Yellow,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.End,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
        val sides = shown.sides()
        val action = when {
            shown.isSystem() -> "求解方程" to HistoryAction.SOLVE
            sides != null && '?' !in sides.first && '?' !in sides.second -> "绘制图像" to HistoryAction.GRAPH
            else -> null
        }
        action?.let { (label, kind) ->
            Text(label, color = Yellow, fontSize = 17.sp, modifier = Modifier.clickable { onPick(kind) }.padding(top = 10.dp, start = 12.dp))
        }
    }
}

@Composable
private fun Pencil() {
    val ink = TextSoft
    Canvas(Modifier.size(18.dp)) {
        val s = size.minDimension
        val outline = Path().apply {
            moveTo(s * 0.08f, s * 0.92f)
            lineTo(s * 0.14f, s * 0.66f)
            lineTo(s * 0.68f, s * 0.10f)
            lineTo(s * 0.90f, s * 0.32f)
            lineTo(s * 0.34f, s * 0.86f)
            close()
        }
        drawPath(outline, ink, style = Stroke(1.6.dp.toPx()))
        drawLine(ink, Offset(s * 0.56f, s * 0.22f), Offset(s * 0.78f, s * 0.44f), 1.6.dp.toPx())
    }
}

@Composable
private fun Button(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color.Black,
        fontSize = 17.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(50))
            .background(Yellow)
            .clickable { onClick() }
            .padding(vertical = 12.dp)
    )
}
