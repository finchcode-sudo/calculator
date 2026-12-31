package com.example.p192097

/** 公式编辑器的数据模型：一行内容是 Seq，里面是普通符号或带占位框的结构 */
/** fn 非空的是函数结构，显示成 fn(□) 或 fn(□,□) */
internal enum class Kind(val slots: Int, val first: Int = 0, val fn: String = "") {
    LOG(2), POW(2), ROOT(2, 1), FRAC(2), ABS(1), LN(1), LG(1), LOG2(1), FACT(1), FACT2(1),
    DERIV(1), INT(1), DEFINT(3, 1), SUM(3), PROD(3), LIM(3), MATRIX(2), PERM(2), COMB(2), PARAM(1),
    SIN(1, fn = "sin"), COS(1, fn = "cos"), TAN(1, fn = "tan"),
    ASIN(1, fn = "asin"), ACOS(1, fn = "acos"), ATAN(1, fn = "atan"),
    LCM(2, fn = "lcm"), GCD(2, fn = "gcd"), MOD(2, fn = "mod")
}

internal sealed class Node

/** show：屏幕上显示的字符；code：交给求值器的内容 */
internal class Atom(val show: String, val code: String = show) : Node()

/** difference 是左边减右边 */
data class Inequality(val difference: String, val greater: Boolean, val strict: Boolean)

/** 带分数：整数紧跟着数字分数时是相加（4½ = 4+½），不是相乘 */
internal fun mixed(list: List<Node>): List<Node> {
    fun digit(n: Node?) = n is Atom && n.show.length == 1 && n.show[0] in '0'..'9'
    fun number(s: Seq) = s.items.isNotEmpty() && s.items.all { digit(it) }
    val out = ArrayList<Node>()
    for (n in list) {
        var from = out.size
        while (from > 0 && digit(out[from - 1])) from--
        if (n is Struct && n.kind == Kind.FRAC && from < out.size && n.slots.all { number(it) } &&
            (out.getOrNull(from - 1) as? Atom)?.show != "."
        ) {
            out.add(from, Atom("("))
            out.add(Atom("+"))
            out.add(n)
            out.add(Atom(")"))
        } else {
            out.add(n)
        }
    }
    return out
}

/** hint：模板系数框里的提示字母，以 + 或 − 开头表示带符号项 */
internal class Struct(val kind: Kind, val hint: String = "") : Node() {
    lateinit var parent: Seq
    /** 矩阵的行数、列数；格子按行依次存放在 slots 里 */
    var rows = 2
        private set
    var cols = 2
        private set
    val slots: MutableList<Seq> = MutableList(if (kind == Kind.MATRIX) 4 else kind.slots) { Seq(this) }

    fun resize(r: Int, c: Int) {
        val next = List(r * c) { i ->
            val row = i / c
            val col = i % c
            if (row < rows && col < cols) slots[row * cols + col] else Seq(this)
        }
        rows = r
        cols = c
        slots.clear()
        slots.addAll(next)
    }

    fun isEmpty() = slots.all { it.items.isEmpty() }
}

internal class Seq(val owner: Struct? = null) {
    val items = mutableListOf<Node>()
}

internal class Editor {
    val root = Seq()
    var seq: Seq = root
        private set
    var index = 0
        private set

    fun isEmpty() = root.items.isEmpty()

    fun moveTo(s: Seq, i: Int) {
        seq = s
        index = i.coerceIn(0, s.items.size)
    }

    fun clear() {
        root.items.clear()
        moveTo(root, 0)
    }

    /** 整个算式存成文字，历史记录用 */
    fun save(): String = buildString { write(root) }

    fun load(text: String) {
        clear()
        try {
            read(Reader(text), root)
        } catch (e: RuntimeException) {
            root.items.clear()
        }
        moveTo(root, root.items.size)
    }

