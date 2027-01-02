package com.example.p192097

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log
import kotlin.math.log2
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 表达式求值引擎（自研，无第三方依赖）。
 *
 * 支持：四则 + - * /、乘方 ^、开方 √、阶乘 !、双阶乘 !!、百分号 %、
 *      角度分秒 ° ′ ″、常量 π e ∞、log/ln/lg/log2/mod/gcd/lcm、
 *      sin/cos/tan/arcsin/arccos/arctan、比较 > < >= <=、比号 :、隐式乘法。
 *
 * 不支持的记号（字母变量、矩阵、积分、求和、虚数单位等）时整体返回 null，由 UI 显示为空。
 */
object Evaluator {

    /** 能精确表示的用分数（大整数），否则退回 Double */
    sealed class Value {
        class Exact(val n: BigInteger, val d: BigInteger) : Value()
        class Approx(val x: Double) : Value()
    }

    class TooBig : RuntimeException()

    /** 数学上没有定义，message 是原因 */
    class Undefined(reason: String) : RuntimeException(reason)

    /** 精确结果的上限，约 1.2 万位十进制 */
    private const val MAX_BITS = 40_000

    /** 结果过大时抛 TooBig */
    fun evaluate(expr: String): Value? {
        val text = prepare(expr)
        if (text.isEmpty()) return null
        val tokens = tokenize(text) ?: return null
        if (tokens.any { it.type == T.UNSUP }) return null
        val rpn = toRpn(tokens) ?: return null
        return try {
            evalRpn(rpn)
        } catch (e: TooBig) {
            throw e
        } catch (e: Undefined) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** 含变量 x、y 的式子编译成函数，算不出的点返回 NaN */
    fun compile(expr: String): ((Double, Double) -> Double)? {
        val tokens = tokenize(prepare(expr), "xy") ?: return null
        if (tokens.any { it.type == T.UNSUP }) return null
        val rpn = toRpn(tokens) ?: return null
        return { x, y ->
            try {
                evalRpn(rpn, x, y)?.let { toDouble(it) } ?: Double.NaN
            } catch (e: Exception) {
                Double.NaN
            }
        }
    }

    // ---------- 内部结构 ----------

    private enum class T { VAR, NUM, ANGLE, OP, LP, RP, COMMA, FUNC, POST, UNSUP }

    private class Token(val type: T, val s: String, val num: Double = 0.0, val exact: Value? = null, var unary: Boolean = false)

    private val CONSTS = mapOf('π' to PI, 'e' to E, '∞' to Double.POSITIVE_INFINITY)
    private val FUNC1 = setOf("sin", "cos", "tan", "asin", "acos", "atan", "ln", "lg", "log2", "sqrt", "abs", "floor", "ceil", "exp")
    private val FUNC2 = setOf("log", "mod", "gcd", "lcm", "min", "max", "perm", "comb")

    private const val E = 2.718281828459045
    private const val LOG_ARG = "对数的真数要大于 0"

    // ---------- 预处理 ----------

    private fun prepare(s: String): String = s
        .replace(" ", "")
        .replace("…", "")
        .replace("²", "^2")
        .replace("³", "^3")
        .replace("⁴", "^4")

    // ---------- 分词 ----------

    private fun tokenize(s: String, vars: String = ""): List<Token>? {
        val out = ArrayList<Token>()
        var i = 0
        val n = s.length
        while (i < n) {
            val c = s[i]
            when {
                c.isDigit() || (c == '.' && i + 1 < n && s[i + 1].isDigit()) -> {
                    var j = i
                    while (j < n && (s[j].isDigit() || s[j] == '.')) j++
                    if (j < n && (s[j] == 'e' || s[j] == 'E')) {
                        var k = j + 1
                        if (k < n && (s[k] == '+' || s[k] == '-')) k++
                        if (k < n && s[k].isDigit()) {
                            while (k < n && (s[k].isDigit() || s[k] == '.')) k++
                            j = k
                        }
                    }
                    val v = s.substring(i, j).toDoubleOrNull() ?: return null
                    // 度分秒：每个数按自己后面的单位换成度，连写的相加（1°30′ = 1.5°）
                    var k = j
                    var angle = 0.0
                    var has = false
                    var num = v
                    while (k < n && s[k] in "°′″") {
                        angle += num / when (s[k]) { '°' -> 1.0; '′' -> 60.0; else -> 3600.0 }
                        has = true
                        k++
                        var m = k
                        while (m < n && (s[m].isDigit() || s[m] == '.')) m++
                        if (m == k || m >= n || s[m] !in "°′″") continue
                        num = s.substring(k, m).toDoubleOrNull() ?: return null
                        k = m
                    }
                    if (has) out.add(Token(T.ANGLE, "angle", angle))
                    else out.add(Token(T.NUM, "num", v, parseExact(s.substring(i, j))))
                    i = k
                }
                c == '×' || c == '·' -> { out.add(Token(T.OP, "*")); i++ }
                c == '÷' -> { out.add(Token(T.OP, "/")); i++ }
                c == '−' -> { out.add(Token(T.OP, "-")); i++ }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' -> { out.add(Token(T.OP, c.toString())); i++ }
                c == '(' || c == '[' || c == '{' -> { out.add(Token(T.LP, c.toString())); i++ }
                c == ')' || c == ']' || c == '}' -> { out.add(Token(T.RP, c.toString())); i++ }
                c == ',' -> { out.add(Token(T.COMMA, ",")); i++ }
                c == '√' -> { out.add(Token(T.FUNC, "sqrt")); i++ }
                c == '∞' -> { out.add(Token(T.NUM, "c", Double.POSITIVE_INFINITY)); i++ }
                c == '%' -> { out.add(Token(T.POST, "%")); i++ }
                c == '!' -> {
                    if (i + 1 < n && s[i + 1] == '!') { out.add(Token(T.POST, "!!")); i += 2 }
                    else { out.add(Token(T.POST, "!")); i++ }
                }
                c == '>' -> {
                    if (i + 1 < n && s[i + 1] == '=') { out.add(Token(T.OP, ">=")); i += 2 }
                    else { out.add(Token(T.OP, ">")); i++ }
                }
                c == '<' -> {
                    if (i + 1 < n && s[i + 1] == '=') { out.add(Token(T.OP, "<=")); i += 2 }
                    else { out.add(Token(T.OP, "<")); i++ }
                }
                c == ':' -> { out.add(Token(T.OP, ":")); i++ }
                c == '=' -> { out.add(Token(T.UNSUP, "=")); i++ }
                c == '|' -> { out.add(Token(T.UNSUP, "|")); i++ }
                c == '°' || c == '′' || c == '″' -> { out.add(Token(T.UNSUP, c.toString())); i++ }
                c.isLetter() || c == 'ρ' || c == 'θ' -> {
                    var j = i
                    while (j < n && (s[j].isLetter() || s[j] == 'ρ' || s[j] == 'θ')) j++
                    val w = s.substring(i, j)
                    when {
                        w.all { it in vars } -> w.forEach { out.add(Token(T.VAR, it.toString())) }
                        w in FUNC1 -> out.add(Token(T.FUNC, w))
                        w in FUNC2 -> out.add(Token(T.FUNC, w))
                        w.length == 1 && CONSTS.containsKey(w[0]) -> out.add(Token(T.NUM, "c", CONSTS[w[0]]!!))
                        w == "pi" || w == "PI" -> out.add(Token(T.NUM, "c", PI))
                        else -> out.add(Token(T.UNSUP, w))
                    }
                    i = j
                }
                else -> { out.add(Token(T.UNSUP, c.toString())); i++ }
            }
        }
        return implicitMult(out)
    }

    /** 隐式乘法：2π、2(3)、(2)(3)、(2)3、2sin( 等 */
    private fun implicitMult(t: List<Token>): List<Token> {
        if (t.isEmpty()) return t
        val out = ArrayList<Token>()
        for (cur in t) {
            val prev = out.lastOrNull()
            if (prev != null) {
                val curStarts = cur.type == T.VAR || cur.type == T.NUM || cur.type == T.ANGLE || cur.type == T.LP || cur.type == T.FUNC
                val prevEnds = prev.type == T.VAR || prev.type == T.NUM || prev.type == T.ANGLE || prev.type == T.RP
                if (prevEnds && curStarts) out.add(Token(T.OP, "*"))
            }
            out.add(cur)
        }
        return out
    }

    // ---------- Shunting-yard ----------

    private fun prec(s: String): Int = when (s) {
        ">", "<", ">=", "<=" -> 1
        "+", "-" -> 2
        "*", "/", ":" -> 3
        "^" -> 4
        else -> -1
    }

    private fun isRightAssoc(s: String) = s == "^"

    private fun toRpn(t: List<Token>): List<Token>? {
        val out = ArrayList<Token>()
        val stack = ArrayList<Token>()
        for ((idx, tok) in t.withIndex()) {
            when (tok.type) {
                T.NUM, T.ANGLE, T.VAR -> out.add(tok)
                T.FUNC -> stack.add(tok)
                T.POST -> out.add(tok)
                T.COMMA -> {
                    while (stack.isNotEmpty() && stack.last().type != T.LP) out.add(stack.removeAt(stack.size - 1))
                    if (stack.isEmpty()) return null
                }
                T.OP -> {
                    val isUnary = tok.s == "-" && (idx == 0 ||
                            t[idx - 1].type == T.LP || t[idx - 1].type == T.COMMA ||
                            (t[idx - 1].type == T.OP && !t[idx - 1].unary))
                    if (isUnary) { tok.unary = true; stack.add(tok); continue }
                    val p = prec(tok.s)
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        val topPrec = when (top.type) {
                            T.OP -> prec(top.s)
                            T.FUNC -> 5
                            else -> -1
                        }
                        if (topPrec < p || (topPrec == p && isRightAssoc(tok.s))) break
                        out.add(stack.removeAt(stack.size - 1))
                    }
                    stack.add(tok)
                }
                T.LP -> stack.add(tok)
                T.RP -> {
                    while (stack.isNotEmpty() && stack.last().type != T.LP) out.add(stack.removeAt(stack.size - 1))
                    if (stack.isEmpty()) return null
                    stack.removeAt(stack.size - 1)
                    if (stack.isNotEmpty() && stack.last().type == T.FUNC) out.add(stack.removeAt(stack.size - 1))
                }
                T.UNSUP -> return null
            }
        }
        while (stack.isNotEmpty()) {
            val top = stack.removeAt(stack.size - 1)
            if (top.type == T.LP || top.type == T.COMMA) return null
            out.add(top)
        }
        return out
    }

