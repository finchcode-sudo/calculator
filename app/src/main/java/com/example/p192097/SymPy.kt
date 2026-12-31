package com.example.p192097

/** 把编辑器内容翻译成 SymPy 表达式；有空框或不支持的符号时返回 null */
internal object SymPy {

    private class Unsupported : RuntimeException()

    private class Piece(var text: String, val starts: Boolean, val ends: Boolean, val number: Boolean = false)

    private val FUNCS = mapOf(
        "sin" to "sin", "cos" to "cos", "tan" to "tan", "asin" to "asin", "acos" to "acos",
        "atan" to "atan", "lcm" to "lcm", "gcd" to "gcd", "mod" to "Mod"
    )

    private val OPS = mapOf(
        "+" to "+", "-" to "-", "−" to "-", "×" to "*", "·" to "*", "•" to "*", "÷" to "/",
        ":" to "/", ">" to ">", "<" to "<", "⩾" to ">=", "⩽" to "<=", "," to ","
    )

    fun expression(editor: Editor): String? = attempt {
        val text = items(editor.root.items)
        // 矩阵运算里 × 单独记成 @，好让两个向量做叉积
        if ("Matrix(" in text) items(editor.root.items, matrix = true) else text
    }

    fun sides(editor: Editor): Pair<String, String>? {
        val all = editor.root.items
        val eq = all.indexOfFirst { it is Atom && it.show == "=" }
        if (eq < 0) return null
        return attempt { items(all.take(eq)) to items(all.drop(eq + 1)) }
    }

    /** 方程组：每行的左右两边依次排列；有填不全的行返回 null */
    fun system(editor: Editor): List<String>? = attempt {
        editor.lines().flatMap { line ->
            val eq = line.indexOfFirst { it is Atom && it.show == "=" }
            listOf(items(line.take(eq)), items(line.drop(eq + 1)))
        }
    }

    /** 不等式组：依次是每行的左边、不等号、右边 */
    fun inequalities(editor: Editor): List<String>? = attempt {
        editor.lines().filter { it.isNotEmpty() }.flatMap { line ->
            val at = line.indexOfFirst { it is Atom && it.show in listOf(">", "<", "⩾", "⩽") }
            listOf(items(line.take(at)), (line[at] as Atom).show, items(line.drop(at + 1)))
        }
    }

    /** 只有微积分结构或含字母时才需要 SymPy */
    fun needed(s: Seq): Boolean = s.items.any { n ->
        when (n) {
            is Atom -> n.show == "i" || n.show == "∠" || (n.show.length == 1 && n.show[0].isLetter() && n.show !in listOf("e", "π"))
            is Struct -> n.kind in listOf(Kind.DERIV, Kind.INT, Kind.DEFINT, Kind.SUM, Kind.PROD, Kind.LIM, Kind.MATRIX) ||
                n.slots.any { needed(it) }
        }
    }

    private fun <T> attempt(block: () -> T): T? = try {
        block()
    } catch (e: Unsupported) {
        null
    }

    private fun items(list: List<Node>, matrix: Boolean = false): String {
        if (list.any { it is Atom && it.show == "∠" }) return polarSum(list, matrix)
        val out = ArrayList<Piece>()
        val nodes = mixed(list)
        var i = 0
        while (i < nodes.size) {
            val n = nodes[i++]
            when (n) {
                // 极限、求和、连乘管到这一项结束：lim 8x×x 是 8x×x 整个取极限
                is Struct -> if (n.kind in listOf(Kind.LIM, Kind.SUM, Kind.PROD)) {
                    val end = termEnd(nodes, i)
                    out.add(Piece(struct(n, matrix, nodes.subList(i, end)), starts = true, ends = true))
                    i = end
                } else {
                    // 带正负号的系数项是加减关系，前面不能补乘号
                    val signed = n.kind == Kind.PARAM && n.hint.length > 1
                    out.add(Piece(struct(n, matrix), starts = !signed, ends = true))
                }
                is Atom ->
                    if (matrix && n.show == "×") out.add(Piece("@", starts = false, ends = false))
                    else atom(n.show, n.code, out)
            }
        }
        if (out.isEmpty()) throw Unsupported()
        val text = StringBuilder()
        var prev: Piece? = null
        for (p in out) {
            if (prev != null && prev.ends && p.starts) text.append('*')
            text.append(if (p.number) number(p.text) else p.text)
            prev = p
        }
        return text.toString()
    }

