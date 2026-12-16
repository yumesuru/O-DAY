package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp

/** 둥근 스위치. 시안: 52x30, 손잡이 24. */
@Composable
fun ODaySwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true, label: String? = null) {
    Box(
        Modifier
            .size(width = 52.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(Pill)
            .background(if (checked) C.ink else C.off)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White)) }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (sub == null) 53.dp else 56.dp).drawLine().padding(vertical = if (sub == null) 11.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.ink)
            if (sub != null) Text(sub, fontSize = 12.sp, color = C.sub, modifier = Modifier.padding(top = 2.dp))
        }
        ODaySwitch(checked, onChange, enabled)
    }
}

fun Modifier.drawLine(): Modifier = this.drawBehind2()

private fun Modifier.drawBehind2(): Modifier = this.then(
    Modifier.drawWithLine()
)

@Composable
fun NavRow(label: String, value: String? = null, onClick: () -> Unit, color: Color = C.ink, dim: Boolean = false, chevron: Boolean = true, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 53.dp).alpha(if (dim) 0.4f else 1f)
            .clickable(role = Role.Button, onClick = onClick).drawLine().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = color, modifier = Modifier.weight(1f))
        if (value != null) Text(value, fontSize = 15.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
        trailing()
        if (chevron) Icon(Icons.chevronRight, 16.dp, if (color == C.red) C.red else C.sub)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true, family: androidx.compose.ui.text.font.FontFamily? = null) {
    Box(
        Modifier.height(44.dp).alpha(if (enabled) 1f else 0.4f).clip(Pill)
            .background(if (selected) C.ink else Color.White)
            .border(1.dp, if (selected) C.ink else C.line2, Pill)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else C.ink, maxLines = 1, fontFamily = family) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.ink, modifier = modifier.padding(top = 28.dp, bottom = 4.dp), lineHeight = 20.sp)
}