    // ---------- 后缀求值 ----------

    private val ONE = BigInteger.ONE
    private val ZERO = BigInteger.ZERO

    private fun int(v: BigInteger) = Value.Exact(v, ONE)

    private fun rat(n: BigInteger, d: BigInteger): Value.Exact {
        val g = n.gcd(d).let { if (d.signum() < 0) it.negate() else it }
        val a = n / g
        val b = d / g
        if (a.bitLength() > MAX_BITS || b.bitLength() > MAX_BITS) throw TooBig()
        return Value.Exact(a, b)
    }

    private fun parseExact(text: String): Value? {
        val v = text.toBigDecimalOrNull() ?: return null
        if (abs(v.scale().toLong()) > 10_000) return null
        return if (v.scale() <= 0) rat(v.toBigIntegerExact(), ONE)
        else rat(v.unscaledValue(), BigInteger.TEN.pow(v.scale()))
    }

    fun toDouble(v: Value): Double = when (v) {
        is Value.Approx -> v.x
        is Value.Exact -> BigDecimal(v.n).divide(BigDecimal(v.d), MathContext.DECIMAL64).toDouble()
    }

    private fun approx(x: Double) = Value.Approx(x)

    private fun evalRpn(rpn: List<Token>, x: Double = 0.0, y: Double = 0.0): Value? {
        val stack = ArrayList<Value>()
        fun pop() = stack.removeAt(stack.size - 1)
        for (tok in rpn) {
            when (tok.type) {
                T.VAR -> stack.add(approx(if (tok.s == "x") x else y))
                T.NUM -> stack.add(tok.exact ?: approx(tok.num))
                T.ANGLE -> stack.add(approx(tok.num * PI / 180.0))
                T.POST -> {
                    val a = pop()
                    stack.add(
                        when (tok.s) {
                            "!" -> fact(a, 1)
                            "!!" -> fact(a, 2)
                            else -> applyOp("/", a, int(BigInteger.valueOf(100)))
                        } ?: return null
                    )
                }
                T.OP -> {
                    if (tok.unary) {
                        val a = pop()
                        stack.add(if (a is Value.Exact) Value.Exact(a.n.negate(), a.d) else approx(-toDouble(a)))
                    } else {
                        if (stack.size < 2) return null
                        val b = pop()
                        val a = pop()
                        stack.add(applyOp(tok.s, a, b) ?: return null)
                    }
                }
                T.FUNC -> {
                    val n = if (tok.s in FUNC2) 2 else 1
                    if (stack.size < n) return null
                    val args = ArrayList<Value>()
                    repeat(n) { args.add(0, pop()) }
                    stack.add(applyFunc(tok.s, args) ?: return null)
                }
                else -> return null
            }
        }
        return if (stack.size == 1) stack[0] else null
    }

