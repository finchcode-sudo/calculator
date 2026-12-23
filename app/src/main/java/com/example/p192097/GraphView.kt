package com.example.p192097

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** 函数图像页：单指拖动，双指缩放 */
@Composable
internal fun GraphView(left: String, right: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val f = remember(left, right) { Evaluator.compile("($left)-($right)") }
    // y=f(x) 形式直接逐点画
    val explicit = remember(left, right) {
        if (left == "y" && !right.contains('y')) Evaluator.compile(right) else null
    }
    var scale by remember { mutableStateOf(0f) } // 每单位像素
    var origin by remember { mutableStateOf(Offset.Zero) } // 原点相对中心的偏移
    Box(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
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
        val axis = TextSoft
        val grid = Divider
        Canvas(Modifier.fillMaxSize().clipToBounds()) {
            if (scale == 0f) scale = size.width / 12f
            val s = if (scale == 0f) size.width / 12f else scale
            val o = center + origin
            drawAxes(s, o, grid, axis)
            if (explicit != null) drawExplicit(s, o, explicit) else if (f != null) drawImplicit(s, o, f)
        }
        Text(
            "关闭",
            color = Yellow,
            fontSize = 17.sp,
            modifier = Modifier.align(Alignment.TopEnd).clickable { onClose() }.padding(16.dp)
        )
    }
}

private fun DrawScope.drawAxes(s: Float, o: Offset, grid: androidx.compose.ui.graphics.Color, axis: androidx.compose.ui.graphics.Color) {
    // 刻度间隔取 1、2、5 × 10ⁿ
    val raw = 60.dp.toPx() / s
    val base = 10f.pow(floor(log10(raw)))
    val step = base * if (raw / base < 2) 2 else if (raw / base < 5) 5 else 10
    val paint = Paint().apply {
        color = axis.toArgb()
        textSize = 11.sp.toPx()
        isAntiAlias = true
    }
    fun label(v: Float) = if (abs(v - v.toLong()) < 1e-4f) v.toLong().toString() else "%.3g".format(v)
    var i = ceil(-o.x / s / step).toInt()
    while (i * step * s + o.x <= size.width) {
        val x = i * step * s + o.x
        drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        if (i != 0) drawContext.canvas.nativeCanvas.drawText(label(i * step), x + 4f, o.y.coerceIn(30f, size.height - 8f) - 6f, paint)
        i++
    }
    var j = ceil((o.y - size.height) / s / step).toInt()
    while (o.y - j * step * s >= 0f) {
        val y = o.y - j * step * s
        drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        if (j != 0) drawContext.canvas.nativeCanvas.drawText(label(j * step), o.x.coerceIn(4f, size.width - 60f) + 6f, y - 4f, paint)
        j++
    }
    drawLine(axis, Offset(0f, o.y), Offset(size.width, o.y), 1.5.dp.toPx())
    drawLine(axis, Offset(o.x, 0f), Offset(o.x, size.height), 1.5.dp.toPx())
}

private fun DrawScope.drawExplicit(s: Float, o: Offset, f: (Double, Double) -> Double) {
    var last: Offset? = null
    var px = 0f
    while (px <= size.width) {
        val y = f(((px - o.x) / s).toDouble(), 0.0)
        val p = if (y.isFinite()) Offset(px, (o.y - y * s).toFloat()) else null
        val q = last
        // 跳变超过一屏视为间断
        if (p != null && q != null && abs(p.y - q.y) < size.height) drawLine(Yellow, q, p, 2.dp.toPx())
        last = p
        px += 2f
    }
}

/** 圆锥曲线等隐式方程：在网格上找 F=0 的过零点 */
private fun DrawScope.drawImplicit(s: Float, o: Offset, f: (Double, Double) -> Double) {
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
                drawLine(Yellow, pts[k], pts[k + 1], 2.dp.toPx())
                k += 2
            }
        }
    }
}
