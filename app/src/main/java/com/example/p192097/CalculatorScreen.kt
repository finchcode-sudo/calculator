package com.example.p192097

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.compose.BackHandler
import android.app.Activity   // ✅ 加上
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------- 颜色（支持白天/夜间两套主题） ----------------
internal object UiTheme {
    var isLight by mutableStateOf(false)
}

internal val Yellow = Color(0xFF277AF7)

internal val BgMain: Color get() = if (UiTheme.isLight) Color(0xFFF7F7F7) else Color(0xFF000000)
internal val BgKey: Color get() = if (UiTheme.isLight) Color(0xFFFFFFFF) else Color(0xFF1E1E1E)
internal val Divider: Color get() = if (UiTheme.isLight) Color(0xFFE8E8E8) else Color(0xFF2D2D2D)
internal val TextGray: Color get() = if (UiTheme.isLight) Color(0xFF999999) else Color(0xFF8A8A8A)
internal val TextLight: Color get() = if (UiTheme.isLight) Color(0xFF000000) else Color(0xFFF2F2F2)
internal val TextSoft: Color get() = if (UiTheme.isLight) Color(0xFF333333) else Color(0xFFD8D8D8)
private val DrawerBg: Color get() = if (UiTheme.isLight) Color(0xFFFFFFFF) else Color(0xFF1E1E1E)

private val NAV_ITEMS = listOf(
    "计算" to "calc", "教程" to "book", "单位转换" to "convert",
    "日期计算" to "date", "算法管理" to "algo", "自定义函数管理" to "f", "设置" to "settings", "关于" to "about"
)

// ================= 主界面 =================