    private fun StringBuilder.write(s: Seq) {
        append('[')
        s.items.forEach { n ->
            when (n) {
                is Atom -> {
                    append('a')
                    put(n.show)
                    put(n.code)
                }
                is Struct -> {
                    append('s')
                    put(n.kind.name)
                    put(n.hint)
                    put(n.rows.toString())
                    put(n.cols.toString())
                    n.slots.forEach { write(it) }
                }
            }
        }
        append(']')
    }

    private fun read(r: Reader, into: Seq) {
        r.skip() // [
        while (r.peek() != ']') {
            val tag = r.peek()
            r.skip()
            if (tag == 'a') {
                into.items.add(Atom(r.take(), r.take()))
            } else {
                val s = Struct(Kind.valueOf(r.take()), r.take())
                val rows = r.take().toInt()
                val cols = r.take().toInt()
                if (s.kind == Kind.MATRIX) s.resize(rows, cols)
                s.parent = into
                s.slots.forEach { read(r, it) }
                into.items.add(s)
            }
        }
        r.skip() // ]
    }

    private fun add(n: Node) {
        if (n is Struct) n.parent = seq
        seq.items.add(index, n)
        index++
    }

    fun insertAtom(show: String, code: String = show) = add(Atom(show, code))

    /** 按键文字：函数名和左括号拆开，例如 "sin(" */
    fun insertKey(text: String) {
        if (text.length > 1 && text.endsWith("(")) {
            val name = text.dropLast(1)
            val show = if (name.startsWith("a") && name.length == 4) "arc" + name.drop(1) else name
            insertAtom(show, name)
            insertAtom("(")
        } else if (text == ">=" || text == "<=") {
            insertAtom(if (text == ">=") "⩾" else "⩽", text)
        } else if (text == "π" || text == "e") {
            insertAtom(text, "($text)")
        } else {
            insertAtom(if (text == ".") "." else text, text)
        }
    }

    private fun insertParam(hint: String) {
        val s = Struct(Kind.PARAM, hint)
        add(s)
        moveTo(s.slots[0], 0)
    }

    /** 等号两边的式子；不是关于 x、y 的方程则为 null */
    fun sides(fill: Boolean = false): Pair<String, String>? {
        fillParams = fill
        try {
            return splitSides()
        } finally {
            fillParams = false
        }
    }

    /** 画图时给没填的系数代默认值 */
    private var fillParams = false

    private fun splitSides(): Pair<String, String>? {
        val eq = root.items.indices.filter { (root.items[it] as? Atom)?.show == "=" }
        if (eq.size != 1 || root.items.any { it is Atom && it.show == "\n" }) return null
        val l = code(Seq().also { it.items.addAll(root.items.take(eq[0])) })
        val r = code(Seq().also { it.items.addAll(root.items.drop(eq[0] + 1)) })
        val plain = plainText()
        // 含 y' 的是微分方程，这里解不了，不给求解按钮
        if (root.items.any { it is Struct && it.kind == Kind.DERIV && "y" in plain(it.slots[0]) }) return null
        if (l.isEmpty() || r.isEmpty() || ('x' !in plain && 'y' !in plain)) return null
        return l to r
    }

    /** 光标处在几层对数底数里 */
    private fun logDepth(): Int {
        var s = seq
        var n = 0
        while (true) {
            val o = s.owner ?: return n
            if (o.kind == Kind.LOG && s === o.slots[0]) n++
            s = o.parent
        }
    }

