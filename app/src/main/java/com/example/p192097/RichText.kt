package com.example.p192097

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** 画带分数、根号的一行结果；太长时左右滑 */
@Composable
internal fun RichLine(line: String, size: TextUnit, color: Color, modifier: Modifier = Modifier, scroll: Boolean = true) {
    val m = if (scroll) modifier.horizontalScroll(rememberScrollState()) else modifier
    Box(m) { Parts(Markup.parse(line), size, color) }
}

@Composable
private fun Parts(parts: List<Markup.Part>, size: TextUnit, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        parts.forEach { part ->
            when (part) {
                is Markup.Part.Plain ->
                    Text(mathText(part.text), color = color, fontSize = size, fontFamily = FontFamily.Serif, softWrap = false)

                is Markup.Part.Frac -> Column(
                    Modifier.padding(horizontal = 2.dp).width(IntrinsicSize.Max),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Parts(part.num, size, color)
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(color))
                    Parts(part.den, size, color)
                }

                is Markup.Part.Root -> Box(
                    Modifier
                        .drawBehind {
                            val w = 1.5.dp.toPx()
                            val hook = 12.dp.toPx()
                            val path = Path().apply {
                                moveTo(0f, this@drawBehind.size.height * 0.6f)
                                lineTo(hook * 0.3f, this@drawBehind.size.height * 0.55f)
                                lineTo(hook * 0.6f, this@drawBehind.size.height - w)
                                lineTo(hook, w)
                                lineTo(this@drawBehind.size.width, w)
                            }
                            drawPath(path, color, style = Stroke(w))
                        }
                        .padding(start = 13.dp, top = 3.dp, end = 2.dp)
                ) {
                    Parts(part.body, size, color)
                }
            }
        }
    }
}