@Composable
fun CalculatorScreen() {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val editor = remember { Editor() }
    val store = remember { context.getSharedPreferences("history", android.content.Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf(History.decode(store.getString("entries", "") ?: "")) }
    var showHistory by remember { mutableStateOf(false) }
    fun saveHistory(list: List<Entry>) {
        history = list
        store.edit().putString("entries", History.encode(list)).apply()
    }
    fun record(answer: String) {
        if (editor.isEmpty()) return
        val clean = if (answer == BUSY) "" else answer
        saveHistory(History.add(history, editor.save(), clean, System.currentTimeMillis()))
    }
    var version by remember { mutableStateOf(0) }
    var vibrateOn by remember { mutableStateOf(true) }
    var showCopyTip by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf("") }
    var solution by remember { mutableStateOf(emptyList<String>()) }
    var steps by remember { mutableStateOf(emptyList<String>()) }
    var stats by remember { mutableStateOf(false) }
    var tutorial by remember { mutableStateOf(false) }
    var units by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var region by remember { mutableStateOf(emptyList<Inequality>()) }
    var games by remember { mutableStateOf(false) }
    var keyboardHidden by rememberSaveable { mutableStateOf(false) }
    var graph by remember { mutableStateOf<Pair<String, String>?>(null) }
    var area by remember { mutableStateOf<Triple<String, Pair<Double, Double>, String>?>(null) } // 被积式、区间、标题

   // 侧滑/返回 双击退出：2 秒内连续滑两次才退出应用
    val activity = context as? Activity   // ✅ 改成这个
    var lastBackTime by remember { mutableStateOf(0L) }
    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackTime > 2000) {
            lastBackTime = now
            Toast.makeText(context, "再滑一次退出应用", Toast.LENGTH_SHORT).show()
        } else {
            activity?.finish()
        }
    }
    // 菜单开着时，返回键先收起菜单
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    LaunchedEffect(Unit) { Cas.warmUp(context) }
    LaunchedEffect(version) {
        val text = editor.plainText()
        if (Sets.handles(text)) {
            result = withContext(Dispatchers.Default) { Sets.evaluate(text) ?: "" }
            return@LaunchedEffect
        }
        val expr = editor.expression()
        var r = withContext(Dispatchers.Default) { resultOf(expr) }
        result = r
        // 算不了的微积分、代数式交给 SymPy
        if (r.isEmpty() && editor.sides() == null && SymPy.needed(editor.root)) {
            val py = SymPy.expression(editor) ?: return@LaunchedEffect
            delay(400)
            result = BUSY
            r = Cas.run(context, py)
            // 化简后和原式一样就不重复显示
            result = if (r == editor.plainText()) "" else r
        }
    }
    fun solveEquation() {
        val system = editor.isSystem()
        val all = if (system) SymPy.system(editor) else SymPy.sides(editor)?.toList()
        if (all == null) {
            Toast.makeText(context, "请先填写系数", Toast.LENGTH_SHORT).show()
            return
        }
        solution = listOf(BUSY)
        val asked = version
        scope.launch {
            val answer = if (system) Cas.solveSystem(context, all) else Cas.solve(context, all[0], all[1])
            // 期间改过算式就丢弃
            if (asked == version) {
                solution = answer.split("\n")
                record(answer)
            }
        }
    }
    fun solveInequality() {
        val parts = SymPy.inequalities(editor)
        if (parts == null) {
            Toast.makeText(context, "请先填写系数", Toast.LENGTH_SHORT).show()
            return
        }
        solution = listOf(BUSY)
        val asked = version
        scope.launch {
            val answer = Cas.solveInequalities(context, parts)
            if (asked == version) {
                solution = answer.split("\n")
                record(answer)
            }
        }
    }
    fun withSides(block: (Pair<String, String>) -> Unit) {
        var sides = editor.sides() ?: return
        if ('?' in sides.first || '?' in sides.second) {
            sides = editor.sides(fill = true) ?: return
            if ('?' !in sides.first && '?' !in sides.second) {
                Toast.makeText(context, "没填的系数按默认值画", Toast.LENGTH_SHORT).show()
            }
        }
        if ('?' in sides.first || '?' in sides.second) {
            Toast.makeText(context, "请先填写系数", Toast.LENGTH_SHORT).show()
        } else {
            record("")
            block(sides)
        }
    }
    fun showArea() {
        val (lower, upper, body, text) = editor.definite() ?: return
        fun bound(code: String) = try {
            Evaluator.evaluate(code)?.let { Evaluator.toDouble(it) }
        } catch (e: Evaluator.TooBig) {
            null
        } catch (e: Evaluator.Undefined) {
            null
        }
        val a = bound(lower)
        val b = bound(upper)
        if (a == null || b == null || Evaluator.compile(body) == null) {
            Toast.makeText(context, "请填好上下限和关于 x 的被积式", Toast.LENGTH_SHORT).show()
        } else {
            record(result)
            area = Triple(body, a to b, "y=$text")
        }
    }
    fun showSteps() {
        val expr = SymPy.expression(editor) ?: return
        steps = listOf(BUSY)
        val asked = version
        scope.launch {
            val answer = Cas.steps(context, expr)
            if (asked == version) steps = answer.split("\n")
        }
    }
    LaunchedEffect(showCopyTip) {
        if (showCopyTip) { delay(1800); showCopyTip = false }
    }

    fun vibrate() {
        if (vibrateOn) vibrateDevice(context)
    }

    fun edit(block: Editor.() -> Unit) {
        vibrate()
        editor.block()
        solution = emptyList()
        steps = emptyList()
        version++
    }

    fun onKey(k: CKey) {
        val kind = STRUCT_KEYS[k.label]
        when {
            k.label == "统计" -> {
                vibrate()
                stats = true
            }
            k.action == "eval" -> edit {
                // 结果太长时只在下方显示，不回填到算式里
                val r = resultOf(expression())
                val answer = r.ifEmpty { result }
                if (answer.isNotEmpty() && answer != BUSY && !answer.startsWith(UNDEFINED)) record(answer)
                if (r.isEmpty()) {
                    insertEquals()
                } else if (r.length <= 30 && r != TOO_BIG && !r.startsWith(UNDEFINED)) {
                    clear()
                    r.replace(", ", "").forEach { insertAtom(it.toString()) }
                }
            }
            k.action == "template" -> edit {
                applyTemplate(k.label)
            }
            kind != null -> edit { insertStruct(kind) }
            k.insert != null -> edit { insertKey(k.insert) }
        }
    }

    fun toggleTheme() {
        vibrate()
        UiTheme.isLight = !UiTheme.isLight
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(0.62f),
                drawerContainerColor = DrawerBg,
                drawerShape = RoundedCornerShape(0.dp)
            ) {
                DrawerContent { title ->
                    scope.launch { drawerState.close() }
                    if (title == "教程") {
                        tutorial = true
                    } else if (title == "单位转换") {
                        units = true
                    } else if (title == "关于") {
                        about = true
                    } else if (title != "计算") {
                        Toast.makeText(context, "「$title」功能开发中", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    ) {
        Box(
            Modifier
                .fillMaxSize()
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().background(BgMain)) {
            // 键盘高度按按键宽度推算：露出约 5 行
            val keyboardHeight = minOf((maxWidth - RAIL_WIDTH) / 5 * 1.06f * 5.14f, maxHeight * 0.56f)
            Column(Modifier.fillMaxSize()) {
                TopBar(
                    onMenu = { scope.launch { drawerState.open() } },
                    vibrateOn = vibrateOn,
                    onToggleVibrate = { vibrateOn = !vibrateOn },
                    onToggleTheme = { toggleTheme() },
                    onHistory = { vibrate(); showHistory = true },
                    onMath = { vibrate(); games = true }
                )
                DisplayArea(
                    modifier = Modifier.weight(1f),
                    editor = editor,
                    version = version,
                    onTap = { seq, i -> editor.moveTo(seq, i); version++ },
                    result = result,
                    showCopyTip = showCopyTip,
                    onCopy = {
                        val text = if (result.isNotEmpty() && result != TOO_BIG && result != BUSY) Markup.plain(result).replace(", ", "").trim()
                        else editor.plainText()
                        if (text.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(text))
                            copied = text
                            showCopyTip = true
                        }
                    },
                    copied = copied,
                    solution = solution,
                    steps = steps,
                    hasSteps = remember(version) { SymPy.expression(editor)?.let { "Matrix(" in it || "D(" in it } == true },
                    onSteps = { showSteps() },
                    onGraph = { withSides { graph = it } },
                    onRegion = { region = editor.inequalities().orEmpty() },
                    onSolveRegion = { solveInequality() },
                    onSolve = { solveEquation() },
                    onArea = { showArea() }
                )
                // 光标在矩阵里时显示行列增减
                if (version >= 0 && editor.currentMatrix() != null) {
                    Row(
                        Modifier.fillMaxWidth().background(BgMain).padding(start = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Pill("+行", Yellow) { edit { resizeMatrix(1, 0) } }
                        Pill("−行", Yellow) { edit { resizeMatrix(-1, 0) } }
                        Pill("+列", Yellow) { edit { resizeMatrix(0, 1) } }
                        Pill("−列", Yellow) { edit { resizeMatrix(0, -1) } }
                    }
                }
                BottomBar(
                    onClear = { record(result); edit { clear() } },
                    onEnter = { edit { newLine() } },
                    onLeft = { edit { move(-1) } },
                    onRight = { edit { move(1) } },
                    onBack = { edit { backspace() } },
                    keyboardHidden = keyboardHidden,
                    onToggleKeyboard = { keyboardHidden = !keyboardHidden }
                )
                KeyboardArea(
                    // 收起时高度归零而不是移除，键盘停在哪一页不丢
                    modifier = Modifier.height(if (keyboardHidden) 0.dp else keyboardHeight).clipToBounds(),
                    onKey = { onKey(it) }
                )
            }
            }
            if (showHistory) {
                HistoryView(
                    entries = history,
                    onPick = { entry, action ->
                        showHistory = false
                        edit { load(entry.formula) }
                        when (action) {
                            HistoryAction.GRAPH -> withSides { graph = it }
                            HistoryAction.SOLVE -> solveEquation()
                            HistoryAction.EDIT -> {}
                        }
                    },
                    onClear = { saveHistory(emptyList()) },
                    onClose = { showHistory = false }
                )
            }
            if (stats) StatsView { stats = false }
            if (tutorial) TutorialView { tutorial = false }
            if (units) UnitView { units = false }
            if (about) AboutView { about = false }
            if (games) GamesView { games = false }
            graph?.let { (l, r) -> GraphView(l, r, editor.plainText()) { graph = null } }
            if (region.isNotEmpty()) {
                GraphView("y", "0", editor.plainText().replace("\n", "，"), region = region) { region = emptyList() }
            }
            area?.let { (body, range, title) -> GraphView("y", body, title, range) { area = null } }
            // 抽屉打开时：点击空白区域（抽屉外）关闭抽屉
            if (drawerState.isOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                scope.launch { drawerState.close() }
                            }
                        }
                )
            }
        }
    }
}

