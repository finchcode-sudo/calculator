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
        Category("温度", listOf(u("摄氏度", "1"), u("华氏度", "1"), u("开尔文", "1")), 0, 1),
        // 进制的 factor 是基数
        Category(
            "进制", listOf(u("二进制", "2"), u("四进制", "4"), u("八进制", "8"), u("十进制", "10"), u("十六进制", "16")), 3, 0
        ),
        Category(
            "速度", listOf(
                u("米/秒", "1"), u("千米/时", "10", 36), u("英里/时", "0.44704"), u("节", "1852", 3600),
                u("英尺/秒", "0.3048"), u("马赫", "340.3"), u("光速", "299792458")
            ), 1, 0
        ),
        Category(
            "时间", listOf(
                u("年(365天)", "31536000"), u("周", "604800"), u("天", "86400"), u("小时", "3600"), u("分钟", "60"),
                u("秒", "1"), u("毫秒", "0.001"), u("微秒", "0.000001"), u("纳秒", "0.000000001")
            ), 2, 3
        ),
        Category(
            "数据", listOf(
                u("比特", "0.125"), u("字节", "1"), u("KB", "1024"), u("MB", "1048576"), u("GB", "1073741824"),
                u("TB", "1099511627776"), u("PB", "1125899906842624")
            ), 4, 3
        ),
        Category(
            "压强", listOf(
                u("帕", "1"), u("千帕", "1000"), u("兆帕", "1000000"), u("巴", "100000"), u("标准大气压", "101325"),
                u("毫米汞柱", "133.322387415"), u("psi", "6894.757293168")
            ), 4, 1
        ),
        Category(
            "能量", listOf(
                u("焦耳", "1"), u("千焦", "1000"), u("卡", "4.184"), u("千卡", "4184"), u("瓦时", "3600"),
                u("度(千瓦时)", "3600000"), u("BTU", "1055.05585262"), u("电子伏", "0.0000000000000000001602176634")
            ), 5, 3
        ),
        Category(
            "功率", listOf(
                u("瓦", "1"), u("千瓦", "1000"), u("兆瓦", "1000000"), u("公制马力", "735.49875"),
                u("英制马力", "745.69987158227022"), u("千卡/时", "1.163")
            ), 1, 3
        ),
        Category(
            "力", listOf(
                u("牛", "1"), u("千牛", "1000"), u("千克力", "9.80665"), u("磅力", "4.4482216152605"), u("达因", "0.00001")
            ), 2, 0
        ),
        Category(
            "角度", listOf(
                u("度", "1"), u("弧度", "57.29577951308232087679815"), u("梯度", "0.9"), u("角分", "1", 60),
                u("角秒", "1", 3600), u("圈", "360")
            ), 0, 1
        ),
        Category(
            "频率", listOf(u("Hz", "1"), u("kHz", "1000"), u("MHz", "1000000"), u("GHz", "1000000000"), u("转/分", "1", 60)), 0, 4
        )
    )

    /** 进制里某一进制的基数 */
    fun base(category: Category, unit: Int) = category.units[unit].factor.toInt()

    private const val DIGITS = "0123456789ABCDEF"

    fun isDigitOf(key: String, base: Int) = key.all { DIGITS.indexOf(it) in 0 until base }

    /** 输入框的文字换算到目标单位；进制按整数换 */
    fun result(category: Category, input: String, from: Int, to: Int): String {
        if (category.name == "进制") {
            val n = input.toBigIntegerOrNull(base(category, from)) ?: return "0"
            return n.toString(base(category, to)).uppercase()
        }
        return format(convert(category, input.toBigDecimalOrNull() ?: BigDecimal.ZERO, from, to))
    }

    /** 进制键盘的一次按键；超出当前进制的数字不理会 */
    fun typeDigit(text: String, key: String, base: Int): String = when {
        key == "清空" -> "0"
        key == "⌫" -> text.dropLast(1).ifEmpty { "0" }
        !isDigitOf(key, base) || text.length + key.length > 64 -> text
        text == "0" -> if (key == "00") "0" else key
        else -> text + key
    }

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
