package com.example.p192097

import kotlin.math.abs
import kotlin.math.round
import kotlin.math.sqrt

/** 令 y=0，解关于 x 的方程 */
internal object Solver {

    fun solve(left: String, right: String): List<String> {
        val f = Evaluator.compile("($left)-($right)") ?: return listOf("暂不支持求解")
        val g = { x: Double -> f(x, 0.0) }
        return polynomial(g) ?: numeric(g)
    }

    private fun num(v: Double): String {
        val r = round(v)
        return Evaluator.format(Evaluator.Value.Approx(if (abs(v - r) < 1e-9) r + 0.0 else v))
    }

    private fun term(v: Double, unit: String, first: Boolean): String {
        if (abs(v) < 1e-12) return ""
        val sign = if (v < 0) "−" else if (first) "" else "+"
        val a = num(abs(v))
        return sign + (if (a == "1" && unit.isNotEmpty()) "" else a) + unit
    }

    /** 一次、二次方程给出步骤；不是则返回 null */
    private fun polynomial(g: (Double) -> Double): List<String>? {
        var c = g(0.0)
        val p = g(1.0)
        val m = g(-1.0)
        var a = ((p + m) / 2 - c).let { if (abs(it) < 1e-10) 0.0 else it }
        var b = (p - m) / 2
        if (!(a.isFinite() && b.isFinite() && c.isFinite())) return null
        for (x in doubleArrayOf(3.0, -2.5, 7.0, 0.3)) {
            val want = a * x * x + b * x + c
            if (!(abs(g(x) - want) <= 1e-7 * (1 + abs(want)))) return null
        }
        // 首项取正
        if (a < 0 || (a == 0.0 && b < 0)) {
            a = if (a == 0.0) 0.0 else -a
            b = -b
            c = -c
        }
        var eq = term(a, "x²", true)
        eq += term(b, "x", eq.isEmpty())
        eq += term(c, "", eq.isEmpty())
        val head = "令 y=0：" + eq.ifEmpty { "0" } + "=0"
        if (a == 0.0) {
            return if (abs(b) < 1e-12) listOf(head, if (abs(c) < 1e-12) "任意实数都是解" else "无解")
            else listOf(head, "x = ${num(-c / b)}")
        }
        val d = b * b - 4 * a * c
        val delta = "Δ = b²−4ac = ${num(d)}"
        return when {
            abs(d) < 1e-10 -> listOf(head, delta, "x₁ = x₂ = ${num(-b / (2 * a))}")
            d < 0 -> listOf(head, delta, "无实数解")
            else -> listOf(
                head, delta,
                "x₁ = ${num((-b - sqrt(d)) / (2 * a))}",
                "x₂ = ${num((-b + sqrt(d)) / (2 * a))}"
            )
        }
    }

    /** 其他方程：在 [-1000, 1000] 内找变号点再二分 */
    private fun numeric(g: (Double) -> Double): List<String> {
        val roots = ArrayList<Double>()
        val step = 0.01
        var x0 = -1000.0
        var y0 = g(x0)
        for (i in 1..200_000) {
            val x1 = -1000.0 + i * step
            val y1 = g(x1)
            var root: Double? = null
            if (y1 == 0.0) {
                root = x1
            } else if (y0.isFinite() && y1.isFinite() && y0 * y1 < 0) {
                var lo = x0
                var hi = x1
                repeat(60) {
                    val mid = (lo + hi) / 2
                    if (g(lo) * g(mid) <= 0) hi = mid else lo = mid
                }
                // 排除间断点
                if (abs(g(lo)) < 1e-6) root = lo
            }
            if (root != null && (roots.isEmpty() || abs(root - roots.last()) > 1e-6)) roots.add(root)
            if (roots.size > 10) break
            x0 = x1
            y0 = y1
        }
        if (roots.isEmpty()) return listOf("令 y=0：无实数解（范围 ±1000）")
        return listOf("令 y=0：") + roots.take(10).map { "x ≈ ${num(it)}" }
    }
}