    private fun applyOp(op: String, a: Value, b: Value): Value? {
        if (op == "^") return power(a, b)
        if (a is Value.Exact && b is Value.Exact) {
            val l = a.n * b.d
            val r = b.n * a.d
            fun bool(t: Boolean) = int(if (t) ONE else ZERO)
            return when (op) {
                "+" -> rat(l + r, a.d * b.d)
                "-" -> rat(l - r, a.d * b.d)
                "*" -> rat(a.n * b.n, a.d * b.d)
                "/", ":" -> if (b.n.signum() == 0) throw Undefined("除数不能为 0") else rat(l, a.d * b.n)
                ">" -> bool(l > r)
                "<" -> bool(l < r)
                ">=" -> bool(l >= r)
                "<=" -> bool(l <= r)
                else -> null
            }
        }
        val x = toDouble(a)
        val y = toDouble(b)
        return when (op) {
            "+" -> approx(x + y)
            "-" -> approx(x - y)
            "*" -> approx(x * y)
            "/", ":" -> if (y == 0.0) throw Undefined("除数不能为 0") else approx(x / y)
            ">" -> approx(if (x > y) 1.0 else 0.0)
            "<" -> approx(if (x < y) 1.0 else 0.0)
            ">=" -> approx(if (x >= y) 1.0 else 0.0)
            "<=" -> approx(if (x <= y) 1.0 else 0.0)
            else -> null
        }
    }

