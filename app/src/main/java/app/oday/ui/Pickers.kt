package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.detectTransformGestures
import app.oday.core.Crop
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics

/** 0~5 같은 단계를 고르는 슬라이더. */
/** 슬라이더의 실수 값을 단계 정수로. 3.9999998 같은 값이 3으로 잘려 +4를 고를 수 없던 버그를 막으려고 반올림한다. */
internal fun stepOf(v: Float): Int = v.roundToInt()

@Composable
fun LevelSlider(label: String, value: Int, min: Int, max: Int, valueText: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(valueText, fontSize = 13.sp, color = C.sub)
        }
        Slider(
            value = value.toFloat(), onValueChange = { onChange(stepOf(it)) }, valueRange = min.toFloat()..max.toFloat(), steps = max - min - 1,
            colors = SliderDefaults.colors(thumbColor = C.ink, activeTrackColor = C.ink, inactiveTrackColor = C.line2, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for (v in min..max) Text(if (v > 0 && min < 0) "+$v" else "$v", fontSize = 11.sp, color = C.sub, textAlign = TextAlign.Center)
        }
    }
}

val PresetColors = listOf(0xFFE8A0BF, 0xFFF4B183, 0xFFF9DC5C, 0xFFA8D5BA, 0xFF9FC5E8, 0xFFB4A7D6, 0xFFE06666, 0xFF6AA84F, 0xFF3D85C6, 0xFF674EA7, 0xFF7F6000, 0xFF444444)

/** 자동, 흰색, 검정, 직접 선택. null이면 자동. */
@Composable
fun ColorChoice(label: String, value: Long?, onChange: (Long?) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    val white = 0xFFFFFFFFL; val black = 0xFF000000L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            @Composable fun RowScope.Sw(name: String, color: Color?, on: Boolean, rainbow: Boolean = false, click: () -> Unit) {
                Column(Modifier.weight(1f).clickable(role = Role.RadioButton, onClick = click), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .then(if (rainbow) Modifier.background(Brush.sweepGradient(listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { Color.hsv(it, 0.65f, 1f) }), CircleShape) else Modifier.background(color ?: Color.White))
                            .border(1.dp, Color(0xFFBDB8C9), CircleShape)
                            .then(if (on) Modifier.border(2.dp, C.ink, CircleShape).padding(3.dp) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (color == null) Text("A", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.sub) }
                    Text(name, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = C.ink)
                }
            }
            Sw("자동", null, value == null) { onChange(null) }
            Sw("흰색", Color.White, value == white) { onChange(white) }
            Sw("검정", Color.Black, value == black) { onChange(black) }
            val custom = value != null && value != white && value != black
            Sw("직접 선택", if (custom) Color(value!!.toInt()) else Color.White, custom, rainbow = !custom) { dialog = true }
        }
    }
    if (dialog) ColorDialog(value ?: 0xFFE8A0BF, { dialog = false }) { onChange(it); dialog = false }
}

private fun toHsv(argb: Long): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(argb.toInt(), it) }
private fun hsvHex(h: Float, s: Float, v: Float): String = "%06X".format(Color.hsv(h, s, v).toArgb() and 0xFFFFFF)

@Composable
fun ColorDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    var hex by remember { mutableStateOf("%06X".format(initial and 0xFFFFFF)) }
    var hsv by remember { mutableStateOf(toHsv(initial).let { Triple(it[0], it[1], it[2]) }) }
    val parsed = hex.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { 0xFF000000L or it }
    fun setHex(v: String) { hex = v; if (v.length == 6) v.toLongOrNull(16)?.let { c -> toHsv(0xFF000000L or c).let { hsv = Triple(it[0], it[1], it[2]) } } }
    fun setHsv(h: Float, s: Float, v: Float) { hsv = Triple(h, s, v); hex = hsvHex(h, s, v) }
    Dialog(onDismiss) {
        Column(Modifier.background(C.bg).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("색 고르기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            // 칸 너비에 맞춰 동그라미 크기가 정해진다(오른쪽이 잘리지 않도록).
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PresetColors.chunked(6).forEach { rowColors ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowColors.forEach { c ->
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(c.toInt())).border(1.dp, Color(0xFFBDB8C9), CircleShape).clickable { setHex("%06X".format(c and 0xFFFFFF)) })
                        }
                    }
                }
            }
            // 색상 필드: 끌어서 채도와 밝기를 고르고, 아래 띠에서 색조를 고른다.
            SatValField(hsv.first, hsv.second, hsv.third) { s, v -> setHsv(hsv.first, s, v) }
            HueBar(hsv.first) { h -> setHsv(h, hsv.second, hsv.third) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(parsed?.let { Color(it.toInt()) } ?: Color.White).border(1.dp, Color(0xFFBDB8C9), CircleShape))
                Text("#", fontSize = 16.sp)
                BasicTextField(
                    hex, { v -> setHex(v.filter { it.isLetterOrDigit() }.take(6).uppercase()) }, singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = C.ink), cursorBrush = SolidColor(C.ink),
                    modifier = Modifier.weight(1f).border(1.dp, C.line2).padding(10.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(48.dp).clip(Pill).border(1.dp, C.ink, Pill).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) { Text("취소", fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1f).height(48.dp).clip(Pill).background(C.ink).alpha(if (parsed == null) 0.4f else 1f).clickable(enabled = parsed != null) { onPick(parsed!!) }, contentAlignment = Alignment.Center) { Text("확인", fontWeight = FontWeight.Bold, color = Color.White) }
            }
        }
    }
}