// ================= 顶部工具栏 =================

@Composable
private fun TopBar(
    onMenu: () -> Unit,
    vibrateOn: Boolean,
    onToggleVibrate: () -> Unit,
    onToggleTheme: () -> Unit,
    onHistory: () -> Unit,
    onMath: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(BgMain),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(11.dp))
        IconButton(onClick = onMenu) { TopIcon("menu", TextLight) }
        Spacer(Modifier.width(12.dp))
        Text("计算", color = TextLight, fontSize = 20.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onToggleTheme) { TopIcon(if (UiTheme.isLight) "moon" else "bright", TextLight) }
        Spacer(Modifier.width(9.dp))
        IconButton(onClick = onToggleVibrate) { TopIcon("vibrate", TextLight, dimmed = !vibrateOn) }
        Spacer(Modifier.width(7.dp))
        IconButton(onClick = onHistory) { TopIcon("history", TextLight) }
        Spacer(Modifier.width(3.dp))
        IconButton(onClick = onMath) {
            Box(
                Modifier.size(20.dp).border(1.6.dp, TextLight, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "数", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
            }
        }
        Spacer(Modifier.width(6.dp))
    }
}

// ================= 显示区 =================

@Composable
private fun DisplayArea(
    modifier: Modifier = Modifier,
    editor: Editor,
    version: Int,
    onTap: (Seq, Int) -> Unit,
    result: String,
    showCopyTip: Boolean,
    onCopy: () -> Unit,
    copied: String,
    solution: List<String>,
    steps: List<String>,
    hasSteps: Boolean,
    onSteps: () -> Unit,
    onGraph: () -> Unit,
    onRegion: () -> Unit,
    onSolveRegion: () -> Unit,
    onSolve: () -> Unit,
    onArea: () -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(BgMain)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
        ) {
            // 按换行切成多行：每行是 [起, 止) 下标
            val items = editor.root.items
            val breaks = items.indices.filter { (items[it] as? Atom)?.show == "\n" }
            val lines = (listOf(-1) + breaks).zip(breaks + items.size).map { (a, b) -> a + 1 to b }
            var linesHeight by remember { mutableStateOf(0) }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth()) {
                    if (lines.size > 1) {
                        val h = with(LocalDensity.current) { linesHeight.toDp() }
                        Canvas(Modifier.width(20.dp).height(h)) { drawBrace(TextLight) }
                        Spacer(Modifier.width(4.dp))
                    }
                    Column(Modifier.weight(1f).onSizeChanged { linesHeight = it.height }) {
                        lines.forEach { (from, to) -> MathLine(editor, from, to, version, onTap = onTap) }
                    }
                }
                if (editor.sides() != null || editor.isSystem()) {
                    Row(
                        Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!editor.isSystem()) Pill("绘制图像", Color(0xFF26D07C), onGraph)
                        Pill("求解方程", Color(0xFFFF6BF0), onSolve)
                    }
                    solution.forEach {
                        RichLine(it, 20.sp, TextSoft, Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
                if (editor.inequalities() != null) {
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("绘制图像", Color(0xFF26D07C), onRegion)
                        Pill("求解不等式", Color(0xFFFF6BF0), onSolveRegion)
                    }
                    solution.forEach {
                        RichLine(it, 20.sp, TextSoft, Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
                if (editor.definite() != null) {
                    Box(Modifier.padding(top = 14.dp)) { Pill("定积分", Color(0xFF26D07C), onArea) }
                }
                if (result.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                        if ('/' in result || '⟦' in result) {
                            // 分数、根号按课本写法画
                            Column(Modifier.weight(1f)) {
                                result.split("\n").forEachIndexed { i, line ->
                                    val shown = Markup.fraction(line)
                                    RichLine(if (i == 0) "=$shown" else shown, 28.sp, TextSoft)
                                }
                            }
                        } else {
                            Text(
                                mathText(if (result.startsWith(UNDEFINED)) result else "=$result"),
                                color = TextSoft,
                                fontSize = 28.sp,
                                lineHeight = 33.sp,
                                fontFamily = FontFamily.Serif,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IconButton(onClick = onCopy) { TopIcon("copy", Yellow) }
                    }
                }
                if (hasSteps && result.isNotEmpty()) {
                    Box(Modifier.padding(top = 14.dp)) { Pill("计算步骤", Color(0xFF26D07C), onSteps) }
                    // 整块一起左右滑
                    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        steps.forEach {
                            RichLine(it, 18.sp, TextSoft, Modifier.padding(top = 8.dp), scroll = false)
                        }
                    }
                }
            }
        }
        if (!editor.isEmpty() && result.isEmpty()) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = (-10).dp)
                    .padding(end = 4.dp)
            ) {
                TopIcon("copy", Yellow)
            }
        }
        if (showCopyTip && !editor.isEmpty()) {
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 34.dp, end = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("已复制", color = Color(0xFF999999), fontSize = 11.sp)
                Text(
                    copied,
                    color = Color(0xFF222222),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text,
        color = color,
        fontSize = 17.sp,
        modifier = Modifier
            .border(1.dp, color, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

// ================= 底部操作栏 =================

@Composable
private fun BottomBar(
    onClear: () -> Unit,
    onEnter: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onBack: () -> Unit,
    keyboardHidden: Boolean,
    onToggleKeyboard: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(55.dp).background(BgKey),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            "trash" to onClear, "enter" to onEnter, "left" to onLeft,
            "right" to onRight, "backspace" to onBack
        ).forEach { (icon, action) ->
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable { action() },
                contentAlignment = Alignment.Center
            ) {
                TopIcon(icon, TextLight, size = 26.dp)
            }
        }
        // 收起 / 展开键盘
        Box(Modifier.weight(1f).fillMaxHeight().clickable { onToggleKeyboard() }, contentAlignment = Alignment.Center) {
            val ink = TextLight
            Canvas(Modifier.size(26.dp)) {
                val w = 2.dp.toPx()
                val edge = if (keyboardHidden) 0.62f else 0.38f
                val tip = Offset(size.width / 2, size.height * (1f - edge))
                drawLine(ink, Offset(size.width * 0.2f, size.height * edge), tip, w, StrokeCap.Round)
                drawLine(ink, tip, Offset(size.width * 0.8f, size.height * edge), w, StrokeCap.Round)
            }
        }
    }
}