/** 시안의 윗줄: 큰 제목(24, 굵게, 자간 -0.02em). 뒤로 가기가 있으면 제목이 아이콘 오른쪽에 붙는다. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 20.dp, end = 16.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) { Spacer(Modifier.width(12.dp)); IconBtn(Icons.back, "뒤로", onBack) }
        Text(
            title, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = (-0.48).sp, fontWeight = FontWeight.Bold, color = C.ink,
            modifier = Modifier.weight(1f).padding(start = if (onBack == null) 24.dp else 4.dp),
        )
        actions()
    }
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, tint: Color = C.ink, size: Dp = 24.dp) {
    Box(Modifier.size(44.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription2(desc) }, contentAlignment = Alignment.Center) {
        Icon(icon, size, tint)
    }
}

object Icons {
    /** 시안의 SVG(24x24 격자)를 그대로 옮긴다. 선은 사각 끝, 모서리는 뾰족. */
    private fun svg(
        name: String, sw: Float = 2f, round: Boolean = false,
        fills: List<String> = emptyList(), vararg strokes: String,
    ): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        for (d in strokes) addPath(
            pathData = PathParser().parsePathString(d).toNodes(), fill = null, stroke = SolidColor(Color.Black),
            strokeLineWidth = sw, strokeLineCap = if (round) StrokeCap.Butt else StrokeCap.Square,
            strokeLineJoin = if (round) StrokeJoin.Round else StrokeJoin.Miter,
        )
        for (d in fills) addPath(pathData = PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
    }.build()

    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"
    private fun rect(x: Float, y: Float, w: Float, h: Float) = "M$x ${y}h${w}v${h}h${-w}z"

    val back = svg("back", 2.5f, strokes = arrayOf("M15 5l-7 7 7 7"))
    val chevronRight = svg("chev", 2.5f, strokes = arrayOf("M9 5l7 7-7 7"))
    val close = svg("close", 2f, strokes = arrayOf("M6 6l12 12M18 6L6 18"))
    val closeBold = svg("closeB", 2.5f, strokes = arrayOf("M6 6l12 12M18 6L6 18"))
    val check = svg("check", 2.4f, strokes = arrayOf("M4 12.5l5 5L20 6.5"))
    val checkCircle = svg("checkc", 2f, strokes = arrayOf(circle(12f, 12f, 9f), "M8 12.5l3 3 5-6"))
    val plus = svg("plus", 2f, strokes = arrayOf("M12 5v14M5 12h14"))
    val plusBold = svg("plusB", 2.5f, strokes = arrayOf("M12 5v14M5 12h14"))
    val download = svg("dl", 2.5f, strokes = arrayOf("M12 4v11M8 11l4 4 4-4M5 19h14"))
    val up = svg("up", 2.5f, strokes = arrayOf("M6 15l6-6 6 6"))
    val down = svg("down", 2.5f, strokes = arrayOf("M6 9l6 6 6-6"))
    val trash = svg("trash", 2f, strokes = arrayOf("M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13M10 11v6M14 11v6"))
    val home = svg("home", 2f, strokes = arrayOf("M4 11l8-7 8 7v10h-5v-6H9v6H4z"))
    val timeline = svg("timeline", 2f, fills = listOf(circle(6f, 7f, 2.6f), circle(6f, 17f, 2.6f)), strokes = arrayOf("M6 3v18M11 7h9M11 17h9"))
    val gear = svg(
        "gear", 2f, round = true,
        strokes = arrayOf(
            "M10.21 4.82 L10.40 1.93 L13.60 1.93 L13.79 4.82 L15.81 5.66 L18.00 3.75 L20.25 6.00 L18.34 8.19 L19.18 10.21 L22.07 10.40 L22.07 13.60 L19.18 13.79 L18.34 15.81 L20.25 18.00 L18.00 20.25 L15.81 18.34 L13.79 19.18 L13.60 22.07 L10.40 22.07 L10.21 19.18 L8.19 18.34 L6.00 20.25 L3.75 18.00 L5.66 15.81 L4.82 13.79 L1.93 13.60 L1.93 10.40 L4.82 10.21 L5.66 8.19 L3.75 6.00 L6.00 3.75 L8.19 5.66Z",
            circle(12f, 12f, 3f),
        ),
    )
    val list = svg("list", 2f, strokes = arrayOf("M10 7h10M10 12h10M10 17h10", "M4 7h2M4 12h2M4 17h2"))
    val target = svg("target", 2f, strokes = arrayOf(circle(12f, 12f, 3f), circle(12f, 12f, 8f), "M12 1v4M12 19v4M1 12h4M19 12h4"))
    val image = svg("image", 2f, strokes = arrayOf(rect(4f, 4f, 16f, 16f), circle(9f, 9f, 1.5f), "M20 15l-4-4-9 9"))
    val calendar = svg("cal", 2f, strokes = arrayOf(rect(4f, 5f, 16f, 15f), "M4 10h16M9 3v4M15 3v4"))
    val calendarEmpty = svg("cal2", 1.6f, strokes = arrayOf(rect(3.5f, 5f, 17f, 15f), "M3.5 10h17M8 3v4M16 3v4"))
    val sort = svg("sortv", 2f, strokes = arrayOf("M8 19V5M4 9l4-4 4 4M16 5v14M12 15l4 4 4-4"))
    val external = svg("ext", 2.5f, strokes = arrayOf("M7 17L17 7M9 7h8v8"))
    val github = svg(
        "gh", fills = listOf("M12 2a10 10 0 0 0-3.16 19.49c.5.09.68-.22.68-.48v-1.7c-2.78.6-3.37-1.34-3.37-1.34-.45-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.61.07-.61 1 .07 1.53 1.03 1.53 1.03.89 1.53 2.34 1.09 2.91.83.09-.65.35-1.09.63-1.34-2.22-.25-4.55-1.11-4.55-4.94 0-1.09.39-1.98 1.03-2.68-.1-.25-.45-1.27.1-2.64 0 0 .84-.27 2.75 1.02a9.5 9.5 0 0 1 5 0c1.91-1.29 2.75-1.02 2.75-1.02.55 1.37.2 2.39.1 2.64.64.7 1.03 1.59 1.03 2.68 0 3.84-2.34 4.69-4.57 4.94.36.31.68.92.68 1.85v2.74c0 .27.18.58.69.48A10 10 0 0 0 12 2z"),
    )

    // 시안에 없는 아이콘(보조)
    val upload = svg("ul", 2f, strokes = arrayOf("M12 15V4M8 8l4-4 4 4M5 13v7h14v-7"))
    val share = svg("share", 2f, strokes = arrayOf("M12 15V4M8 8l4-4 4 4M5 12v8h14v-8"))
    val drag = svg("drag", 2f, strokes = arrayOf("M5 8h14", "M5 12h14", "M5 16h14"))
    val cards = svg("cards", 2f, strokes = arrayOf(rect(4f, 4f, 16f, 7f), rect(4f, 13f, 16f, 7f)))
    val grid = svg("grid", 2f, strokes = arrayOf(rect(4f, 4f, 6f, 6f), rect(14f, 4f, 6f, 6f), rect(4f, 14f, 6f, 6f), rect(14f, 14f, 6f, 6f)))
    val dots = svg("dots", 2.6f, strokes = arrayOf("M12 5v.1M12 12v.1M12 19v.1"))
    val pencil = svg("pencil", 2f, strokes = arrayOf("M4 20l1-5L16 4l4 4L9 19z"))
}

@Composable
fun Icon(icon: ImageVector, size: Dp, tint: Color) {
    androidx.compose.foundation.Image(icon, null, Modifier.size(size), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
}

/** 한글, 영문, 가나, 한자처럼 같은 폭 칸으로 나뉜 탭. 연회색 판 안에서 고른 칸만 짙게 보인다. */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(Pill).background(Color(0xFFEFEDF3)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(Pill).background(if (on) C.ink else Color.Transparent)
                    .selectable(on, role = Role.Tab, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else C.sub, maxLines = 1) }
        }
    }
}