/** 가로는 채도, 세로는 밝기. 끌거나 눌러서 고른다. */
@Composable
private fun SatValField(hue: Float, sat: Float, value: Float, onChange: (Float, Float) -> Unit) {
    val cb by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxWidth().height(150.dp).border(1.dp, C.line2)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun set(o: Offset) = cb((o.x / size.width).coerceIn(0f, 1f), 1f - (o.y / size.height).coerceIn(0f, 1f))
                    val down = awaitFirstDown()
                    down.consume(); set(down.position)
                    drag(down.id) { it.consume(); set(it.position) }
                }
            }
            .semantics { contentDescription2("색상 필드") },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val c = Offset(sat * size.width, (1f - value) * size.height)
            drawCircle(Color.Black, 10.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White, 9.dp.toPx(), c, style = Stroke(2.dp.toPx()))
        }
    }
}

/** 색조 띠. 끌거나 눌러서 고른다. */
@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val cb by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxWidth().height(28.dp).border(1.dp, C.line2)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun set(o: Offset) = cb((o.x / size.width).coerceIn(0f, 1f) * 360f)
                    val down = awaitFirstDown()
                    down.consume(); set(down.position)
                    drag(down.id) { it.consume(); set(it.position) }
                }
            }
            .semantics { contentDescription2("색조") },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }))
            val x = hue / 360f * size.width
            drawRect(Color.Black, Offset(x - 3.dp.toPx(), 0f), Size(6.dp.toPx(), size.height), style = Stroke(1.dp.toPx()))
            drawRect(Color.White, Offset(x - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
        }
    }
}

/** 글자 배치 고르기. 모양 칩 여덟 개와 좌우, 상하 반전. */
@Composable
fun LayoutPicker(value: CardLayout, onChange: (CardLayout) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LayoutKind.values().toList().chunked(4).forEach { rowKinds ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowKinds.forEach { k ->
                    val on = value.kind == k
                    val shown = if (on) value else CardLayout(k, value.flipH && k.canFlipH, value.flipV && k.canFlipV)
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .border(2.dp, if (on) C.ink else C.line2, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .background(if (on) C.ink else Color.White).padding(5.dp)
                            .clickable(role = Role.RadioButton) { onChange(CardLayout(k, value.flipH && k.canFlipH, value.flipV && k.canFlipV)) }
                            .semantics { contentDescription2(k.label) },
                    ) { MiniLayout(shown, on, Modifier.fillMaxSize()) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FlipChip("좌우 반전", value.flipH, value.kind.canFlipH, Modifier.weight(1f)) { onChange(value.copy(flipH = !value.flipH)) }
            FlipChip("상하 반전", value.flipV, value.kind.canFlipV, Modifier.weight(1f)) { onChange(value.copy(flipV = !value.flipV)) }
        }
    }
}

@Composable
private fun FlipChip(label: String, on: Boolean, enabled: Boolean, modifier: Modifier, click: () -> Unit) {
    Box(
        modifier.height(44.dp).alpha(if (enabled) 1f else 0.4f).clip(Pill).background(if (on) C.ink else Color.White).border(1.dp, if (on) C.ink else C.line2, Pill)
            .clickable(enabled = enabled, onClick = click), contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else C.ink) }
}