// ================= 抽屉 =================

@Composable
private fun DrawerContent(onSelect: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DrawerBg)
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 22.dp, bottom = 18.dp)
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF242424)),
                contentAlignment = Alignment.Center
            ) {
                AppLogoGlyph()
            }
            Row(
                Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LogoTag("π", Color(0xFF2E7D32))
                LogoTag("sin", Color(0xFF2E7D32))
                LogoTag("f(x)", Color(0xFF2E7D32))
                LogoTag("%", Yellow)
            }
        }
        NAV_ITEMS.forEach { (title, icon) ->
            NavItem(title, icon, selected = title == "计算") { onSelect(title) }
        }
    }
}

@Composable
private fun AppLogoGlyph() {
    Canvas(Modifier.size(34.dp)) {
        val s = size.minDimension
        val w = 2.6.dp.toPx()
        val st = Stroke(width = w, cap = StrokeCap.Round)
        // π 顶部横杠
        drawRoundRect(Color.White, Offset(s * 0.20f, s * 0.24f), Size(s * 0.60f, s * 0.11f), CornerRadius(s * 0.055f))
        // π 左腿
        drawRoundRect(Color.White, Offset(s * 0.28f, s * 0.30f), Size(s * 0.12f, s * 0.44f), CornerRadius(s * 0.06f))
        // π 右腿：直腿 + 向内弯的尾巴
        drawLine(Color.White, Offset(s * 0.60f, s * 0.30f), Offset(s * 0.60f, s * 0.58f), w, StrokeCap.Round)
        drawArc(Color.White, startAngle = 90f, sweepAngle = -100f, useCenter = false,
            topLeft = Offset(s * 0.52f, s * 0.50f), size = Size(s * 0.22f, s * 0.22f), style = st)
        // 尾端黄色圆点
        drawCircle(Color(0xFFFFC107), s * 0.09f, Offset(s * 0.735f, s * 0.72f))
    }
}

