package com.example.p192097

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** 一行公式（最外层 Seq 的 from..to），超宽时左右滑动 */
@Composable
internal fun MathLine(
    ed: Editor,
    from: Int,
    to: Int,
    version: Int,
    alignEnd: Boolean = false,
    onTap: (Seq, Int) -> Unit
) {
    Box(
        contentAlignment = if (alignEnd) Alignment.TopEnd else Alignment.TopStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .pointerInput(version, from, to) { detectTapGestures { onTap(ed.root, to) } }
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            val mid = Modifier.align(Alignment.CenterVertically)
            for (i in from until to) {
                if (ed.seq === ed.root && ed.index == i) Box(mid) { Caret(32, version) }
                Box(mid.padding(vertical = 4.dp)) { NodeView(ed, ed.root, i, 32, version, onTap) }
            }
            if (ed.seq === ed.root && ed.index == to) Box(mid) { Caret(32, version) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Caret(fs: Int, version: Int) {
    var on by remember { mutableStateOf(true) }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            on = !on
        }
    }
    // 光标移出屏幕时自动滚过去
    LaunchedEffect(version) {
        withFrameNanos { }
        requester.bringIntoView()
    }
    Box(Modifier.bringIntoViewRequester(requester).size(2.dp, (fs * 0.95f).dp).background(if (on) Yellow else Color.Transparent))
}

@Composable
private fun Sym(text: String, fs: Int, italic: Boolean = false) {
    Text(
        text,
        color = TextLight,
        fontSize = fs.sp,
        fontFamily = FontFamily.Serif,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal
    )
}

/** 积分号后面的 dx */
@Composable
private fun Differential(name: String, fs: Int) {
    Row(Modifier.padding(start = 3.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.padding(bottom = 2.dp)) { Sym("d", fs * 2 / 3, italic = true) }
        Sym(name, fs, italic = true)
    }
}

@Composable
private fun SeqView(ed: Editor, seq: Seq, fs: Int, version: Int, onTap: (Seq, Int) -> Unit) {
    val focused = ed.seq === seq
    if (seq.items.isEmpty()) {
        Box(
            Modifier
                .padding(horizontal = 1.dp)
                .size((fs * 0.6f).dp, (fs * 0.9f).dp)
                .drawBehind {
                    drawRect(Yellow.copy(alpha = if (focused) 0.5f else 0f))
                    drawRect(
                        Yellow,
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
                    )
                }
                .pointerInput(seq, version) { detectTapGestures { onTap(seq, 0) } }
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (i in seq.items.indices) {
                if (focused && ed.index == i) Caret(fs, version)
                NodeView(ed, seq, i, fs, version, onTap)
            }
            if (focused && ed.index == seq.items.size) Caret(fs, version)
        }
    }
}

@Composable
private fun NodeView(ed: Editor, seq: Seq, i: Int, fs: Int, version: Int, onTap: (Seq, Int) -> Unit) {
    val n = seq.items.getOrNull(i) ?: return
    // 点左半边光标放前面，右半边放后面
    val tap = Modifier.pointerInput(seq, i, version) {
        detectTapGestures { onTap(seq, if (it.x < size.width / 2) i else i + 1) }
    }
    when (n) {
        is Atom -> Box(tap) { Sym(n.show, fs, italic = n.show.any { it.isLetter() }) }
        is Struct -> Box(tap) { StructView(ed, n, fs, version, onTap) }
    }
}

@Composable
private fun StructView(ed: Editor, s: Struct, fs: Int, version: Int, onTap: (Seq, Int) -> Unit) {
    val small = maxOf(14, fs * 2 / 3)
    val mid = Alignment.CenterVertically
    val center = Alignment.CenterHorizontally

    @Composable
    fun slot(k: Int, size: Int) = SeqView(ed, s.slots[k], size, version, onTap)

    @Composable
    fun parens(k: Int) {
        Sym("(", fs)
        slot(k, fs)
        Sym(")", fs)
    }

    when (s.kind) {
        Kind.PARAM -> {
            val inner = s.slots[0]
            val focused = ed.seq === inner
            val first = (inner.items.firstOrNull() as? Atom)?.show
            val before = s.parent.items.getOrNull(s.parent.items.indexOf(s) - 1) as? Atom
            Row(verticalAlignment = mid) {
                // 数字系数紧跟数字时补乘号点，免得 2 和 8 连成 28
                if (s.hint.length == 1 && first?.all { it.isDigit() } == true && before?.show?.all { it.isDigit() } == true) Sym("·", fs)
                // 带符号的项：没打正负号时补上
                if (s.hint.length > 1 && first != null && first !in listOf("+", "-", "−")) Sym(s.hint.take(1), fs)
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .drawBehind {
                            if (focused) drawRect(Yellow.copy(alpha = 0.5f))
                            drawRect(
                                Yellow,
                                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
                            )
                        }
                        .pointerInput(inner, version) { detectTapGestures { onTap(inner, inner.items.size) } }
                        .padding(horizontal = 3.dp)
                ) {
                    if (inner.items.isEmpty()) Sym(s.hint, fs, italic = true) else slot(0, fs)
                }
            }
        }
        Kind.SIN, Kind.COS, Kind.TAN, Kind.ASIN, Kind.ACOS, Kind.ATAN,
        Kind.LCM, Kind.GCD, Kind.MOD -> Row(verticalAlignment = mid) {
            Sym(shownName(s.kind), fs, italic = true)
            Sym("(", fs)
            for (i in s.slots.indices) {
                if (i > 0) Sym(",", fs)
                slot(i, fs)
            }
            Sym(")", fs)
        }
        Kind.LOG -> Row(verticalAlignment = mid) {
            Sym("log", fs, italic = true)
            Box(Modifier.padding(top = (fs * 0.8f).dp)) { slot(0, small) }
            parens(1)
        }
        Kind.POW -> Row(verticalAlignment = Alignment.Bottom) {
            slot(0, fs)
            Box(Modifier.padding(bottom = (fs * 0.65f).dp)) { slot(1, small) }
        }
        Kind.ROOT -> Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(end = 1.dp)) { slot(0, maxOf(12, fs / 2)) }
            Box(
                Modifier
                    .drawBehind {
                        val w = 1.6.dp.toPx()
                        val h = size.height
                        val x = 12.dp.toPx()
                        val pts = listOf(
                            Offset(0f, h * 0.6f), Offset(x * 0.35f, h * 0.55f), Offset(x * 0.65f, h),
                            Offset(x, w), Offset(size.width, w)
                        )
                        pts.zipWithNext().forEach { (a, b) -> drawLine(TextLight, a, b, w, StrokeCap.Round) }
                    }
                    .padding(start = 14.dp, top = 4.dp, end = 2.dp)
            ) { slot(1, fs) }
        }
        Kind.FRAC -> Column(
            Modifier.width(IntrinsicSize.Max).padding(horizontal = 3.dp),
            horizontalAlignment = center
        ) {
            slot(0, small + 4)
            Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(1.5.dp).background(TextLight))
            slot(1, small + 4)
        }
        Kind.ABS -> Row(verticalAlignment = mid) {
            Sym("|", fs); slot(0, fs); Sym("|", fs)
        }
        Kind.LN -> Row(verticalAlignment = mid) { Sym("ln", fs, italic = true); parens(0) }
        Kind.LG, Kind.LOG2 -> Row(verticalAlignment = mid) {
            Sym("log", fs, italic = true)
            Box(Modifier.padding(top = (fs * 0.8f).dp)) { Sym(if (s.kind == Kind.LG) "10" else "2", small) }
            parens(0)
        }
        Kind.FACT, Kind.FACT2 -> Row(verticalAlignment = mid) {
            slot(0, fs); Sym(if (s.kind == Kind.FACT) "!" else "!!", fs)
        }
        Kind.DERIV -> Row(verticalAlignment = Alignment.Top) { parens(0); Sym("′", fs) }
        Kind.INT -> Row(verticalAlignment = mid) {
            Sym("∫", fs + 20); slot(0, fs); Differential(integralVar(s.slots[0]), fs)
        }
        Kind.DEFINT -> Row(verticalAlignment = mid) {
            Sym("∫", fs + 24)
            // 上下限居中对齐
            Column(horizontalAlignment = center) {
                Box(Modifier.padding(bottom = 3.dp)) { slot(1, small - 2) }
                slot(0, small - 2)
            }
            slot(2, fs)
            Differential(integralVar(s.slots[2]), fs)
        }
        Kind.SUM, Kind.PROD -> Row(verticalAlignment = mid) {
            Column(horizontalAlignment = center) {
                slot(1, small - 4)
                Sym(if (s.kind == Kind.SUM) "Σ" else "Π", fs)
                slot(0, small - 4)
            }
            slot(2, fs)
        }
        Kind.LIM -> Row(verticalAlignment = mid) {
            Column(horizontalAlignment = center) {
                Sym("lim", small + 4)
                Row(verticalAlignment = mid) {
                    slot(0, small - 4); Sym("→", small - 4); slot(1, small - 4)
                }
            }
            slot(2, fs)
        }
        Kind.MATRIX -> Row(
            Modifier
                .padding(horizontal = 2.dp)
                .drawBehind {
                    val w = 1.6.dp.toPx()
                    val e = 5.dp.toPx()
                    listOf(0f to e, size.width to size.width - e).forEach { (x, inner) ->
                        drawLine(TextLight, Offset(x, 0f), Offset(x, size.height), w, StrokeCap.Round)
                        drawLine(TextLight, Offset(x, 0f), Offset(inner, 0f), w, StrokeCap.Round)
                        drawLine(TextLight, Offset(x, size.height), Offset(inner, size.height), w, StrokeCap.Round)
                    }
                }
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (c in 0 until s.cols) {
                Column(horizontalAlignment = center, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until s.rows) slot(r * s.cols + c, small + 2)
                }
            }
        }
        Kind.PERM, Kind.COMB -> Row(verticalAlignment = mid) {
            Sym(if (s.kind == Kind.PERM) "A" else "C", fs, italic = true)
            Column {
                slot(1, small - 4); slot(0, small - 4)
            }
        }
    }
}