    private fun power(a: Value, b: Value): Value? {
        if (a is Value.Exact && b is Value.Exact && b.d == ONE) {
            val e = b.n
            if (a.d == ONE && a.n.abs() <= ONE) {
                if (a.n.signum() == 0) return if (e.signum() < 0) null else int(if (e.signum() == 0) ONE else ZERO)
                return int(if (a.n.signum() < 0 && e.testBit(0)) ONE.negate() else ONE)
            }
            if (e.bitLength() > 20) throw TooBig()
            val k = abs(e.toInt())
            if (maxOf(a.n.abs().bitLength(), a.d.bitLength()).toLong() * k > MAX_BITS * 2L) throw TooBig()
            val n = a.n.pow(k)
            val d = a.d.pow(k)
            return if (e.signum() >= 0) rat(n, d) else if (n.signum() == 0) null else rat(d, n)
        }
        return approx(toDouble(a).pow(toDouble(b)))
    }

    private fun roundInt(v: Value): BigInteger =
        if (v is Value.Exact) BigDecimal(v.n).divide(BigDecimal(v.d), 0, RoundingMode.HALF_UP).toBigInteger()
        else BigDecimal(toDouble(v)).setScale(0, RoundingMode.HALF_UP).toBigInteger()

    private fun floorInt(n: BigInteger, d: BigInteger): BigInteger {
        val qr = n.divideAndRemainder(d)
        return if (qr[1].signum() < 0) qr[0] - ONE else qr[0]
    }

