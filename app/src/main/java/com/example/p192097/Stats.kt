package com.example.p192097

import kotlin.math.sqrt

internal object Stats {

    fun of(text: String): List<Pair<String, String>> {
        val parts = text.split(Regex("[\\s,，、;；]+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val data = parts.map {
            it.replace('−', '-').toDoubleOrNull()?.takeIf { v -> v.isFinite() }
                ?: return listOf("无法识别" to it)
        }.sorted()
        val n = data.size
        val sum = data.sum()
        val mean = sum / n
        val squares = data.sumOf { (it - mean) * (it - mean) }
        val median = (data[(n - 1) / 2] + data[n / 2]) / 2
        val counts = data.groupingBy { it }.eachCount()
        val top = counts.values.max()
        val mode = if (top == 1) "无" else counts.filterValues { it == top }.keys.joinToString("，") { num(it) }
        val rows = mutableListOf(
            "个数" to n.toString(),
            "总和" to num(sum),
            "平均数" to num(mean),
            "中位数" to num(median),
            "众数" to mode,
            "最小值" to num(data.first()),
            "最大值" to num(data.last()),
            "极差" to num(data.last() - data.first()),
            "方差" to num(squares / n),
            "标准差" to num(sqrt(squares / n))
        )
        if (n > 1) {
            rows.add("样本方差" to num(squares / (n - 1)))
            rows.add("样本标准差" to num(sqrt(squares / (n - 1))))
        }
        return rows
    }

    private fun num(v: Double) = Evaluator.format(Evaluator.Value.Approx(v))
}
