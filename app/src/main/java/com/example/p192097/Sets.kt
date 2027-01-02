package com.example.p192097

/** 集合运算 ∩ ∪：列举集合 {1,2} 和区间 [1,5)、(3,+∞)，单个元素当作两端相同的闭区间 */
internal object Sets {
    private class End(val v: Double, val text: String)
    private class Iv(val lo: End, val hi: End, val loIn: Boolean, val hiIn: Boolean) {
        val point get() = lo.v == hi.v
        val empty get() = lo.v > hi.v || (point && !(loIn && hiIn))
    }

    fun handles(text: String) = '∩' in text || '∪' in text

    /** 写法不完整或不认识时返回 null */
    fun evaluate(text: String): String? = try {
        val p = Parser(text.replace(" ", "").replace('，', ','))
        val set = p.union()
        if (p.i == p.s.length) format(set) else null
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: Evaluator.TooBig) {
        null
    } catch (e: Evaluator.Undefined) {
        null
    }

    private class Parser(val s: String) {
        var i = 0

        fun union(): List<Iv> {
            var a = inter()
            while (s.getOrNull(i) == '∪') {
                i++
                a = merge(a + inter())
            }
            return a
        }

        private fun inter(): List<Iv> {
            var a = primary()
            while (s.getOrNull(i) == '∩') {
                i++
                val b = primary()
                a = merge(a.flatMap { x -> b.map { y -> cross(x, y) } })
            }
            return a
        }

        private fun primary(): List<Iv> {
            if (s.getOrNull(i) == '∅') {
                i++
                return emptyList()
            }
            val open = s.getOrNull(i)
            require(open != null && open in "{[(")
            // 找配对的右括号（区间两头可以不一样），顺便按最外层逗号切开
            var depth = 0
            var start = i + 1
            var j = i
            val parts = ArrayList<String>()
            while (true) {
                require(j < s.length)
                val c = s[j]
                if (c in "{[(") depth++
                if (c in "}])") depth--
                if (depth == 0) break
                if (depth == 1 && c == ',') {
                    parts.add(s.substring(start, j))
                    start = j + 1
                }
                j++
            }
            parts.add(s.substring(start, j))
            val close = s[j]
            // 圆括号里没有逗号是分组
            if (open == '(' && parts.size == 1) {
                i++
                val inner = union()
                require(s.getOrNull(i) == ')')
                i++
                return inner
            }
            i = j + 1
            if (open == '{') {
                require(close == '}')
                return merge(parts.filter { it.isNotEmpty() }.map { end(it).let { e -> Iv(e, e, true, true) } })
            }
            require(close in "])" && parts.size == 2)
            val lo = end(parts[0])
            val hi = end(parts[1])
            return merge(listOf(Iv(lo, hi, open == '[' && !lo.v.isInfinite(), close == ']' && !hi.v.isInfinite())))
        }

        private fun end(t: String): End {
            if (t == "∞" || t == "+∞") return End(Double.POSITIVE_INFINITY, "+∞")
            if (t == "−∞" || t == "-∞") return End(Double.NEGATIVE_INFINITY, "−∞")
            val value = Evaluator.evaluate(t)?.let { Evaluator.toDouble(it) }
            require(value != null && !value.isNaN())
            return End(value, t)
        }
    }

    private fun cross(a: Iv, b: Iv): Iv {
        val lo = if (a.lo.v >= b.lo.v) a else b
        val hi = if (a.hi.v <= b.hi.v) a else b
        val loIn = if (a.lo.v == b.lo.v) a.loIn && b.loIn else lo.loIn
        val hiIn = if (a.hi.v == b.hi.v) a.hiIn && b.hiIn else hi.hiIn
        return Iv(lo.lo, hi.hi, loIn, hiIn)
    }

    private fun merge(list: List<Iv>): List<Iv> {
        val out = ArrayList<Iv>()
        list.filter { !it.empty }.sortedWith(compareBy<Iv> { it.lo.v }.thenBy { !it.loIn }).forEach { b ->
            val a = out.lastOrNull()
            if (a == null || b.lo.v > a.hi.v || (b.lo.v == a.hi.v && !a.hiIn && !b.loIn)) {
                out.add(b)
            } else {
                val hi = if (b.hi.v > a.hi.v) b else a
                val hiIn = if (b.hi.v == a.hi.v) a.hiIn || b.hiIn else hi.hiIn
                out[out.size - 1] = Iv(a.lo, hi.hi, a.loIn, hiIn)
            }
        }
        return out
    }

    private fun format(set: List<Iv>): String {
        if (set.isEmpty()) return "∅"
        val parts = ArrayList<String>()
        val points = ArrayList<String>()
        fun flush() {
            if (points.isNotEmpty()) parts.add(points.joinToString(", ", "{", "}"))
            points.clear()
        }
        set.forEach {
            if (it.point) {
                points.add(it.lo.text)
            } else {
                flush()
                parts.add((if (it.loIn) "[" else "(") + it.lo.text + ", " + it.hi.text + (if (it.hiIn) "]" else ")"))
            }
        }
        flush()
        return parts.joinToString(" ∪ ")
    }
}
