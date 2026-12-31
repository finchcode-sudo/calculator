package com.example.p192097

import kotlin.math.abs
import kotlin.math.max

/** 图像页用到的数值计算 */
internal object GraphMath {
    class Bounds(val left: Double, val right: Double, val bottom: Double, val top: Double)

    /** f 在 [lo, hi] 上的零点（含切点），跳过间断处 */
    fun roots(lo: Double, hi: Double, f: (Double) -> Double): List<Double> {
        val n = 1200
        val step = (hi - lo) / n
        val xs = DoubleArray(n + 1) { lo + it * step }
        val v = DoubleArray(n + 1) { f(xs[it]) }
        val out = ArrayList<Double>()
        fun add(x: Double) {
            val r = if (abs(x) < 1e-7) 0.0 else x
            if (out.none { abs(it - r) < step * 1.5 }) out.add(r)
        }
        for (i in 0..n) {
            if (v[i] == 0.0) {
                // 整段都是零（曲线和坐标轴重合）时不标点
                if ((i == 0 || v[i - 1] != 0.0) && (i == n || v[i + 1] != 0.0)) add(xs[i])
            } else if (i < n && v[i].isFinite() && v[i + 1].isFinite() && v[i] * v[i + 1] < 0) {
                var a = xs[i]
                var b = xs[i + 1]
                repeat(40) {
                    val m = (a + b) / 2
                    if (f(m) * v[i] > 0) a = m else b = m
                }
                if (abs(f(a)) < 1e-4 * max(1.0, abs(v[i]) + abs(v[i + 1]))) add(a)
            } else if (i in 1 until n && v[i - 1] * v[i] > 0 && v[i + 1] * v[i] > 0 &&
                abs(v[i]) <= abs(v[i - 1]) && abs(v[i]) <= abs(v[i + 1])
            ) {
                // 不变号的极值：看是否贴着零
                var a = xs[i - 1]
                var b = xs[i + 1]
                repeat(60) {
                    val p = a + (b - a) / 3
                    val q = b - (b - a) / 3
                    if (abs(f(p)) < abs(f(q))) b = q else a = p
                }
                if (abs(f(a)) < 1e-9) add(a)
            }
        }
        return out
    }

    /** 封闭曲线（圆、椭圆）的外框；直线、抛物线这类无限延伸的返回 null */
    fun closedBounds(f: (Double, Double) -> Double): Bounds? {
        for (range in doubleArrayOf(60.0, 3.0)) {
            val box = scan(f, Bounds(-range, range, -range, range)) ?: continue
            val edge = range * 0.98
            if (box.left < -edge || box.right > edge || box.bottom < -edge || box.top > edge) return null
            // 在外框附近再扫一遍求精
            val pad = range / 100
            return scan(f, Bounds(box.left - pad, box.right + pad, box.bottom - pad, box.top + pad)) ?: box
        }
        return null
    }

    private fun scan(f: (Double, Double) -> Double, area: Bounds): Bounds? {
        val n = 240
        val dx = (area.right - area.left) / n
        val dy = (area.top - area.bottom) / n
        val v = Array(n + 1) { i -> DoubleArray(n + 1) { j -> f(area.left + i * dx, area.bottom + j * dy) } }
        var l = Double.MAX_VALUE
        var r = -Double.MAX_VALUE
        var b = Double.MAX_VALUE
        var t = -Double.MAX_VALUE
        fun mark(i: Int, j: Int) {
            val x = area.left + i * dx
            val y = area.bottom + j * dy
            l = minOf(l, x); r = maxOf(r, x); b = minOf(b, y); t = maxOf(t, y)
        }
        for (i in 0..n) for (j in 0..n) {
            if (i < n && v[i][j] * v[i + 1][j] <= 0) { mark(i, j); mark(i + 1, j) }
            if (j < n && v[i][j] * v[i][j + 1] <= 0) { mark(i, j); mark(i, j + 1) }
        }
        return if (l < r && b < t) Bounds(l, r, b, t) else null
    }

    /** 图例用：去掉多余括号，返回文字和上标区间 */
    fun legend(label: String) = superscripts(label.replace(Regex("(?<!\\^)\\((\\w+)\\)"), "$1"))

    /** 把 ^2、^(n+1) 换成上标：返回去掉 ^ 的文字和上标区间 */
    fun superscripts(s: String): Pair<String, List<IntRange>> {
        val out = StringBuilder()
        val sups = ArrayList<IntRange>()
        var i = 0
        while (i < s.length) {
            if (s[i] != '^' || i + 1 >= s.length) {
                out.append(s[i++])
                continue
            }
            var j = i + 1
            if (s[j] == '-' || s[j] == '−') j++
            val from: Int
            val to: Int
            if (j < s.length && s[j] == '(') {
                var depth = 0
                while (j < s.length) {
                    if (s[j] == '(') depth++
                    if (s[j] == ')' && --depth == 0) break
                    j++
                }
                from = i + 2
                to = minOf(j, s.length)
                j++
            } else {
                // 没括号的指数只能是一串数字或一个字母：x^4y 是 x⁴·y
                if (j < s.length && s[j].isDigit()) while (j < s.length && s[j].isDigit()) j++
                else if (j < s.length && s[j].isLetter()) j++
                from = i + 1
                to = j
            }
            if (to > from) {
                sups.add(out.length until out.length + (to - from))
                out.append(s, from, to)
            }
            i = maxOf(j, i + 1)
        }
        return out.toString() to sups
    }
}