    private fun applyFunc(f: String, a: List<Value>): Value? {
        val v = a[0]
        if (v is Value.Exact) {
            when (f) {
                "abs" -> return Value.Exact(v.n.abs(), v.d)
                "floor" -> return int(floorInt(v.n, v.d))
                "ceil" -> return int(floorInt(v.n.negate(), v.d).negate())
                "sqrt" -> {
                    if (v.n.signum() < 0) throw Undefined("负数不能开平方")
                    val n = isqrt(v.n)
                    val d = isqrt(v.d)
                    if (n * n == v.n && d * d == v.d) return rat(n, d)
                }
            }
        }
        if (f == "mod") {
            val b = a[1]
            if (v is Value.Exact && b is Value.Exact) {
                if (b.n.signum() == 0) return null
                return rat((v.n * b.d).rem(b.n * v.d), v.d * b.d)
            }
            val y = toDouble(b)
            return if (y == 0.0) null else approx(toDouble(v) % y)
        }
        if (f == "gcd" || f == "lcm") {
            val p = roundInt(v).abs()
            val q = roundInt(a[1]).abs()
            val g = p.gcd(q)
            return if (f == "gcd") int(g) else if (g.signum() == 0) int(ZERO) else rat(p / g * q, ONE)
        }
        if (f == "perm" || f == "comb") return choose(v, a[1], f == "comb")
        if (f == "min" || f == "max") {
            val less = toDouble(v) <= toDouble(a[1])
            return if (less == (f == "min")) v else a[1]
        }
        val x = toDouble(v)
        return when (f) {
            "sin" -> approx(snap(sin(x), x))
            "cos" -> approx(snap(cos(x), x))
            "tan" -> if (snap(cos(x), x) == 0.0) throw Undefined("tan 90°、270° 这类角没有值")
                else approx(snap(tan(x), x))
            "asin" -> if (abs(x) > 1) throw Undefined("arcsin 里的数要在 −1 到 1 之间") else approx(asin(x))
            "acos" -> if (abs(x) > 1) throw Undefined("arccos 里的数要在 −1 到 1 之间") else approx(acos(x))
            "atan" -> approx(atan(x))
            "ln" -> if (x <= 0) throw Undefined(LOG_ARG) else approx(ln(x))
            "lg" -> if (x <= 0) throw Undefined(LOG_ARG) else approx(log10(x))
            "log2" -> if (x <= 0) throw Undefined(LOG_ARG) else approx(log2(x))
            "sqrt" -> if (x < 0) throw Undefined("负数不能开平方") else approx(sqrt(x))
            "abs" -> approx(abs(x))
            "floor" -> approx(floor(x))
            "ceil" -> approx(ceil(x))
            "exp" -> approx(exp(x))
            "log" -> {
                val base = toDouble(a[1])
                if (x <= 0) throw Undefined(LOG_ARG)
                if (base <= 0 || base == 1.0) throw Undefined("对数的底数要大于 0 且不等于 1")
                else approx(ln(x) / ln(base))
            }
            else -> null
        }
    }