/** 글자 없이 모양만 그린 작은 칩. */
@Composable
fun MiniLayout(l: CardLayout, onDark: Boolean, modifier: Modifier) {
    val bar = if (onDark) Color.White else C.ink
    val bg = if (onDark) Color(0xFF3A3744) else Color(0xFFF1EFF5)
    androidx.compose.foundation.Canvas(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))) {
        drawRect(bg)
        val w = size.width; val h = size.height
        fun r(x: Float, y: Float, bw: Float, bh: Float) = drawRect(bar, Offset(x * w, y * h), Size(bw * w, bh * h))
        when (l.kind) {
            LayoutKind.DATE -> { r(0.34f, 0.28f, 0.32f, 0.2f); r(0.40f, 0.54f, 0.2f, 0.1f); r(0.42f, 0.84f, 0.16f, 0.06f) }
            LayoutKind.TITLE -> { r(0.24f, 0.28f, 0.52f, 0.2f); r(0.40f, 0.56f, 0.2f, 0.1f); r(0.42f, 0.84f, 0.16f, 0.06f) }
            LayoutKind.SPLIT_TD, LayoutKind.SPLIT_DT -> {
                val left = !l.flipH
                val tx = if (left) 0.08f else 0.52f; val dx = if (left) 0.62f else 0.08f
                val topBig = l.kind == LayoutKind.SPLIT_TD
                r(tx, if (topBig) 0.34f else 0.5f, 0.3f, 0.1f); r(tx, if (topBig) 0.52f else 0.36f, 0.2f, 0.07f)
                r(dx, 0.36f, 0.3f, 0.2f)
            }
            else -> {
                val x0 = if (l.flipH) 0.58f else 0.08f
                val y0 = if (l.flipV) 0.6f else 0.1f
                val ox = if (l.flipH) 0.08f else 0.62f
                val oy = if (l.flipV) 0.1f else 0.64f
                when (l.kind) {
                    LayoutKind.CORN_NT -> { r(x0, y0, 0.3f, 0.16f); r(x0, y0 + 0.2f, 0.22f, 0.08f); r(ox + 0.1f, oy + 0.1f, 0.2f, 0.06f) }
                    LayoutKind.CORN_TN -> { r(x0, y0, 0.22f, 0.08f); r(x0, y0 + 0.12f, 0.3f, 0.16f); r(ox + 0.1f, oy + 0.1f, 0.2f, 0.06f) }
                    LayoutKind.CORN_TD -> { r(x0, y0, 0.3f, 0.1f); r(x0, y0 + 0.14f, 0.2f, 0.06f); r(ox, oy, 0.3f, 0.2f) }
                    else -> { r(x0, y0, 0.2f, 0.06f); r(x0, y0 + 0.1f, 0.3f, 0.1f); r(ox, oy, 0.3f, 0.2f) }
                }
            }
        }
    }
}

/** 글꼴 등록 안내 창: 형식, 크기, 개수와 사용 허가 확인. */
@Composable
fun FontGuideSheet(count: Int, error: String?, onCancel: () -> Unit, onPick: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x73141218)).clickable(onClick = onCancel), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().background(C.bg).clickable(enabled = false) {}.navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("글꼴 등록", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Column {
                GuideRow("등록할 수 있는 파일", "ttf, otf")
                GuideRow("파일 크기", "하나에 10MB까지")
                GuideRow("등록한 글꼴", "$count / 20개")
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("저작권 관련 안내", fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                Text("비영리적 사용이 허가된 글꼴만 등록해 주세요. 등록한 글꼴은 이 기기에만 저장됩니다.", fontSize = 13.sp, lineHeight = 20.sp, color = C.sub)
                Text("카드를 이미지로 저장하여 공유할 시, 글꼴 모양이 이미지에 들어가기 때문에 이 부분도 허용되는지 유념해 주세요.", fontSize = 13.sp, lineHeight = 20.sp, color = C.sub)
            }
            if (error != null) Text(error, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.red)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).border(1.dp, C.ink, Pill).clickable(onClick = onCancel), contentAlignment = Alignment.Center) { Text("취소", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).background(C.ink).clickable(onClick = onPick), contentAlignment = Alignment.Center) { Text("파일 선택", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            }
        }
    }
}

@Composable
private fun GuideRow(a: String, b: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).drawWithLine(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(a, fontSize = 15.sp, fontWeight = FontWeight.Medium); Text(b, fontSize = 15.sp, color = C.sub)
    }
}