    fun insertStruct(kind: Kind) {
        // 底数里套对数最多三层，再深就看不清了
        // 空底数里再按对数：和 log₁₀ 一样套到真数里，不往底数里钻
        val outer = seq.owner
        if (kind == Kind.LOG && outer?.kind == Kind.LOG && seq === outer.slots[0] && seq.items.isEmpty()) {
            moveTo(outer.slots[1], outer.slots[1].items.size)
        }
        if (kind == Kind.LOG && logDepth() >= 3) return
        val s = Struct(kind)
        // 指数：把光标前面的数或变量当作底数
        var grabbed = false
        if (kind == Kind.POW && index > 0) {
            var from = index
            while (from > 0 && isDigit(seq.items[from - 1])) from--
            if (from == index && (seq.items[index - 1] as? Atom)?.show == ")") {
                // 整个括号一起作底数
                var depth = 0
                for (j in index - 1 downTo 0) {
                    val show = (seq.items[j] as? Atom)?.show
                    if (show == ")") depth++
                    if (show == "(" && --depth == 0) { from = j; break }
                }
            }
            if (from == index) {
                val p = seq.items[index - 1]
                if (p is Struct || (p is Atom && p.show.length == 1 && p.show[0].isLetter())) from = index - 1
            }
            if (from < index) {
                val part = seq.items.subList(from, index)
                part.forEach { if (it is Struct) it.parent = s.slots[0] }
                s.slots[0].items.addAll(part)
                part.clear()
                index = from
                grabbed = true
            }
        }
        add(s)
        moveTo(s.slots[if (grabbed) 1 else kind.first], 0)
    }

    private fun isDigit(n: Node) = n is Atom && n.show.length == 1 && (n.show[0].isDigit() || n.show == ".")

    /** 含字母的式子按 = 输入等号（方程）；求和、连乘的下限框里用来写 n=1 */
    fun insertEquals() {
        val o = seq.owner
        if (o != null && (o.kind == Kind.SUM || o.kind == Kind.PROD) && seq === o.slots[0]) {
            insertAtom("=")
            return
        }
        // 按当前这一行判断，方程组每行都能输入等号
        var top = seq
        var at = index
        while (top.owner != null) {
            val s = top.owner!!
            top = s.parent
            at = top.items.indexOf(s) + 1
        }
        var from = at
        while (from > 0 && !isBreak(top.items[from - 1])) from--
        var to = at
        while (to < top.items.size && !isBreak(top.items[to])) to++
        val line = Seq().also { it.items.addAll(top.items.subList(from, to)) }
        if (!SymPy.needed(line) || hasMatrix(line)) return
        if (line.items.any { it is Atom && (it.show == "=" || it.show == "∠") }) return
        moveTo(top, at)
        insertAtom("=")
    }

    private fun isBreak(n: Node) = n is Atom && n.show == "\n"

    /** 光标所在的最内层矩阵 */
    fun currentMatrix(): Struct? {
        var s = seq.owner
        while (s != null && s.kind != Kind.MATRIX) s = s.parent.owner
        return s
    }

    /** 增减矩阵的行和列（1 到 6），原有内容保留 */
    fun resizeMatrix(dRows: Int, dCols: Int) {
        val m = currentMatrix() ?: return
        m.resize((m.rows + dRows).coerceIn(1, 6), (m.cols + dCols).coerceIn(1, 6))
        // 光标所在的格子被删掉时挪到最后一格
        var s = seq
        while (s.owner != null && s.owner !== m) s = s.owner!!.parent
        if (m.slots.none { it === s }) moveTo(m.slots.last(), m.slots.last().items.size)
    }

    /** 最外层第一个定积分的下限、上限、被积式（求值器写法）和被积式的可读文本 */
    fun definite(): List<String>? {
        val s = root.items.filterIsInstance<Struct>().firstOrNull { it.kind == Kind.DEFINT } ?: return null
        return s.slots.map { code(it) } + plain(s.slots[2])
    }

    /** 按换行分开的各行（忽略空行） */
    fun lines(): List<List<Node>> {
        val out = mutableListOf(mutableListOf<Node>())
        root.items.forEach { if (isBreak(it)) out.add(mutableListOf()) else out.last().add(it) }
        return out.filter { it.isNotEmpty() }
    }

