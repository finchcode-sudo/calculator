package com.example.p192097

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** 函数图像页：单指拖动，双指缩放 */
@Composable
internal fun GraphView(
    left: String,
    right: String,
    label: String,
    shade: Pair<Double, Double>? = null, // 定积分区间，曲线和 x 轴之间涂色
    region: List<Inequality> = emptyList(), // 不等式组：涂出同时满足的区域
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val f = remember(left, right) { Evaluator.compile("($left)-($right)") }
    // y=f(x) 形式直接逐点画
    val explicit = remember(left, right) {
        if (left == "y" && !right.contains('y')) Evaluator.compile(right) else null
    }
    val bands = remember(region) {
        region.mapNotNull { q -> Evaluator.compile(q.difference)?.let { q to it } }
    }
    var scale by remember { mutableStateOf(0f) } // 每单位像素
    var origin by remember { mutableStateOf(Offset.Zero) } // 原点相对中心的偏移
    var visible by remember { mutableStateOf(true) }
    val title = remember(label) {
        val (text, sups) = GraphMath.legend(label)
        buildAnnotatedString {
            append(if (region.isEmpty()) "1.  $text   (−∞ ≤ x ≤ ∞)" else "1.  $text")
            sups.forEach {
                addStyle(SpanStyle(fontSize = 13.sp, baselineShift = BaselineShift.Superscript), it.first + 4, it.last + 5)
            }
        }
    }
    // 圆、椭圆打开时自动缩放到合适大小
    val bounds = remember(left, right) { if (explicit == null && f != null) GraphMath.closedBounds(f) else null }
    Column(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp)) {
            val ink = TextLight
            Box(
                Modifier.align(Alignment.CenterStart).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Canvas(Modifier.size(24.dp)) {
                    val w = 2.5.dp.toPx()
                    val mid = Offset(2.dp.toPx(), size.height / 2)
                    drawLine(ink, mid, Offset(size.width, size.height / 2), w, StrokeCap.Round)
                    drawLine(ink, mid, Offset(size.width * 0.45f, size.height * 0.1f), w, StrokeCap.Round)
                    drawLine(ink, mid, Offset(size.width * 0.45f, size.height * 0.9f), w, StrokeCap.Round)
                }
            }
            Text("函数图像", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
        }
        val axis = TextLight
        val grid = TextSoft.copy(alpha = 0.18f)
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        if (scale > 0f) {
                            val s = (scale * zoom).coerceIn(2f, 5000f)
                            val z = s / scale
                            val c = centroid - Offset(size.width / 2f, size.height / 2f)
                            origin = c - (c - origin) * z + pan
                            scale = s
                        }
                    }
                }
        ) {
            if (scale == 0f) {
                if (bounds != null) {
                    val w = ((bounds.right - bounds.left) * 1.25).toFloat()
                    val h = ((bounds.top - bounds.bottom) * 1.25).toFloat()
                    val fit = minOf(size.width / w, size.height / h).coerceIn(2f, 5000f)
                    scale = fit
                    origin = Offset(
                        (-(bounds.left + bounds.right) / 2 * fit).toFloat(),
                        ((bounds.bottom + bounds.top) / 2 * fit).toFloat()
                    )
                } else {
                    scale = size.width / 24f
                }
            }
            val s = if (scale == 0f) size.width / 24f else scale
            val o = center + origin
            drawAxes(s, o, grid, axis)
            if (visible && bands.isNotEmpty()) {
                drawRegion(s, o, bands)
                // 严格不等号的边界画虚线
                bands.forEach { (q, g) -> drawImplicit(s, o, g, q.strict) }
            }
            if (visible && region.isEmpty()) {
                if (explicit != null && shade != null) drawArea(s, o, explicit, shade)
                if (explicit != null) drawExplicit(s, o, explicit) else if (f != null) drawImplicit(s, o, f)
                if (f != null) drawMarks(s, o, f)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(BgKey).padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(34.dp, 22.dp).clickable { visible = !visible }) {
                val c = if (visible) Yellow else Yellow.copy(alpha = 0.35f)
                val eye = Path().apply {
                    moveTo(0f, size.height / 2)
                    quadraticBezierTo(size.width / 2, -size.height / 2, size.width, size.height / 2)
                    quadraticBezierTo(size.width / 2, size.height * 1.5f, 0f, size.height / 2)
                    close()
                }
                drawPath(eye, c)
                drawCircle(Color(0xFF222732), size.height * 0.28f)
                drawCircle(c, size.height * 0.12f)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                color = CurveRed,
                fontSize = 20.sp,
                fontFamily = FontFamily.Serif
            )
        }
    }
}

