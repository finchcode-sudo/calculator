package com.example.p192097

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

internal val RAIL_WIDTH = 60.dp

internal data class CKey(val label: String, val insert: String? = null, val action: String? = null)

private fun k(s: String) = CKey(s, s)

/** 插入带占位框结构的按键 */
internal val STRUCT_KEYS = mapOf(
    "#logab" to Kind.LOG, "#pow" to Kind.POW, "#root" to Kind.ROOT, "#frac" to Kind.FRAC,
    "#abs" to Kind.ABS, "#ln" to Kind.LN, "#log10" to Kind.LG, "#log2" to Kind.LOG2,
    "#fact" to Kind.FACT, "#fact2" to Kind.FACT2, "#deriv" to Kind.DERIV, "#int" to Kind.INT,
    "#defint" to Kind.DEFINT, "#sum" to Kind.SUM, "#prod" to Kind.PROD, "#lim" to Kind.LIM,
    "#matrix" to Kind.MATRIX,
    "sin" to Kind.SIN, "cos" to Kind.COS, "tan" to Kind.TAN,
    "arcsin" to Kind.ASIN, "arccos" to Kind.ACOS, "arctan" to Kind.ATAN,
    "公倍" to Kind.LCM, "公约" to Kind.GCD, "mod" to Kind.MOD, "#perm" to Kind.PERM, "#comb" to Kind.COMB
)

// 以 # 开头的 label 是带虚线方框的图形按键
private val GRID_ROWS: List<List<CKey?>> = listOf(
    // ---- +−×÷ ----
    listOf(CKey("#logab", "log("), CKey("#pow", "^"), CKey("#root", "√"), CKey("#frac", "/"), k("÷")),
    listOf(k("x"), k("7"), k("8"), k("9"), k("×")),
    listOf(k("y"), k("4"), k("5"), k("6"), k("−")),
    listOf(k("%"), k("1"), k("2"), k("3"), k("+")),
    listOf(k("("), k(")"), k("0"), CKey("·", "."), CKey("=", null, "eval")),
    listOf(k("z"), k("{"), k("}"), k("["), k("]")),
    listOf(CKey("sin", "sin("), CKey("cos", "cos("), CKey("tan", "tan("), CKey("#perm", "A"), CKey("#comb", "C")),
    listOf(CKey("arcsin", "asin("), CKey("arccos", "acos("), CKey("arctan", "atan("), CKey("公倍", "lcm("), CKey("公约", "gcd(")),
    listOf(k("°"), k("′"), k("″"), k("π"), k("e")),
    // ---- f ----
    listOf(k("i"), k("∞"), k("∠"), CKey("#fact", "!"), CKey("#fact2", "!!")),
    listOf(CKey("#abs", "|"), CKey("#log10", "lg("), CKey("#log2", "log2("), CKey("mod", "mod("), CKey("#ln", "ln(")),
    listOf(CKey("#defint", "∫"), CKey("#int", "∫"), CKey("#deriv", "′"), k(">"), CKey("⩾", ">=")),
    listOf(k("<"), CKey("⩽", "<="), k(":"), CKey("#sum", "Σ"), CKey("#prod", "Π")),
    listOf(CKey("#matrix", "["), CKey("•", "·"), CKey("叉积", "×"), k("统计"), CKey("#lim", "lim(")),
    listOf(k("∩"), k("∪"), k(","), k("{"), k("}")),
    // ---- a-z ----
    listOf(k("a"), k("b"), k("c"), k("k"), k("m")),
    listOf(k("n"), k("ρ"), k("θ"), null, null)
)

// ---- f(x) ----  [分子/分母] 表示分数
private val TEMPLATES = listOf(
    "一元一次函数" to listOf("y=kx+b"),
    "反比例函数" to listOf("y=[k/x]"),
    "一元二次函数" to listOf("y=ax²+bx+c", "y=a(x−h)²+k"),
    "指数函数" to listOf("y=aˣ"),
    "对数函数" to listOf("y=logₐx"),
    "圆" to listOf("(x−a)²+(y−b)²=r²", "x²+y²+ax+by+c=0"),
    "椭圆" to listOf("[x²/a²]+[y²/b²]=1", "[(x−k)²/a²]+[(y−h)²/b²]=1"),
    "双曲线" to listOf("[x²/a²]−[y²/b²]=1", "[(x−k)²/a²]−[(y−h)²/b²]=1"),
    "抛物线" to listOf("y²=2px")
)