    /** 至少两行且每行一个等号 */
    /** 一行一个不等式（含 x 或 y）时返回每个不等式，否则 null */
    fun inequalities(): List<Inequality>? {
        val rows = lines().filter { it.isNotEmpty() }
        if (rows.isEmpty()) return null
        return rows.map { line ->
            val at = line.indices.filter { (line[it] as? Atom)?.show in listOf(">", "<", "⩾", "⩽") }
            if (at.size != 1 || line.any { it is Atom && it.show == "=" }) return null
            val op = (line[at[0]] as Atom).show
            val l = code(Seq().also { it.items.addAll(line.take(at[0])) })
            val r = code(Seq().also { it.items.addAll(line.drop(at[0] + 1)) })
            val used = plain(Seq().also { it.items.addAll(line) })
            if (l.isEmpty() || r.isEmpty() || ('x' !in used && 'y' !in used)) return null
            Inequality("($l)-($r)", greater = op == ">" || op == "⩾", strict = op == ">" || op == "<")
        }
    }

    fun isSystem(): Boolean {
        val l = lines()
        return l.size > 1 && l.all { line -> line.count { it is Atom && it.show == "=" } == 1 }
    }

    private fun hasMatrix(s: Seq): Boolean = s.items.any { n ->
        n is Struct && (n.kind == Kind.MATRIX || n.slots.any { hasMatrix(it) })
    }

    fun newLine() {
        // 换行只出现在最外层
        while (seq.owner != null) {
            val o = seq.owner!!
            moveTo(o.parent, o.parent.items.indexOf(o) + 1)
        }
        if (root.items.isEmpty()) {
            // 空白时开方程组，光标留在第一行
            insertAtom("\n")
            moveTo(root, 0)
            return
        }
        // 当前行还没填：回车不动，免得光标跑掉、空行越加越多
        if ((index == 0 || isBreak(root.items[index - 1])) &&
            (index == root.items.size || isBreak(root.items[index]))
        ) return
        // 下一行本来就是空的：直接下去，不再多加一行
        val next = root.items.getOrNull(index)
        val after = root.items.getOrNull(index + 1)
        if (index > 0 && !isBreak(root.items[index - 1]) && next != null && isBreak(next) &&
            (after == null || isBreak(after))
        ) {
            moveTo(root, index + 1)
            return
        }
        insertAtom("\n")
    }

    private fun positions(s: Seq, out: MutableList<Pair<Seq, Int>>) {
        for (i in 0..s.items.size) {
            out.add(s to i)
            (s.items.getOrNull(i) as? Struct)?.slots?.forEach { positions(it, out) }
        }
    }

    fun move(d: Int) {
        val all = mutableListOf<Pair<Seq, Int>>()
        positions(root, all)
        val cur = all.indexOfFirst { it.first === seq && it.second == index }
        val (s, i) = all[(cur + d).coerceIn(0, all.size - 1)]
        moveTo(s, i)
    }

    fun backspace() {
        if (index > 0) {
            val p = seq.items[index - 1]
            if (p is Struct && !p.isEmpty()) {
                val last = p.slots.last()
                moveTo(last, last.items.size)
            } else {
                seq.items.removeAt(index - 1)
                index--
            }
            return
        }
        val o = seq.owner ?: return
        if (o.isEmpty() && o.kind != Kind.PARAM) {
            val at = o.parent.items.indexOf(o)
            o.parent.items.removeAt(at)
            moveTo(o.parent, at)
        } else {
            move(-1)
        }
    }

    /** 模板文字：[a/b] 是分数，²/ˣ 是指数，logₐ 是对数 */
    fun insertTemplate(t: String) {
        var i = 0
        while (i < t.length) {
            val c = t[i]
            when {
                c == '{' -> {
                    val end = t.indexOf('}', i)
                    insertParam(t.substring(i + 1, end))
                    leave(seq.owner!!)
                    i = end
                }
                c == '[' -> {
                    val slash = t.indexOf('/', i)
                    val end = t.indexOf(']', i)
                    insertStruct(Kind.FRAC)
                    val f = seq.owner!!
                    insertTemplate(t.substring(i + 1, slash))
                    moveTo(f.slots[1], 0)
                    insertTemplate(t.substring(slash + 1, end))
                    leave(f)
                    i = end
                }
                c == '²' || c == 'ˣ' -> {
                    insertStruct(Kind.POW)
                    val s = seq.owner!!
                    insertKey(if (c == '²') "2" else "x")
                    leave(s)
                }
                t.startsWith("logₐ", i) -> {
                    insertStruct(Kind.LOG)
                    val l = seq.owner!!
                    insertParam("a")
                    leave(seq.owner!!)
                    moveTo(l.slots[1], 0)
                    insertKey("x")
                    leave(l)
                    i += 3
                    if (i + 1 < t.length && t[i + 1] == 'x') i++
                }
                else -> insertKey(c.toString())
            }
            i++
        }
    }

