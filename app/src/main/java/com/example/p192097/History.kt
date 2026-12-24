package com.example.p192097

/** 一条历史记录：算式（Editor.save 的结果）和当时的答案 */
internal class Entry(val time: Long, val formula: String, val result: String)

internal object History {
    private const val MAX = 100
    private const val MAX_RESULT = 400

    /** 旧的在前；和最后一条算式相同时只更新那一条 */
    fun add(list: List<Entry>, formula: String, result: String, time: Long): List<Entry> {
        val last = list.lastOrNull()
        val same = last?.formula == formula
        val answer = when {
            result.isEmpty() && same -> last!!.result
            result.length > MAX_RESULT -> result.take(MAX_RESULT) + "…"
            else -> result
        }
        return (if (same) list.dropLast(1) else list).plus(Entry(time, formula, answer)).takeLast(MAX)
    }

    fun encode(list: List<Entry>): String = buildString {
        list.forEach {
            put(it.time.toString())
            put(it.formula)
            put(it.result)
        }
    }

    fun decode(text: String): List<Entry> = try {
        val r = Reader(text)
        buildList { while (!r.done()) add(Entry(r.take().toLong(), r.take(), r.take())) }
    } catch (e: RuntimeException) {
        emptyList()
    }
}

/** 长度前缀写法：3:abc */
internal fun StringBuilder.put(s: String) {
    append(s.length).append(':').append(s)
}

internal class Reader(private val text: String) {
    private var at = 0

    fun done() = at >= text.length

    fun peek() = text[at]

    fun skip() {
        at++
    }

    fun take(): String {
        val colon = text.indexOf(':', at)
        val n = text.substring(at, colon).toInt()
        at = colon + 1 + n
        return text.substring(colon + 1, at)
    }
}