/** 글꼴 고르기 줄: 기본, 앱에 담긴 글꼴, 내가 등록한 글꼴 순. 글꼴 이름은 그 글꼴 모양으로 보인다. */
@Composable
fun FontChips(vm: app.oday.AppVM, slot: String, current: String?, onPick: (String?) -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().horizontalScrollPer(slot), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("기본", current == null, { onPick(null) })
        vm.builtinsFor(slot).forEach { b -> Chip(b.name, current == b.id, { onPick(b.id) }, family = vm.fontFamily(b.id)) }
        vm.settings.fonts.filter { it.slot == slot }.forEach { f -> Chip(f.name, current == f.id, { onPick(f.id) }, family = vm.fontFamily(f.id)) }
        trailing()
    }
}


/**
 * 사진을 2:1 카드로 자를 때 보일 부분을 고른다. 2:1 틀은 화면 가운데에 고정돼 있고,
 * 사진을 한 손가락으로 끌어 옮기고 두 손가락으로 벌리거나 오므려 확대·축소한다.
 * 틀 바깥의 사진은 어둡게 보인다. 사진은 틀을 꽉 채운 크기보다 작아지지 않는다.
 */
@Composable
fun PhotoCropDialog(photo: android.graphics.Bitmap, onCancel: () -> Unit, onDone: (Float, Float, Float) -> Unit) {
    var fx by remember { mutableStateOf(0.5f) }
    var fy by remember { mutableStateOf(0.5f) }
    var zoom by remember { mutableStateOf(1f) }
    val iw = photo.width.toFloat(); val ih = photo.height.toFloat()
    val image = remember(photo) { photo.asImageBitmap() }
    Dialog(onCancel, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val screenW = with(density) { maxWidth.toPx() }; val screenH = with(density) { maxHeight.toPx() }
            val margin = with(density) { 24.dp.toPx() }
            val frameW = screenW - 2 * margin; val frameH = frameW / 2f
            val frameL = margin; val frameT = (screenH - frameH) / 2f
            val cover = maxOf(frameW / iw, frameH / ih)
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(frameW, frameH, iw, ih) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            val nz = (zoom * gestureZoom).coerceIn(1f, Crop.MAX_ZOOM)
                            val s0 = cover * zoom; val s1 = cover * nz
                            val l0 = frameL - (iw * s0 - frameW) * fx
                            val t0 = frameT - (ih * s0 - frameH) * fy
                            val r = s1 / s0
                            // 손가락 사이의 점이 제자리에 있도록 확대하고, 손가락만큼 옮긴다.
                            val l1 = centroid.x - (centroid.x - l0) * r + pan.x
                            val t1 = centroid.y - (centroid.y - t0) * r + pan.y
                            val slackX = iw * s1 - frameW; val slackY = ih * s1 - frameH
                            zoom = nz
                            fx = if (slackX > 0.5f) ((frameL - l1) / slackX).coerceIn(0f, 1f) else 0.5f
                            fy = if (slackY > 0.5f) ((frameT - t1) / slackY).coerceIn(0f, 1f) else 0.5f
                        }
                    }
                    .semantics { contentDescription2("사진 위치") },
            ) {
                val s = cover * zoom
                val dw = iw * s; val dh = ih * s
                val left = frameL - (dw - frameW) * fx
                val top = frameT - (dh - frameH) * fy
                drawImage(
                    image,
                    srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = androidx.compose.ui.unit.IntSize(photo.width, photo.height),
                    dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()), dstSize = androidx.compose.ui.unit.IntSize(dw.toInt() + 1, dh.toInt() + 1),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                )
                // 틀 밖을 어둡게
                val dim = Color.Black.copy(alpha = 0.6f)
                drawRect(dim, Offset.Zero, Size(size.width, frameT))
                drawRect(dim, Offset(0f, frameT + frameH), Size(size.width, size.height - frameT - frameH))
                drawRect(dim, Offset(0f, frameT), Size(frameL, frameH))
                drawRect(dim, Offset(frameL + frameW, frameT), Size(size.width - frameL - frameW, frameH))
                drawRect(Color.White, Offset(frameL, frameT), Size(frameW, frameH), style = Stroke(2.dp.toPx()))
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 48.dp), // 대화상자 창에서는 시스템 하단바 높이가 0으로 잡히는 기기가 있어, 넉넉히 올려 둔다
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).border(1.dp, Color.White, Pill).clickable(onClick = onCancel), contentAlignment = Alignment.Center) { Text("취소", fontWeight = FontWeight.Bold, color = Color.White) }
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).background(Color.White).clickable { onDone(fx, fy, zoom) }, contentAlignment = Alignment.Center) { Text("확인", fontWeight = FontWeight.Bold, color = C.ink) }
            }
        }
    }
}