    /** 插入模板并把光标放进第一个系数框；当前行已有内容时另起一行，不覆盖 */
    fun applyTemplate(t: String) {
        // 回到最外层
        while (seq.owner != null) leave(seq.owner!!)
        var from = index
        while (from > 0 && !isBreak(root.items[from - 1])) from--
        var to = index
        while (to < root.items.size && !isBreak(root.items[to])) to++
        // 这一行只有没填过的空模板时直接替换，不另起一行
        val line = root.items.subList(from, to)
        if (line.all { blank(it) }) {
            line.clear()
            to = from
        }
        moveTo(root, to)
        if (to > from) insertAtom("\n")
        val start = index
        insertTemplate(t)
        val all = mutableListOf<Pair<Seq, Int>>()
        root.items.subList(start, index).forEach { n ->
            (n as? Struct)?.slots?.forEach { positions(it, all) }
        }
        val first = all.firstOrNull { it.first.owner?.kind == Kind.PARAM && it.first.items.isEmpty() }
        if (first != null) moveTo(first.first, 0)
    }

    private fun blank(n: Node): Boolean =
        n is Struct && n.slots.all { slot -> slot.items.all { blank(it) } }

    private fun leave(s: Struct) = moveTo(s.parent, s.parent.items.indexOf(s) + 1)

    fun expression(): String = code(root)

    private fun code(s: Seq): String = mixed(s.items).joinToString("") {
        when (it) {
            is Atom -> it.code
            is Struct -> code(it)
        }
    }

    private fun code(s: Struct): String {
        val v = s.slots.map { code(it) }
        fun one(f: (String) -> String) = if (v[0].isEmpty()) "?" else f(v[0])
        if (s.kind.fn.isNotEmpty()) {
            return if (v.any { it.isEmpty() }) "?" else s.kind.fn + v.joinToString(",", "(", ")") { "($it)" }
        }
        return when (s.kind) {
            Kind.LOG -> if (v[1].isEmpty()) "?" else if (v[0].isEmpty()) "lg((${v[1]}))" else "log((${v[1]}),(${v[0]}))"
            Kind.POW -> if (v.any { it.isEmpty() }) "?" else "((${v[0]})^(${v[1]}))"
            Kind.ROOT -> if (v[1].isEmpty()) "?" else if (v[0].isEmpty()) "sqrt((${v[1]}))" else "((${v[1]})^(1/(${v[0]})))"
            Kind.FRAC -> if (v.any { it.isEmpty() }) "?" else "((${v[0]})/(${v[1]}))"
            Kind.ABS -> one { "abs(($it))" }
            Kind.LN -> one { "ln(($it))" }
            Kind.LG -> one { "lg(($it))" }
            Kind.LOG2 -> one { "log(($it),2)" }
            Kind.FACT -> one { "(($it)!)" }
            Kind.FACT2 -> one { "(($it)!!)" }
            Kind.PERM -> if (v.any { it.isEmpty() }) "?" else "perm((${v[0]}),(${v[1]}))"
            Kind.COMB -> if (v.any { it.isEmpty() }) "?" else "comb((${v[0]}),(${v[1]}))"
            Kind.PARAM -> if (v[0].isEmpty() && fillParams) {
                // 指数、对数的底取 2（取 1 画不出来），其余取 1
                val o = s.parent.owner
                val base = o != null && (o.kind == Kind.POW || o.kind == Kind.LOG) &&
                    s.parent === o.slots[0] && s.parent.items.size == 1
                val value = if (base) "2" else "1"
                if (s.hint.length == 1) "($value)" else "${s.hint[0]}($value)"
            } else one {
                if (s.hint.length == 1) "($it)"
                else if (it[0] in "+-−") it
                else "${s.hint[0]}($it)"
            }
            else -> "?"
        }
    }