    /** π 只能取近似值，把 sin 180°、cos 90° 这种误差归零 */
    private fun snap(r: Double, x: Double) = if (abs(r) < 1e-12 && abs(x) > 1e-6) 0.0 else r

    /** 排列 A(n,k) 与组合 C(n,k)，n 是下标、k 是上标 */
    private fun choose(a: Value, b: Value, comb: Boolean): Value? {
        fun whole(v: Value): BigInteger? {
            if (v is Value.Exact) return if (v.d == ONE) v.n else null
            val x = toDouble(v)
            return if (x == floor(x) && abs(x) <= 1e15) BigInteger.valueOf(x.toLong()) else null
        }
        val n = whole(a) ?: return null
        var k = whole(b) ?: return null
        if (k.signum() < 0 || n < k) throw Undefined("上标要在 0 到下标之间")
        if (comb) k = k.min(n - k)
        if (k > BigInteger.valueOf(8000)) throw TooBig()
        var r = ONE
        for (i in 0 until k.toInt()) {
            r *= n - BigInteger.valueOf(i.toLong())
            if (comb) r /= BigInteger.valueOf(i + 1L)
            if (r.bitLength() > MAX_BITS) throw TooBig()
        }
        return int(r)
    }

    /** 整数平方根（BigInteger.sqrt 在旧版安卓上没有） */
    private fun isqrt(n: BigInteger): BigInteger {
        if (n.signum() == 0) return n
        var x = ONE.shiftLeft((n.bitLength() + 1) / 2)
        while (true) {
            val y = (x + n / x).shiftRight(1)
            if (y >= x) return x
            x = y
        }
    }

    private fun fact(a: Value, step: Int): Value? {
        val v = if (a is Value.Exact) {
            if (a.d != ONE) return null
            a.n
        } else {
            val x = toDouble(a)
            if (x != floor(x) || abs(x) > 1e9) return null
            BigInteger.valueOf(x.toLong())
        }
        if (v.signum() < 0) return null
        if (v > BigInteger.valueOf(8000)) throw TooBig()
        var r = ONE
        var i = v.toInt()
        while (i > 1) {
            r *= BigInteger.valueOf(i.toLong())
            if (r.bitLength() > MAX_BITS) throw TooBig()
            i -= step
        }
        return int(r)
    }

    // ---------- 显示 ----------

    /** sep 是整数部分三位一组的分隔符，传空串则不分组 */
    fun format(v: Value, sep: String = ""): String {
        fun group(plain: String): String {
            val sign = if (plain.startsWith("-")) "-" else ""
            val body = plain.removePrefix("-")
            val whole = body.substringBefore('.')
            val rest = body.substring(whole.length)
            val head = (whole.length - 1) % 3 + 1
            val grouped = (listOf(whole.take(head)) + whole.drop(head).chunked(3)).joinToString(sep)
            return sign + grouped + rest
        }
        val tiny = BigDecimal("1e-9")
        val dec: BigDecimal = when (v) {
            is Value.Exact -> {
                if (v.d == ONE) return group(v.n.toString())
                val q = BigDecimal(v.n).divide(BigDecimal(v.d), MathContext(MAX_BITS / 3))
                if (q.abs() < tiny) return q.round(MathContext(9)).stripTrailingZeros().toString().replace("E", "e")
                q
            }
            is Value.Approx -> {
                val x = v.x
                if (x.isNaN()) return "错误"
                if (x.isInfinite()) return if (x > 0) "∞" else "-∞"
                if (x != 0.0 && (abs(x) >= 1e15 || abs(x) < 1e-9)) {
                    return String.format(java.util.Locale.US, "%.8e", x).replace("e+", "e")
                }
                BigDecimal(x)
            }
        }
        val r = dec.setScale(10, RoundingMode.HALF_UP)
        return group(if (r.signum() == 0) "0" else r.stripTrailingZeros().toPlainString())
    }
}