/** 点模板时实际插入的内容，{} 是可填的系数框 */
private val SLOTTED = mapOf(
    "y=kx+b" to "y={k}x{+b}",
    "y=[k/x]" to "y=[{k}/x]",
    "y=ax²+bx+c" to "y={a}x²{+b}x{+c}",
    "y=a(x−h)²+k" to "y={a}(x{−h})²{+k}",
    "y=aˣ" to "y={a}ˣ",
    "y=logₐx" to "y=logₐx",
    "(x−a)²+(y−b)²=r²" to "(x{−a})²+(y{−b})²={r}²",
    "x²+y²+ax+by+c=0" to "x²+y²{+a}x{+b}y{+c}=0",
    "[x²/a²]+[y²/b²]=1" to "[x²/{a}²]+[y²/{b}²]=1",
    "[(x−k)²/a²]+[(y−h)²/b²]=1" to "[(x{−k})²/{a}²]+[(y{−h})²/{b}²]=1",
    "[x²/a²]−[y²/b²]=1" to "[x²/{a}²]−[y²/{b}²]=1",
    "[(x−k)²/a²]−[(y−h)²/b²]=1" to "[(x{−k})²/{a}²]−[(y{−h})²/{b}²]=1",
    "y²=2px" to "y²=2{p}x"
)

private val SECTION_LABELS = listOf("+−\n×÷", "f", "a-z", "f(x)")
private val SECTION_STARTS = listOf(0, 9, 15, 17)

