package com.example.p192097

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** 单位换算：除温度外都按“1 单位 = factor 个基准单位”计算 */
internal object Units {
    class MeasureUnit(val name: String, val factor: BigDecimal)

    class Category(val name: String, val units: List<MeasureUnit>, val from: Int, val to: Int)

    private val MC = MathContext(24)

    private fun u(name: String, value: String, per: Int = 1) =
        MeasureUnit(name, BigDecimal(value).divide(BigDecimal(per), MC))

    val categories = listOf(
        Category(
            "长度", listOf(
                u("千米", "1000"), u("米", "1"), u("分米", "0.1"), u("厘米", "0.01"), u("毫米", "0.001"),
                u("微米", "0.000001"), u("纳米", "0.000000001"), u("里", "500"), u("丈", "10", 3),
                u("尺", "1", 3), u("寸", "1", 30), u("英里", "1609.344"), u("码", "0.9144"),
                u("英尺", "0.3048"), u("英寸", "0.0254"), u("海里", "1852")
            ), 0, 1
        ),
        Category(
            "面积", listOf(
                u("平方千米", "1000000"), u("公顷", "10000"), u("亩", "2000", 3), u("平方米", "1"),
                u("平方分米", "0.01"), u("平方厘米", "0.0001"), u("平方毫米", "0.000001"),
                u("英亩", "4046.8564224"), u("平方英尺", "0.09290304"), u("平方英寸", "0.00064516")
            ), 3, 5
        ),
        Category(
            "体积", listOf(
                u("立方米", "1"), u("立方分米", "0.001"), u("立方厘米", "0.000001"), u("升", "0.001"),
                u("毫升", "0.000001"), u("加仑(美)", "0.003785411784"), u("立方英尺", "0.028316846592"),
                u("立方英寸", "0.000016387064")
            ), 3, 4
        ),
        Category(
            "质量", listOf(
                u("吨", "1000"), u("千克", "1"), u("克", "0.001"), u("毫克", "0.000001"),
                u("斤", "0.5"), u("两", "0.05"), u("磅", "0.45359237"), u("盎司", "0.028349523125")
            ), 1, 2
        ),
        // 温度有零点偏移，factor 不用
        Category("温度", listOf(u("摄氏度", "1"), u("华氏度", "1"), u("开尔文", "1")), 0, 1)
    )

    fun convert(category: Category, value: BigDecimal, from: Int, to: Int): BigDecimal {
        if (category.name != "温度") {
            return value.multiply(category.units[from].factor).divide(category.units[to].factor, MC)
        }
        val zero = BigDecimal("273.15")
        val nine = BigDecimal(9)
        val five = BigDecimal(5)
        val t32 = BigDecimal(32)
        val celsius = when (from) {
            1 -> (value - t32).multiply(five).divide(nine, MC)
            2 -> value - zero
            else -> value
        }
        return when (to) {
            1 -> celsius.multiply(nine).divide(five, MC) + t32
            2 -> celsius + zero
            else -> celsius
        }
    }

    /** 保留 10 位有效数字，整数部分三位一组；太大太小用科学记数 */
    fun format(v: BigDecimal): String {
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(10, RoundingMode.HALF_UP)).stripTrailingZeros()
        val magnitude = r.precision() - r.scale()
        if (magnitude > 15 || magnitude < -8) return r.toString().replace("E+", "e").replace("E", "e")
        return group(r.toPlainString())
    }

    fun group(plain: String): String {
        val sign = if (plain.startsWith("-")) "-" else ""
        val body = plain.removePrefix("-")
        val whole = body.substringBefore('.')
        val head = (whole.length - 1) % 3 + 1
        return sign + (listOf(whole.take(head)) + whole.drop(head).chunked(3)).joinToString(",") + body.drop(whole.length)
    }

    /** 数字键盘的一次按键 */
    fun type(text: String, key: String): String {
        val body = text.removePrefix("-")
        val digits = body.count { it.isDigit() }
        return when {
            key == "C" -> "0"
            key == "⌫" -> text.dropLast(1).let { if (it.isEmpty() || it == "-") "0" else it }
            key == "±" -> if (text.startsWith("-")) body else "-$text"
            key == "." -> if ('.' in text) text else "$text."
            digits + key.length > 15 -> text
            body == "0" -> text.dropLast(1) + if (key == "00") "0" else key
            else -> text + key
        }
    }
}