private val CurveRed = Color(0xFFFF2D55)

private fun DrawScope.drawAxes(s: Float, o: Offset, grid: androidx.compose.ui.graphics.Color, axis: androidx.compose.ui.graphics.Color) {
    // 刻度间隔取 1、2、5 × 10ⁿ
    val raw = 25.dp.toPx() / s
    val base = 10f.pow(floor(log10(raw)))
    val step = base * if (raw / base < 2) 2 else if (raw / base < 5) 5 else 10
    val paint = Paint().apply {
        color = axis.toArgb()
        textSize = 11.sp.toPx()
        isAntiAlias = true
    }
    // 0.2 不写成 0.200
    fun label(v: Float) = java.math.BigDecimal(v.toDouble()).round(java.math.MathContext(4)).stripTrailingZeros().toPlainString()
    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
    var i = ceil(-o.x / s / step).toInt()
    while (i * step * s + o.x <= size.width) {
        val x = i * step * s + o.x
        drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx(), pathEffect = dash)
        if (i != 0) drawContext.canvas.nativeCanvas.drawText(label(i * step), x + 4f, o.y.coerceIn(30f, size.height - 8f) - 6f, paint)
        i++
    }
    var j = ceil((o.y - size.height) / s / step).toInt()
    while (o.y - j * step * s >= 0f) {
        val y = o.y - j * step * s
        drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
        if (j != 0) drawContext.canvas.nativeCanvas.drawText(label(j * step), o.x.coerceIn(4f, size.width - 60f) + 6f, y - 4f, paint)
        j++
    }
    drawLine(axis, Offset(0f, o.y), Offset(size.width, o.y), 1.5.dp.toPx())
    drawLine(axis, Offset(o.x, 0f), Offset(o.x, size.height), 1.5.dp.toPx())
    // 箭头、轴名和原点
    val a = 7.dp.toPx()
    val w = 1.5.dp.toPx()
    drawLine(axis, Offset(size.width, o.y), Offset(size.width - a, o.y - a * 0.7f), w)
    drawLine(axis, Offset(size.width, o.y), Offset(size.width - a, o.y + a * 0.7f), w)
    drawLine(axis, Offset(o.x, 0f), Offset(o.x - a * 0.7f, a), w)
    drawLine(axis, Offset(o.x, 0f), Offset(o.x + a * 0.7f, a), w)
    val canvas = drawContext.canvas.nativeCanvas
    canvas.drawText("0", o.x + 4f, o.y + paint.textSize + 4f, paint)
    paint.textSize = 18.sp.toPx()
    canvas.drawText("x", size.width - 16.dp.toPx(), o.y + 24.dp.toPx(), paint)
    canvas.drawText("y", o.x - 18.dp.toPx(), 18.dp.toPx(), paint)
}

/** 曲线和坐标轴的交点、原点标成橙色圆点 */
private fun DrawScope.drawMarks(s: Float, o: Offset, f: (Double, Double) -> Double) {
    val r = 4.dp.toPx()
    drawCircle(MarkOrange, r, o)
    GraphMath.roots((-o.x / s).toDouble(), ((size.width - o.x) / s).toDouble()) { f(it, 0.0) }.forEach {
        drawCircle(MarkOrange, r, Offset((o.x + it * s).toFloat(), o.y))
    }
    GraphMath.roots(((o.y - size.height) / s).toDouble(), (o.y / s).toDouble()) { f(0.0, it) }.forEach {
        drawCircle(MarkOrange, r, Offset(o.x, (o.y - it * s).toFloat()))
    }
}