    /** 从 from 起到最外层的加减号（或多出来的右括号）为止 */
    private fun termEnd(list: List<Node>, from: Int): Int {
        var depth = 0
        for (i in from until list.size) {
            val show = (list[i] as? Atom)?.show ?: continue
            if (show in listOf("(", "[", "{")) depth++
            if (show in listOf(")", "]", "}") && --depth < 0) return i
            val before = (list.getOrNull(i - 1) as? Atom)?.show
            if (depth == 0 && show in listOf("+", "-", "−") && before !in listOf("×", "·", "÷")) return i
        }
        return list.size
    }

    /** 按最外层的加减号拆开，每一项里的 r∠θ 单独换算 */
    private fun polarSum(list: List<Node>, matrix: Boolean): String {
        val text = StringBuilder()
        var depth = 0
        var from = 0
        fun term(to: Int) {
            val part = list.subList(from, to)
            val at = part.indexOfFirst { it is Atom && it.show == "∠" }
            text.append(if (at < 0) items(part, matrix) else polar(part.take(at), part.drop(at + 1), matrix))
        }
        list.forEachIndexed { i, n ->
            val show = (n as? Atom)?.show ?: return@forEachIndexed
            if (show in listOf("(", "[", "{")) depth++
            if (show in listOf(")", "]", "}")) depth--
            // 紧跟在 ∠ 或运算符后面的减号是负号，不拆
            val before = (list.getOrNull(i - 1) as? Atom)?.show
            if (depth == 0 && i > 0 && show in listOf("+", "-", "−") && before !in listOf("∠", "×", "·", "÷", "+", "-", "−")) {
                term(i)
                text.append(OPS.getValue(show))
                from = i + 1
            }
        }
        // 整个式子被括号包着时无法拆项
        if (from == 0 && (list.firstOrNull() as? Atom)?.show == "(") throw Unsupported()
        term(list.size)
        return text.toString()
    }

    /** 模 r、辐角 θ；没写 ° 时也按角度算 */
    private fun polar(r: List<Node>, angle: List<Node>, matrix: Boolean): String {
        if (angle.any { it is Atom && it.show == "∠" }) throw Unsupported()
        val theta = items(angle, matrix)
        val degrees = angle.any { it is Atom && it.show == "°" }
        return "POLAR(${items(r, matrix)},${if (degrees) theta else "($theta)*pi/180"})"
    }

    private fun number(t: String): String {
        if (t.toBigDecimalOrNull() == null) throw Unsupported()
        return if ('.' in t) "Rational('$t')" else "Integer(${t.trimStart('0').ifEmpty { "0" }})"
    }

    private fun atom(show: String, code: String, out: MutableList<Piece>) {
        val last = out.lastOrNull()
        when {
            show.length == 1 && (show[0] in '0'..'9' || show == ".") ->
                if (last != null && last.number) last.text += show
                else out.add(Piece(show, starts = true, ends = true, number = true))
            code in FUNCS -> out.add(Piece(FUNCS.getValue(code), starts = true, ends = false))
            show in OPS -> out.add(Piece(OPS.getValue(show), starts = false, ends = false))
            show in listOf("(", "[", "{") -> out.add(Piece("(", starts = true, ends = false))
            show in listOf(")", "]", "}") -> out.add(Piece(")", starts = false, ends = true))
            show == "%" -> out.add(Piece("/Integer(100)", starts = false, ends = true))
            show == "°" -> out.add(Piece("*pi/180", starts = false, ends = true))
            show == "π" -> out.add(Piece("pi", starts = true, ends = true))
            show == "e" -> out.add(Piece("E", starts = true, ends = true))
            show == "i" -> out.add(Piece("I", starts = true, ends = true))
            show == "∞" -> out.add(Piece("oo", starts = true, ends = true))
            show.length == 1 && show[0].isLetter() -> out.add(Piece("Symbol('$show')", starts = true, ends = true))
            else -> throw Unsupported()
        }
    }

