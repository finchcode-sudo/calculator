package com.example.p192097

import androidx.activity.compose.BackHandler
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

private val LESSONS = listOf(
    "基本操作" to listOf(
        "算式边输边出结果，按 = 把结果填回算式",
        "点算式里任意位置移动光标，也可以用 ◁ ▷",
        "垃圾桶清空，⌫ 删一个，↵ 换行",
        "结果右边的按钮复制结果",
        "左侧四个标签切换键盘：运算、f（函数）、a-z、f(x)（模板）"
    ),
    "分数、乘方、开方、对数" to listOf(
        "按带虚线框的键，点框或用 ▷ 在框之间移动",
        "开方左上小框不填就是平方根",
        "对数下面小框是底数"
    ),
    "解方程" to listOf(
        "输入带 x 的式子后按 = 打出等号，再点“求解方程”",
        "例：x²−3x+2=0 → x₁=1，x₂=2",
        "方程组：先按 ↵ 出现大括号，每行写一个方程"
    ),
    "函数模板与图像" to listOf(
        "f(x) 页点一个模板，在框里填系数；b 为负先打 −",
        "框不填直接求解，会按字母给出公式",
        "含 x、y 的单个方程可以点“绘制图像”，单指拖动、双指缩放"
    ),
    "微积分" to listOf(
        "f 页：∫ 定积分和不定积分、□′ 求导、lim 极限、Σ 求和、Π 连乘",
        "求和、连乘的下框写 n=1，上框写终点",
        "定积分点“定积分”看图像上的阴影区域"
    ),
    "矩阵与向量" to listOf(
        "f 页按矩阵键，用 +行 −行 +列 −列 调大小",
        "可以加、减、乘；套绝对值是行列式；^−1 求逆",
        "相乘要求左边的列数 = 右边的行数",
        "两个向量之间：× 是叉积，• 是点积"
    ),
    "复数与极坐标" to listOf(
        "i 是虚数单位",
        "5∠30 表示模 5、角度 30°，直接换成 a+bi"
    ),
    "排列组合与其他" to listOf(
        "A、C 键是排列、组合，下框总数、上框选几个",
        "mod(7,3)=1 取余数；公倍、公约求最小公倍数、最大公约数",
        "! 阶乘，!! 双阶乘",
        "sin、cos、tan 默认按弧度，角度请加 °"
    ),
    "单位转换" to listOf(
        "侧边栏点“单位转换”，顶部标签左右滑动，含进制、速度、时间、数据等",
        "点单位名称换单位，中间按钮左右对调"
    ),
    "历史记录" to listOf(
        "按 =、清空、求解、画图时自动记下",
        "点右上角时钟查看；铅笔图标把算式放回来继续改"
    ),
    "统计" to listOf(
        "f 页按“统计”，用键盘输一个数按“添加”，点数据可删除",
        "自动给出平均数、中位数、众数、方差、标准差等"
    )
)

/** 使用教程 */
@Composable
internal fun TutorialView(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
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
            LESSONS.forEach { (title, lines) ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgKey)
                        .padding(14.dp)
                ) {
                    Text(title, color = Yellow, fontSize = 18.sp)
                    lines.forEach {
                        Text("· $it", color = TextLight, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}