private val MarkOrange = Color(0xFFFF9F1C)

private fun DrawScope.drawExplicit(s: Float, o: Offset, f: (Double, Double) -> Double) {
    var last: Offset? = null
    var px = 0f
    while (px <= size.width) {
        val y = f(((px - o.x) / s).toDouble(), 0.0)
        val p = if (y.isFinite()) Offset(px, (o.y - y * s).toFloat()) else null
        val q = last
        // 跳变超过一屏视为间断
        if (p != null && q != null && abs(p.y - q.y) < size.height) drawLine(CurveRed, q, p, 3.dp.toPx(), StrokeCap.Round)
        last = p
        px += 2f
    }
}

private fun DrawScope.drawArea(s: Float, o: Offset, f: (Double, Double) -> Double, range: Pair<Double, Double>) {
    val from = minOf(range.first, range.second)
    val to = maxOf(range.first, range.second)
    var px = 0f
    while (px <= size.width) {
        val x = ((px - o.x) / s).toDouble()
        if (x in from..to) {
            val y = f(x, 0.0)
            if (y.isFinite()) {
                val top = (o.y - y * s).toFloat().coerceIn(0f, size.height)
                drawLine(CurveRed.copy(alpha = 0.3f), Offset(px, o.y.coerceIn(0f, size.height)), Offset(px, top), 2f)
            }
        }
        px += 2f
    }
}

private fun DrawScope.drawRegion(s: Float, o: Offset, bands: List<Pair<Inequality, (Double, Double) -> Double>>) {
    val cell = 8f
    var top = 0f
    while (top < size.height) {
        val y = ((o.y - top - cell / 2) / s).toDouble()
        var from = -1f
        var left = 0f
        while (left <= size.width + cell) {
            val x = ((left + cell / 2 - o.x) / s).toDouble()
            val inside = left <= size.width && bands.all { (q, f) -> f(x, y).let { if (q.greater) it > 0 else it < 0 } }
            // 同一行连续的格子合成一条，避免拼缝
            if (inside && from < 0) from = left
            if (!inside && from >= 0) {
                drawRect(CurveRed.copy(alpha = 0.3f), Offset(from, top), Size(left - from, cell))
                from = -1f
            }
            left += cell
        }
        top += cell
    }
}

/** 圆锥曲线等隐式方程：在网格上找 F=0 的过零点 */
private fun DrawScope.drawImplicit(s: Float, o: Offset, f: (Double, Double) -> Double, dashed: Boolean = false) {
    var n = 0
    val cell = 8f
    val nx = (size.width / cell).toInt() + 1
    val ny = (size.height / cell).toInt() + 1
    val v = Array(nx + 1) { i ->
        DoubleArray(ny + 1) { j -> f(((i * cell - o.x) / s).toDouble(), ((o.y - j * cell) / s).toDouble()) }
    }
    val pts = ArrayList<Offset>(4)
    fun cross(a: Double, b: Double, p: Offset, q: Offset) {
        if (a.isFinite() && b.isFinite() && (a < 0) != (b < 0)) {
            pts.add(p + (q - p) * (a / (a - b)).toFloat())
        }
    }
    for (i in 0 until nx) {
        for (j in 0 until ny) {
            val a = Offset(i * cell, j * cell)
            val b = Offset(a.x + cell, a.y)
            val c = Offset(a.x + cell, a.y + cell)
            val d = Offset(a.x, a.y + cell)
            pts.clear()
            cross(v[i][j], v[i + 1][j], a, b)
            cross(v[i + 1][j], v[i + 1][j + 1], b, c)
            cross(v[i + 1][j + 1], v[i][j + 1], c, d)
            cross(v[i][j + 1], v[i][j], d, a)
            var k = 0
            while (k + 1 < pts.size) {
                if (!dashed || n++ / 2 % 2 == 0) drawLine(CurveRed, pts[k], pts[k + 1], 3.dp.toPx(), StrokeCap.Round)
                k += 2
            }
        }
    }
}
