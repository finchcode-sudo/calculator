package com.example.p192097

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Lesson(
    val icon: String,
    val title: String,
    val summary: String,
    val tips: List<String>,
    val examples: List<Pair<String, String>> = emptyList()
)

private val LESSONS = listOf(
    Lesson("＋", "快速上手", "输入、移动、复制", listOf(
        "边输边出结果，按 = 把结果填回算式",
        "点算式任意位置移动光标，或用 ◁ ▷",
        "垃圾桶清空，⌫ 删除，↵ 换行",
        "左侧标签切换键盘：运算、f、a-z、f(x)"
    )),
    Lesson("xⁿ", "分数与乘方", "虚线框里填数", listOf(
        "点框或按 ▷ 在框之间移动",
        "开方左上小框留空就是平方根",
        "对数下方小框是底数"
    )),
    Lesson("=", "方程与不等式", "一键求解", listOf(
        "带 x 的式子按 = 打出等号，再点“求解方程”",
        "按 ↵ 出现大括号，每行一个，组成方程组或不等式组",
        "没有精确解时给出近似值"
    ), listOf("x²−3x+2=0" to "x₁=1，x₂=2")),
    Lesson("ƒ", "函数与图像", "模板加绘图", listOf(
        "f(x) 页选模板，框里填系数；b 为负先打 −",
        "框不填直接求解，按字母给出公式",
        "含 x、y 的方程可“绘制图像”，单指拖动、双指缩放"
    )),
    Lesson("∫", "微积分", "积分、导数、极限", listOf(
        "f 页：∫ 积分、□′ 求导、lim 极限、Σ 求和、Π 连乘",
        "Σ、Π 下框写 n=1，上框写终点",
        "点“定积分”查看阴影面积",
        "求导后点“计算步骤”看过程"
    )),
    Lesson("▦", "矩阵与向量", "运算带步骤", listOf(
        "f 页按矩阵键，用 +行 −行 +列 −列 调大小",
        "绝对值是行列式，^−1 求逆",
        "向量之间 × 是叉积，• 是点积",
        "点“计算步骤”看过程"
    )),
    Lesson("i", "复数与极坐标", "a+bi 与 r∠θ", listOf(
        "i 是虚数单位",
        "r∠θ 按角度换算成 a+bi"
    ), listOf("5∠30" to "5√3/2 + 5i/2")),
    Lesson("C", "排列组合与数论", "A、C、mod、阶乘", listOf(
        "A、C 下框填总数，上框填选几个",
        "公倍、公约求最小公倍数、最大公约数",
        "三角函数默认弧度，角度请加 °"
    ), listOf("A（下9 上7）" to "181440", "C（下5 上2）" to "10", "mod(7,3)" to "1", "5!" to "120")),
    Lesson("∪", "集合", "交集与并集", listOf(
        "f 页最后一行有 ∩ ∪ 和逗号",
        "支持列举集合和区间，无穷用 ∞"
    ), listOf("{1,2,3}∩{2,3,4}" to "{2, 3}", "[1,5]∪(3,8)" to "[1, 8)")),
    Lesson("⇄", "单位转换", "进制、速度、时间等", listOf(
        "侧边栏进入，点分类图标",
        "点单位名换单位，中间按钮对调"
    )),
    Lesson("◷", "历史记录", "随时找回", listOf(
        "按 =、清空、求解、画图时自动保存",
        "点右上角时钟查看，铅笔图标放回继续编辑"
    )),
    Lesson("σ", "统计", "均值、方差一次算完", listOf(
        "f 页按“统计”，输数后按“添加”，点数据可删除",
        "自动给出平均数、中位数、众数、方差、标准差"
    ))
)

/** 使用教程：点卡片展开 */
@Composable
internal fun TutorialView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var open by rememberSaveable { mutableStateOf(0) }
    Column(
        Modifier
            .fillMaxSize()
            .background(BgMain)
            // 挡住下面界面的点击
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp)) {
            Text(
                "←",
                color = TextLight,
                fontSize = 26.sp,
                modifier = Modifier.align(Alignment.CenterStart).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text("教程", color = TextLight, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF277AF7), Color(0xFF5B9DFF))))
                    .padding(20.dp)
            ) {
                Text("玩转计算器", color = Color(0xFFFFFFFF), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${LESSONS.size} 节内容，从四则运算到微积分", color = Color(0xCCFFFFFF), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
            LESSONS.forEachIndexed { i, lesson ->
                LessonCard(lesson, expanded = open == i) { open = if (open == i) -1 else i }
            }
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson, expanded: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(BgKey)
            .clickable(onClick = onClick)
            .animateContentSize()
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Yellow.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(lesson.icon, color = Yellow, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(lesson.title, color = TextLight, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(lesson.summary, color = TextGray, fontSize = 13.sp)
            }
            Text(if (expanded) "−" else "+", color = TextGray, fontSize = 22.sp)
        }
        if (expanded) {
            lesson.tips.forEach {
                Row(Modifier.padding(top = 12.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(Yellow))
                    Text(it, color = TextSoft, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
            lesson.examples.forEach { (input, output) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgMain)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(input, color = TextLight, fontSize = 15.sp, fontFamily = FontFamily.Serif)
                    Text("= $output", color = Yellow, fontSize = 15.sp, fontFamily = FontFamily.Serif)
                }
            }
        }
    }
}