    private fun struct(s: Struct, matrix: Boolean, tail: List<Node> = emptyList()): String {
        fun v(k: Int) = "(" + items(s.slots[k].items, matrix) + ")"
        fun empty(k: Int) = s.slots[k].items.isEmpty()

        /** 极限、求和、连乘的式子：连同后面同一项的部分 */
        fun body() = if (tail.isEmpty() || empty(2)) v(2)
        else "(" + items(listOf(Atom("(")) + s.slots[2].items + Atom(")") + tail, matrix) + ")"

        /** 下限框写成 n=1 时拆出变量 */
        fun lower(k: Int): Pair<String, String> {
            val list = s.slots[k].items
            val eq = list.indexOfFirst { it is Atom && it.show == "=" }
            return if (eq < 0) "None" to v(k) else items(list.take(eq), matrix) to "(" + items(list.drop(eq + 1), matrix) + ")"
        }

        return when (s.kind) {
            Kind.SIN, Kind.COS, Kind.TAN, Kind.ASIN, Kind.ACOS, Kind.ATAN,
            Kind.LCM, Kind.GCD, Kind.MOD ->
                FUNCS.getValue(s.kind.fn) + s.slots.indices.joinToString(",", "(", ")") { v(it) }
            Kind.LOG -> "log(${v(1)},${if (empty(0)) "10" else v(0)})"
            Kind.POW -> "(${v(0)}**${v(1)})"
            Kind.ROOT -> if (empty(0)) "sqrt${v(1)}" else "root(${v(1)},${v(0)})"
            Kind.FRAC -> "(${v(0)}/${v(1)})"
            Kind.ABS -> "Abs${v(0)}"
            Kind.LN -> "log${v(0)}"
            Kind.LG -> "log(${v(0)},10)"
            Kind.LOG2 -> "log(${v(0)},2)"
            Kind.FACT -> "factorial${v(0)}"
            Kind.FACT2 -> "factorial2${v(0)}"
            Kind.DERIV -> "D${v(0)}"
            Kind.INT -> "INT${v(0)}"
            Kind.DEFINT -> "DI(${v(2)},${v(0)},${v(1)})"
            Kind.SUM, Kind.PROD -> {
                val (name, start) = lower(0)
                "${if (s.kind == Kind.SUM) "SUM" else "PRODUCT"}(${body()},$name,$start,${v(1)})"
            }
            Kind.LIM -> "LIM(${body()},${if (empty(0)) "None" else v(0)},${v(1)})"
            Kind.MATRIX -> (0 until s.rows).joinToString(",", "Matrix([", "])") { r ->
                (0 until s.cols).joinToString(",", "[", "]") { c -> v(r * s.cols + c) }
            }
            Kind.PERM -> "ff(${v(0)},${v(1)})"
            Kind.COMB -> "binomial(${v(0)},${v(1)})"
            // 没填的系数框按提示字母参与求解
            Kind.PARAM -> if (empty(0)) {
                val name = "Symbol('${s.hint.trimStart('+', '-', '−')}')"
                when (s.hint[0]) { '+' -> "+$name"; '-', '−' -> "-$name"; else -> name }
            } else {
                val inner = v(0)
                val first = (s.slots[0].items.first() as? Atom)?.show
                when {
                    s.hint.length == 1 -> inner
                    first in listOf("+", "-", "−") || s.hint[0] == '+' -> "+$inner"
                    else -> "-$inner"
                }
            }
        }
    }
}