    /** 复制用的可读文本 */
    fun plainText(): String = plain(root)

    private fun plain(s: Seq): String = s.items.withIndex().joinToString("") { (i, n) ->
        // 数字后面紧跟系数时加点号，避免 2 和 2 连成 22
        val dot = n is Struct && n.kind == Kind.PARAM && n.hint.length == 1 &&
            (s.items.getOrNull(i - 1) as? Atom)?.show?.all { it.isDigit() } == true
        (if (dot) "·" else "") + when (n) {
            is Atom -> n.show
            is Struct -> {
                val v = n.slots.map { plain(it) }
                when (n.kind) {
                    Kind.LOG -> "log_(${v[0]})(${v[1]})"
                    Kind.POW -> "(${v[0]})^(${v[1]})"
                    Kind.ROOT -> if (v[0].isEmpty()) "√(${v[1]})" else "${v[0]}√(${v[1]})"
                    Kind.FRAC -> "(${v[0]})/(${v[1]})"
                    Kind.ABS -> "|${v[0]}|"
                    Kind.LN -> "ln(${v[0]})"
                    Kind.LG -> "lg(${v[0]})"
                    Kind.LOG2 -> "log2(${v[0]})"
                    Kind.FACT -> "(${v[0]})!"
                    Kind.FACT2 -> "(${v[0]})!!"
                    Kind.DERIV -> "(${v[0]})′"
                    Kind.INT -> "∫(${v[0]})"
                    Kind.DEFINT -> "∫[${v[0]},${v[1]}](${v[2]})"
                    Kind.SUM -> "Σ[${v[0]},${v[1]}](${v[2]})"
                    Kind.PROD -> "Π[${v[0]},${v[1]}](${v[2]})"
                    Kind.LIM -> "lim[${v[0]}→${v[1]}](${v[2]})"
                    Kind.MATRIX -> v.chunked(n.cols).joinToString(";", "[", "]") { it.joinToString(",") }
                    Kind.PERM -> "A(${v[0]},${v[1]})"
                    Kind.COMB -> "C(${v[0]},${v[1]})"
                    Kind.SIN, Kind.COS, Kind.TAN, Kind.ASIN, Kind.ACOS, Kind.ATAN,
                    Kind.LCM, Kind.GCD, Kind.MOD -> "${shownName(n.kind)}(${v.joinToString(",")})"
                    Kind.PARAM ->
                        if (v[0].isEmpty()) n.hint
                        else if (n.hint.length == 1 || v[0][0] in "+-−") v[0]
                        else n.hint[0] + v[0]
                }
            }
        }
    }
}

/** 积分变量：有 x 用 x，其次 t，再次别的字母（和 cas.py 一致） */
internal fun integralVar(s: Seq): String {
    val found = sortedSetOf<String>()
    fun walk(q: Seq) {
        q.items.forEach { n ->
            when (n) {
                is Atom -> if (n.show.length == 1 && n.show[0].isLetter() && n.show !in listOf("e", "π", "i")) found.add(n.show)
                is Struct -> n.slots.forEach { walk(it) }
            }
        }
    }
    walk(s)
    return if ("x" in found) "x" else if ("t" in found) "t" else found.firstOrNull() ?: "x"
}

/** asin 显示成 arcsin */
internal fun shownName(k: Kind): String = if (k.fn.length == 4 && k.fn.startsWith("a")) "arc" + k.fn.drop(1) else k.fn
