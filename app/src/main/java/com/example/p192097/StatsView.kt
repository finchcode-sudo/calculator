package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 统计页：输入一组数，实时给出结果 */
@Composable
internal fun StatsView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var text by rememberSaveable { mutableStateOf("") }
    val rows = remember(text) { Stats.of(text) }
    Column(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
            .pointerInput(Unit) { detectTapGestures { } }
            .imePadding()
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp)) {
            Text(
                "←",
                color = TextLight,
                fontSize = 26.sp,
                modifier = Modifier.align(Alignment.CenterStart).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text("统计", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(color = TextLight, fontSize = 20.sp),
                cursorBrush = SolidColor(Yellow),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(BgKey)
                    .heightIn(min = 120.dp)
                    .padding(12.dp),
                decorationBox = { field ->
                    Box {
                        if (text.isEmpty()) Text("输入数字，用空格、逗号或换行分隔", color = TextGray, fontSize = 16.sp)
                        field()
                    }
                }
            )
            SelectionContainer {
                Column(Modifier.padding(top = 12.dp)) {
                    rows.forEach { (name, value) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(name, color = TextGray, fontSize = 17.sp)
                            Text(value, color = TextLight, fontSize = 19.sp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
    }
}
