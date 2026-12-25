package com.example.p192097

/** cas.py 输出里的分数 ⟦F¦分子¦分母⟧、根号 ⟦R¦内容⟧ */
internal object Markup {
    sealed class Part {
        data class Plain(val text: String) : Part()
        data class Frac(val num: List<Part>, val den: List<Part>) : Part()
        data class Root(val body: List<Part>) : Part()
    }

    fun parse(s: String): List<Part> {
        var i = 0
        fun list(): List<Part> {
            val out = ArrayList<Part>()
            val text = StringBuilder()
            fun flush() {
                if (text.isNotEmpty()) out.add(Part.Plain(text.toString()))
                text.clear()
            }
            while (i < s.length && s[i] != '¦' && s[i] != '⟧') {
                if (s[i] != '⟦' || i + 2 >= s.length) {
                    text.append(s[i++])
                    continue
                }
                flush()
                val kind = s[i + 1]
                i += 3
                val first = list()
                if (kind == 'F') {
                    i++
                    out.add(Part.Frac(first, list()))
                } else {
                    out.add(Part.Root(first))
                }
                i++
            }
            flush()
            return out
        }
        return list()
    }

    /** 复制、历史记录用的单行写法 */
    fun plain(s: String): String = if ('⟦' in s) join(parse(s)) else s

    private fun join(parts: List<Part>): String = parts.joinToString("") {
        when (it) {
            is Part.Plain -> it.text
            is Part.Frac -> wrap(join(it.num)) + "/" + wrap(join(it.den))
            is Part.Root -> "√(" + join(it.body) + ")"
        }
    }

    private fun wrap(s: String) = if (s.all { it.isLetterOrDigit() }) s else "($s)"

    /** 整个结果是一个数字分数时也按分数画 */
    fun fraction(s: String): String {
        val m = Regex("([-−]?)(\\d+)/(\\d+)").matchEntire(s) ?: return s
        val (sign, n, d) = m.destructured
        return "$sign⟦F¦$n¦$d⟧"
    }
}