@Composable
private fun LogoTag(t: String, bg: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(t, color = Color.White, fontSize = 11.sp)
    }
}

@Composable
private fun NavItem(title: String, iconType: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(if (selected) Color(0x33277AF7) else Color.Transparent)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(26.dp)
                .background(if (selected) Yellow else Color.Transparent)
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
            when (iconType) {
                "calc" -> NavCanvasIcon("calc", if (selected) Yellow else Color(0xFFCCCCCC))
                "about" -> Text("ⓘ", color = if (selected) Yellow else Color(0xFFCCCCCC), fontSize = 20.sp)
                "f" -> Text("f×", color = if (selected) Yellow else Color(0xFFCCCCCC), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                else -> NavCanvasIcon(iconType, if (selected) Yellow else Color(0xFFCCCCCC))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(title, color = if (selected) Yellow else TextLight, fontSize = 15.sp)
    }
}

// ================= 花括号（多行方程组用，Canvas 单独绘制，随行数自动变高） =================

// ================= 花括号（多行方程组用，Canvas 单独绘制，随行数自动变高） =================
// 宽度固定，只有高度会变，避免用字号缩放导致的"越来越胖/变形/顶点跑位"问题。

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBrace(color: Color) {
    val w = size.width
    val h = size.height
    val tipX = -w * 0.55f
    val topCurveEndY = h * 0.12f
    val bottomCurveStartY = h - h * 0.12f
    val path = Path().apply {
        moveTo(w * 0.9f, 0f)
        cubicTo(w * 0.05f, 0f, w * 0.15f, topCurveEndY * 0.3f, w * 0.15f, topCurveEndY)
        lineTo(w * 0.15f, h * 0.42f - 8f)
        cubicTo(w * 0.15f, h * 0.46f, tipX, h * 0.47f, tipX, h * 0.5f)
        cubicTo(tipX, h * 0.53f, w * 0.15f, h * 0.54f, w * 0.15f, h * 0.58f + 8f)
        lineTo(w * 0.15f, bottomCurveStartY)
        cubicTo(w * 0.15f, h - topCurveEndY * 0.3f, w * 0.05f, h, w * 0.9f, h)
    }
    drawPath(
        path,
        color = color,
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    )
}

// ================= 线框图标（Canvas） =================

@Composable
private fun TopIcon(type: String, tint: Color, dimmed: Boolean = false, size: Dp = 24.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val c = if (dimmed) tint.copy(alpha = 0.35f) else tint
        val w = 1.9.dp.toPx()
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(c, Offset(s * x1, s * y1), Offset(s * x2, s * y2), w, StrokeCap.Round)
        fun shape(vararg p: Float, close: Boolean = true) {
            val path = Path()
            path.moveTo(s * p[0], s * p[1])
            for (i in 2 until p.size step 2) path.lineTo(s * p[i], s * p[i + 1])
            if (close) path.close()
            drawPath(path, c, style = st)
        }
        fun box(x: Float, y: Float, bw: Float, bh: Float, r: Float) =
            drawRoundRect(c, Offset(s * x, s * y), Size(s * bw, s * bh), CornerRadius(s * r), style = st)
        when (type) {
            "menu" -> {
                line(0.1f, 0.2f, 0.9f, 0.2f)
                line(0.1f, 0.5f, 0.66f, 0.5f)
                line(0.1f, 0.8f, 0.9f, 0.8f)
            }
            "bright" -> {
                drawCircle(c, s * 0.23f, style = st)
                for (i in 0 until 8) {
                    val a = (i * PI / 4).toFloat()
                    line(0.5f + cos(a) * 0.39f, 0.5f + sin(a) * 0.39f, 0.5f + cos(a) * 0.47f, 0.5f + sin(a) * 0.47f)
                }
            }
            "moon" -> {
                val r = s * 0.36f
                val outer = Path().apply { addOval(Rect(Offset(s / 2 - r, s / 2 - r), Size(r * 2, r * 2))) }
                val inner = Path().apply { addOval(Rect(Offset(s / 2 - r * 0.25f, s / 2 - r), Size(r * 2, r * 2))) }
                drawPath(Path().apply { op(outer, inner, PathOperation.Difference) }, c, style = st)
            }
            "vibrate" -> {
                rotate(30f) { box(0.31f, 0.14f, 0.38f, 0.72f, 0.09f) }
                shape(0.2f, 0.16f, 0.1f, 0.26f, 0.14f, 0.4f, 0.05f, 0.52f, close = false)
                shape(0.95f, 0.48f, 0.86f, 0.6f, 0.9f, 0.74f, 0.8f, 0.84f, close = false)
            }
            "history" -> {
                drawCircle(c, s * 0.45f, style = st)
                shape(0.5f, 0.24f, 0.5f, 0.52f, 0.7f, 0.52f, close = false)
            }
            "trash" -> {
                line(0.06f, 0.24f, 0.94f, 0.24f)
                shape(0.34f, 0.22f, 0.36f, 0.07f, 0.64f, 0.07f, 0.66f, 0.22f, close = false)
                shape(0.16f, 0.26f, 0.2f, 0.93f, 0.8f, 0.93f, 0.84f, 0.26f, close = false)
                line(0.36f, 0.46f, 0.38f, 0.73f)
                line(0.5f, 0.46f, 0.5f, 0.73f)
                line(0.64f, 0.46f, 0.62f, 0.73f)
            }
            "enter" -> {
                shape(0.88f, 0.1f, 0.88f, 0.55f, 0.8f, 0.66f, 0.12f, 0.66f, close = false)
                shape(0.35f, 0.43f, 0.12f, 0.66f, 0.35f, 0.89f, close = false)
            }
            "left" -> shape(0.18f, 0.5f, 0.72f, 0.12f, 0.72f, 0.88f)
            "right" -> shape(0.82f, 0.5f, 0.28f, 0.12f, 0.28f, 0.88f)
            "backspace" -> {
                shape(-0.05f, 0.5f, 0.27f, 0.16f, 1.05f, 0.16f, 1.05f, 0.84f, 0.27f, 0.84f)
                line(0.48f, 0.36f, 0.76f, 0.64f)
                line(0.76f, 0.36f, 0.48f, 0.64f)
            }
            "copy" -> {
                box(0.33f, 0.16f, 0.55f, 0.55f, 0.08f)
                box(0.16f, 0.33f, 0.55f, 0.55f, 0.08f)
                line(0.33f, 0.605f, 0.54f, 0.605f)
                line(0.435f, 0.5f, 0.435f, 0.71f)
            }
        }
    }
}