@Composable
internal fun KeyboardArea(modifier: Modifier = Modifier, onKey: (CKey) -> Unit) {
    val state = rememberScrollState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth().background(BgMain)) {
    val cellW = (maxWidth - RAIL_WIDTH) / 5
    val rowH = cellW * 1.06f
    val tplH = cellW * 0.82f
    // 各分区起点（像素）；按像素取整后累加，和实际布局一致
    val starts = with(LocalDensity.current) {
        val h = rowH.roundToPx()
        SECTION_STARTS.map { it * h }
    }
    val selected by remember(starts) {
        derivedStateOf { starts.indexOfLast { state.value >= it } }
    }
    Row(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            Modifier.width(RAIL_WIDTH).fillMaxHeight().padding(top = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(33.dp)
        ) {
            SECTION_LABELS.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    Modifier
                        .size(39.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (on) Yellow else BgKey)
                        .clickable { scope.launch { state.scrollTo(starts[i]) } },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (on) Color(0xFF15151A) else TextSoft,
                        fontSize = if (i == 0) 15.sp else 18.sp,
                        lineHeight = if (i == 0) 15.sp else 20.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        // 按键总数不多，一次性排好，滑动时不再临时创建
        Column(Modifier.weight(1f).fillMaxHeight().background(BgKey).verticalScroll(state)) {
            GRID_ROWS.forEach { row ->
                Row(Modifier.fillMaxWidth().height(rowH)) {
                    row.forEach { key ->
                        Cell(Modifier.weight(1f).fillMaxHeight(), key?.let { { onKey(it) } }) {
                            if (key != null) KeyFace(key.label)
                        }
                    }
                }
            }
            TEMPLATES.forEach { (name, list) ->
                Row(Modifier.fillMaxWidth().height(tplH * list.size.toFloat())) {
                    Cell(Modifier.weight(2f).fillMaxHeight(), null) {
                        Text(name, color = TextSoft, fontSize = 15.sp)
                    }
                    Column(Modifier.weight(3f)) {
                        list.forEach { t ->
                            Cell(Modifier.fillMaxWidth().height(tplH), { onKey(CKey(SLOTTED.getValue(t), action = "template")) }) { Formula(t) }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun Cell(modifier: Modifier, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    val line = Divider
    Box(
        modifier
            .drawBehind {
                val w = 1.dp.toPx()
                drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), w)
                drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), w)
            }
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun Serif(text: String, color: Color, size: Int = 24) {
    Text(text, color = color, fontSize = size.sp, fontFamily = FontFamily.Serif, maxLines = 1, softWrap = false)
}

/** 虚线占位框 */
@Composable
private fun Slot(w: Dp, h: Dp, color: Color) {
    Box(
        Modifier.size(w, h).drawWithCache {
            val r = CornerRadius(3.dp.toPx())
            val fill = color.copy(alpha = 0.15f)
            val edge = color.copy(alpha = 0.7f)
            val dash = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
            onDrawBehind {
                drawRoundRect(fill, cornerRadius = r)
                drawRoundRect(edge, cornerRadius = r, style = dash)
            }
        }
    )
}

@Composable
private fun Stacked(color: Color, w: Dp, h: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Slot(w, h, color)
        Slot(w, h, color)
    }
}

@Composable
private fun KeyFace(label: String) {
    val y = Yellow
    val c = TextSoft
    val mid = Alignment.CenterVertically
    when (label) {
        "#logab" -> Row(verticalAlignment = mid) {
            Serif("log", y)
            Box(Modifier.offset(y = 9.dp).padding(horizontal = 1.dp)) { Slot(5.dp, 7.dp, y) }
            Slot(12.dp, 18.dp, y)
        }
        "#pow" -> Row {
            Box(Modifier.padding(top = 6.dp)) { Slot(19.dp, 24.dp, y) }
            Spacer(Modifier.width(2.dp))
            Slot(8.dp, 8.dp, y)
        }
        "#root" -> Box(Modifier.size(34.dp, 30.dp)) {
            Box(
                Modifier.size(34.dp, 30.dp).drawBehind {
                    fun x(v: Float) = v.dp.toPx()
                    val w = x(1.8f)
                    listOf(
                        Offset(x(0f), x(19f)) to Offset(x(4f), x(17f)),
                        Offset(x(4f), x(17f)) to Offset(x(9f), x(28f)),
                        Offset(x(9f), x(28f)) to Offset(x(14f), x(3f)),
                        Offset(x(14f), x(3f)) to Offset(x(33f), x(3f))
                    ).forEach { (a, b) -> drawLine(y, a, b, w, StrokeCap.Round) }
                }
            )
            Box(Modifier.offset(x = 4.dp)) { Slot(6.dp, 6.dp, y) }
            Box(Modifier.offset(x = 17.dp, y = 10.dp)) { Slot(15.dp, 19.dp, y) }
        }
        "#frac" -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Slot(15.dp, 15.dp, y)
            Box(Modifier.size(30.dp, 2.dp).background(y))
            Slot(15.dp, 15.dp, y)
        }
        "#perm", "#comb" -> Row(verticalAlignment = mid) {
            Serif(if (label == "#perm") "A" else "C", c, 26)
            Spacer(Modifier.width(2.dp))
            Stacked(c, 7.dp, 8.dp)
        }
        "#fact", "#fact2" -> Row(verticalAlignment = mid) {
            Slot(13.dp, 17.dp, c)
            Serif(if (label == "#fact") "!" else "!!", c)
        }
        "#abs" -> Row(verticalAlignment = mid) {
            Serif("|", c); Slot(13.dp, 17.dp, c); Serif("|", c)
        }
        "#log10", "#log2" -> Row(verticalAlignment = mid) {
            Serif("log", c, 20)
            Box(Modifier.offset(y = 6.dp)) { Serif(label.removePrefix("#log"), c, 11) }
            Spacer(Modifier.width(2.dp))
            Slot(11.dp, 16.dp, c)
        }
        "#ln" -> Row(verticalAlignment = mid) {
            Serif("ln", c); Slot(12.dp, 17.dp, c)
        }
        "#defint" -> Row(verticalAlignment = mid) {
            Serif("∫", c, 28)
            Spacer(Modifier.width(2.dp))
            Stacked(c, 7.dp, 8.dp)
        }
        "#int" -> Row(verticalAlignment = mid) {
            Serif("∫", c, 28); Slot(10.dp, 16.dp, c)
        }
        "#deriv" -> Row {
            Box(Modifier.padding(top = 5.dp)) { Slot(15.dp, 20.dp, c) }
            Serif("′", c)
        }
        "#sum", "#prod" -> Row(verticalAlignment = mid) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Slot(12.dp, 6.dp, c)
                Serif(if (label == "#sum") "Σ" else "Π", c)
                Slot(12.dp, 6.dp, c)
            }
            Spacer(Modifier.width(2.dp))
            Slot(9.dp, 16.dp, c)
        }
        "#matrix" -> Row(verticalAlignment = mid) {
            Serif("[", c, 34); Stacked(c, 13.dp, 13.dp); Serif("]", c, 34)
        }
        "#lim" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Serif("lim", c, 18)
            Row(verticalAlignment = mid) {
                Slot(7.dp, 7.dp, c); Serif("→", c, 11); Slot(7.dp, 7.dp, c)
            }
        }
        else -> {
            val isNum = label.length == 1 && (label[0].isDigit() || label == "·")
            val isOp = label in listOf("÷", "×", "−", "+", "=")
            val yellowKeys = listOf("x", "y", "z", "%", "(", ")", "{", "}", "[", "]")
            val color = when {
                isNum -> TextLight
                isOp || label in yellowKeys -> y
                else -> c
            }
            when {
                isNum -> Text(label, color = color, fontSize = 30.sp)
                isOp -> Text(label, color = color, fontSize = 32.sp)
                label.length > 1 && label[0].code > 0x2E80 -> Text(label, color = color, fontSize = 17.sp)
                else -> Serif(label, color, if (label.length > 5) 17 else if (label.length > 3) 20 else 26)
            }
        }
    }
}

@Composable
private fun Formula(t: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        var last = 0
        Regex("\\[([^/\\]]+)/([^\\]]+)\\]").findAll(t).forEach { m ->
            if (m.range.first > last) Serif(t.substring(last, m.range.first), Yellow, 19)
            val (n, d) = m.destructured
            Column(
                Modifier.padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Serif(n, Yellow, 17)
                Box(Modifier.size((maxOf(n.length, d.length) * 8).dp, 1.dp).background(Yellow))
                Serif(d, Yellow, 17)
            }
            last = m.range.last + 1
        }
        if (last < t.length) Serif(t.substring(last), Yellow, 19)
    }
}