@Composable
private fun NavCanvasIcon(type: String, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val s = size.minDimension
        val w = 1.6.dp.toPx()
        val st = Stroke(width = w, cap = StrokeCap.Round)
        when (type) {
            "calc" -> {
                // App 图标风格的 π 符号
                drawRoundRect(color, Offset(s * 0.20f, s * 0.24f), Size(s * 0.60f, s * 0.12f), CornerRadius(s * 0.06f))
                drawRoundRect(color, Offset(s * 0.28f, s * 0.30f), Size(s * 0.13f, s * 0.44f), CornerRadius(s * 0.06f))
                drawLine(color, Offset(s * 0.60f, s * 0.30f), Offset(s * 0.60f, s * 0.58f), w, StrokeCap.Round)
                drawArc(color, startAngle = 90f, sweepAngle = -100f, useCenter = false,
                    topLeft = Offset(s * 0.52f, s * 0.50f), size = Size(s * 0.22f, s * 0.22f), style = st)
                drawCircle(Color(0xFFFFC107), s * 0.075f, Offset(s * 0.735f, s * 0.72f))
            }
            "fraction" -> {
                drawRoundRect(color, Offset(s * 0.12f, s * 0.08f), Size(s * 0.76f, s * 0.36f), CornerRadius(s * 0.08f), style = st)
                drawRoundRect(color, Offset(s * 0.12f, s * 0.56f), Size(s * 0.76f, s * 0.36f), CornerRadius(s * 0.08f), style = st)
            }
            "book" -> {
                drawLine(color, Offset(s / 2, s * 0.1f), Offset(s / 2, s * 0.9f), w, StrokeCap.Round)
                drawArc(color, startAngle = 90f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(s * 0.1f, s * 0.15f), size = Size(s * 0.4f, s * 0.7f), style = st)
                drawArc(color, startAngle = -90f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(s * 0.5f, s * 0.15f), size = Size(s * 0.4f, s * 0.7f), style = st)
            }
            "convert" -> {
                drawArc(color, startAngle = 40f, sweepAngle = 160f, useCenter = false,
                    topLeft = Offset(s * 0.15f, s * 0.15f), size = Size(s * 0.7f, s * 0.7f), style = st)
                val a1 = (40f + 160f) * PI / 180
                val x1 = s * 0.5f + cos(a1).toFloat() * s * 0.35f
                val y1 = s * 0.5f + sin(a1).toFloat() * s * 0.35f
                drawLine(color, Offset(x1, y1), Offset(x1 + s * 0.15f, y1 + s * 0.04f), w, StrokeCap.Round)
                drawLine(color, Offset(x1, y1), Offset(x1 + s * 0.05f, y1 + s * 0.15f), w, StrokeCap.Round)
                drawArc(color, startAngle = 220f, sweepAngle = 160f, useCenter = false,
                    topLeft = Offset(s * 0.15f, s * 0.15f), size = Size(s * 0.7f, s * 0.7f), style = st)
                val a2 = (220f + 160f) * PI / 180
                val x2 = s * 0.5f + cos(a2).toFloat() * s * 0.35f
                val y2 = s * 0.5f + sin(a2).toFloat() * s * 0.35f
                drawLine(color, Offset(x2, y2), Offset(x2 - s * 0.15f, y2 - s * 0.04f), w, StrokeCap.Round)
                drawLine(color, Offset(x2, y2), Offset(x2 - s * 0.05f, y2 - s * 0.15f), w, StrokeCap.Round)
            }
            "date" -> {
                drawRoundRect(color, Offset(s * 0.12f, s * 0.22f), Size(s * 0.76f, s * 0.62f), CornerRadius(s * 0.08f), style = st)
                drawLine(color, Offset(s * 0.12f, s * 0.42f), Offset(s * 0.88f, s * 0.42f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.3f, s * 0.1f), Offset(s * 0.3f, s * 0.28f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.7f, s * 0.1f), Offset(s * 0.7f, s * 0.28f), w, StrokeCap.Round)
                drawCircle(color, s * 0.05f, Offset(s * 0.36f, s * 0.62f), style = st)
                drawCircle(color, s * 0.05f, Offset(s * 0.64f, s * 0.62f), style = st)
            }
            "algo" -> {
                val pts = listOf(
                    Offset(s * 0.25f, s * 0.3f), Offset(s * 0.75f, s * 0.3f),
                    Offset(s * 0.25f, s * 0.75f), Offset(s * 0.75f, s * 0.75f)
                )
                drawLine(color, pts[0], pts[1], w, StrokeCap.Round)
                drawLine(color, pts[1], pts[3], w, StrokeCap.Round)
                drawLine(color, pts[0], pts[2], w, StrokeCap.Round)
                drawLine(color, pts[2], pts[3], w, StrokeCap.Round)
                pts.forEach { drawCircle(color, s * 0.09f, it, style = st) }
            }
            "settings" -> {
                drawCircle(color, s * 0.26f, style = st)
                for (i in 0 until 8) {
                    val ang = i * PI / 4
                    val x1 = s * 0.5f + cos(ang).toFloat() * s * 0.34f
                    val y1 = s * 0.5f + sin(ang).toFloat() * s * 0.34f
                    val x2 = s * 0.5f + cos(ang).toFloat() * s * 0.46f
                    val y2 = s * 0.5f + sin(ang).toFloat() * s * 0.46f
                    drawLine(color, Offset(x1, y1), Offset(x2, y2), w, StrokeCap.Round)
                }
            }
        }
    }
}

// ================= 工具 =================

private fun vibrateDevice(context: Context) {
    try {
        val v = context.getSystemService(Vibrator::class.java) ?: return
        if (v.hasVibrator()) {
            v.vibrate(VibrationEffect.createOneShot(12, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } catch (_: Exception) {
    }
}

private const val TOO_BIG = "结果过大"
private const val BUSY = "计算中…"

private fun resultOf(expr: String): String = try {
    Evaluator.evaluate(expr)?.let { Evaluator.format(it, ",") } ?: ""
} catch (e: Evaluator.TooBig) {
    TOO_BIG
} catch (e: Evaluator.Undefined) {
    UNDEFINED + e.message
}

private const val UNDEFINED = "无意义："

/** 结果里的 ^ 指数排成上标 */
internal fun mathText(raw: String): AnnotatedString {
    val (text, sups) = GraphMath.superscripts(Markup.plain(raw))
    return buildAnnotatedString {
        append(text)
        sups.forEach {
            addStyle(SpanStyle(fontSize = 0.65.em, baselineShift = BaselineShift.Superscript), it.first, it.last + 1)
        }
    }
}
