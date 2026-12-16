package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.oday.AppVM
import app.oday.core.Mode
import app.oday.data.Ev
import app.oday.data.SLOTS
import app.oday.data.FONT_FAIL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val modeInfo = listOf(
    Triple(Mode.ELAPSED, "경과형", "기준일로부터 날짜를 셉니다. 커플·페어, 입덕일에 적합."),
    Triple(Mode.REPEAT, "반복형", "'매년' 기준일까지 남은 날짜를 셉니다. 생일 등에 적합."),
    Triple(Mode.COUNTDOWN, "카운트다운형", "목표일까지 남은 날짜를 셉니다. 개장일·개봉일 등에 적합."),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: AppVM, nav: Nav, id: String, isNew: Boolean, pickPhoto: ((String?) -> Unit) -> Unit, host: Host) {
    val original = remember(id) { vm.find(id) ?: vm.newEvent().copy(id = id) }
    var ev by remember(id) { mutableStateOf(original) }
    var sheet by remember { mutableStateOf<String?>(null) } // mode, cat
    var datePick by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }
    var guideError by remember { mutableStateOf<String?>(null) }
    var fontError by remember { mutableStateOf(false) }
    var slot by remember { mutableStateOf("ko") }
    // 사진을 고르면 카드에 보일 위치를 고르는 창이 뜬다.
    var pendingPhoto by remember { mutableStateOf<String?>(null) }
    val pendingBitmap = rememberBitmap(pendingPhoto?.let { vm.store.imageFile(it) })
    val s = vm.settings
    val photo = rememberBitmap(ev.image?.let { vm.store.imageFile(it) })
    val layout = if (s.perLayout) CardLayout.decode(ev.layout) else CardLayout.decode(s.layout)
    val look = remember(ev.fonts, s.perFont, s.defaultFonts, s.fonts) { vm.lookupFor(ev) }
    val canSave = ev.title.isNotBlank()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp)) {
            Box(Modifier.align(Alignment.CenterStart).padding(start = 12.dp)) { IconBtn(Icons.close, "닫기", { nav.home() }, size = 22.dp) }
            Text(if (isNew) "기념일 추가" else "기념일 편집", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) {
                IconBtn(Icons.check, "저장", { if (canSave) { vm.save(ev); nav.home() } else vm.flash("제목을 입력하세요.") }, size = 22.dp)
            }
        }
        // 위쪽에 고정된 미리보기(좌우 24 여백, 2:1)
        Box(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
            CardView(ev, vm.today, s, layout, look, photo, rounded = false)
            Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(44.dp).clip(CircleShape).background(Color(0x8C14121A))
                    .clickable { pickPhoto { name -> if (name != null) pendingPhoto = name } },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.image, 20.dp, Color.White) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            BasicTextField(
                ev.title, { ev = ev.copy(title = it) }, singleLine = true,
                textStyle = TextStyle(fontSize = 17.sp, color = C.ink, fontWeight = FontWeight.Medium), cursorBrush = SolidColor(C.ink),
                modifier = Modifier.fillMaxWidth().height(52.dp).drawWithLine(),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (ev.title.isEmpty()) Text("기념일 이름을 입력하세요.", fontSize = 17.sp, color = C.off)
                        inner()
                    }
                },
            )
            NavRow("유형", modeInfo.first { it.first == ev.mode }.second, { sheet = "mode" })
            NavRow("날짜", "%04d.%02d.%02d".format(ev.localDate.year, ev.localDate.monthValue, ev.localDate.dayOfMonth), { datePick = true }, chevron = false, trailing = { Icon(Icons.calendar, 18.dp, C.sub) })
            NavRow("카테고리", ev.category ?: "없음", { sheet = "cat" })
            SwitchRow("상단바에 고정", ev.pin, { ev = ev.copy(pin = it) })

            H2("알림", top = 28)
            if (ev.mode == Mode.ELAPSED) {
                SwitchRow("100일 단위 기념 알림", ev.notiHundred, { ev = ev.copy(notiHundred = it) })
                SwitchRow("1년 단위 기념 알림", ev.notiYear, { ev = ev.copy(notiYear = it) })
            } else SwitchRow("당일 알림", ev.notiDay, { ev = ev.copy(notiDay = it) })

            H2("글자", top = 28)
            Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)) {
                if (s.perLayout) { Text("글자 배치", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 0.dp)); LayoutPicker(layout) { ev = ev.copy(layout = it.encode()) } }
                if (s.perFont) FontChooser(vm, ev, slot, { slot = it }, { ev = ev.copy(fonts = ev.fonts.toMutableMap().also { m -> if (it == null) m.remove(slot) else m[slot] = it }) },
                    fontError, { guideError = null; guide = true })
                fun stepText(v: Int) = if (v == 0) "기본" else (if (v > 0) "+" else "") + v
                LevelSlider("D+N 크기", ev.fontStep, -4, 4, stepText(ev.fontStep)) { ev = ev.copy(fontStep = it, titleStep = ev.titleSize) }
                LevelSlider("제목 크기", ev.titleSize, -4, 4, stepText(ev.titleSize)) { ev = ev.copy(titleStep = it) }
                LevelSlider("묶음 간격", ev.gapStep, -5, 5, stepText(ev.gapStep)) { ev = ev.copy(gapStep = it) }
                ColorChoice("글자색", ev.textColor) { ev = ev.copy(textColor = it) }
                LevelSlider("글자 테두리", ev.outline, 0, 5, "${ev.outline}") { ev = ev.copy(outline = it) }
                ColorChoice("테두리 색", ev.outlineColor) { ev = ev.copy(outlineColor = it) }
                LevelSlider("그림자 크기", ev.shadow, 0, 5, "${ev.shadow}") { ev = ev.copy(shadow = it) }
                LevelSlider("그림자 블러", ev.blurLevel, 0, 5, if (ev.blurLevel == 0) "없음" else "${ev.blurLevel}") { ev = ev.copy(shadowBlur = it) }
                ColorChoice("그림자 색", ev.shadowColor) { ev = ev.copy(shadowColor = it) }
                LevelSlider("배경 어둡게", ev.dim, 0, 5, "${ev.dim}") { ev = ev.copy(dim = it) }
            }
        }
    }

    if (pendingPhoto != null && pendingBitmap != null) PhotoCropDialog(pendingBitmap, { pendingPhoto = null }) { fx, fy, zoom ->
        ev = ev.copy(image = pendingPhoto, photoX = fx, photoY = fy, photoZoom = zoom); pendingPhoto = null
    }
    Box(Modifier.fillMaxSize()) {
        if (sheet == "mode") BottomSheet({ sheet = null }, "기념일 유형") {
            modeInfo.forEach { (m, name, desc) ->
                Column(Modifier.fillMaxWidth().clickable { ev = ev.copy(mode = m) }.drawWithLine().padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (ev.mode == m) Icon(Icons.check, 20.dp, C.ink)
                    }
                    Text(desc, fontSize = 13.sp, color = C.sub)
                    // '1일부터 시작'은 경과형을 골랐을 때만, 경과형 항목 안에 나온다.
                    if (m == Mode.ELAPSED && ev.mode == Mode.ELAPSED) Row(Modifier.fillMaxWidth().clickable { ev = ev.copy(countFirstDay = !ev.countFirstDay) }.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(22.dp).border(2.dp, C.ink).background(if (ev.countFirstDay) C.ink else Color.Transparent), contentAlignment = Alignment.Center) { if (ev.countFirstDay) Icon(Icons.check, 16.dp, Color.White) }
                        Text("1일부터 시작", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        if (sheet == "cat") BottomSheet({ sheet = null }, "카테고리") {
            var adding by remember { mutableStateOf(false) }
            var newName by remember { mutableStateOf("") }
            @Composable fun Item(name: String, v: String?) {
                Row(Modifier.fillMaxWidth().height(52.dp).clickable { ev = ev.copy(category = v); sheet = null }.drawWithLine(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    if (ev.category == v) Icon(Icons.check, 20.dp, C.ink)
                }
            }
            Item("없음", null)
            s.categories.forEach { Item(it, it) }
            if (!adding) Row(Modifier.fillMaxWidth().height(52.dp).clickable { adding = true }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.plus, 18.dp, C.ink); Spacer(Modifier.width(8.dp)); Text("새 카테고리", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            } else Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicTextField(newName, { newName = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.ink), cursorBrush = SolidColor(C.ink),
                    modifier = Modifier.weight(1f).height(44.dp).drawBehind { drawLine(C.ink, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1f) },
                    decorationBox = { inner -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { if (newName.isEmpty()) Text("새 카테고리 이름", fontSize = 15.sp, color = C.off); inner() } })
                Box(Modifier.width(64.dp).height(44.dp).clip(Pill).background(C.ink).clickable {
                    val n = newName.trim()
                    if (n.isNotEmpty()) { vm.addCategory(n); ev = ev.copy(category = n); sheet = null }
                }, contentAlignment = Alignment.Center) { Text("추가", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            }
        }
        Toast(vm, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp))
        if (guide) FontGuideSheet(s.fonts.size, guideError, { guide = false }) {
            host.pickFont { uri, name, size ->
                val err = vm.registerFont(uri, name, size, slot)
                if (err == null) { guide = false; fontError = false }
                else { guideError = err; if (err == FONT_FAIL) { guide = false; fontError = true } }
            }
        }
    }

    if (datePick) {
        val st = rememberDatePickerState(initialSelectedDateMillis = ev.localDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), yearRange = DATE_YEARS)
        DatePickerDialog(
            onDismissRequest = { datePick = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { ev = ev.copy(date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }; datePick = false }) { Text("확인", color = C.ink) } },
            dismissButton = { TextButton({ datePick = false }) { Text("취소", color = C.ink) } },
        ) { DatePicker(st) }
    }
}

@Composable
fun BottomSheet(onClose: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x73141218)).clickable(onClick = onClose), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().background(C.bg).clickable(enabled = false) {}.navigationBarsPadding().padding(24.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconBtn(Icons.close, "닫기", onClose)
            }
            content()
        }
    }
}

@Composable
fun FontChooser(vm: AppVM, ev: Ev, slot: String, onSlot: (String) -> Unit, onPick: (String?) -> Unit, fontError: Boolean, onRegister: () -> Unit) {
    val names = mapOf("ko" to "한글", "en" to "영문", "ja" to "가나", "han" to "한자")
    val current = ev.fonts[slot]
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("글꼴", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(vm.fontName(current) ?: "기본", fontSize = 13.sp, color = C.sub)
        }
        SegmentedTabs(SLOTS.map { names.getValue(it) }, SLOTS.indexOf(slot), { onSlot(SLOTS[it]) })
        FontChips(vm, slot, current, onPick) {
            RegisterChip(onRegister)
        }
        if (fontError) Text(FONT_FAIL, fontSize = 13.sp, color = C.red)
    }
}

/** 날짜를 고를 수 있는 연도 범위. 기본값(1900~2100)으로는 그 이전 날짜를 고를 수 없어, 그레고리력이 쓰이기 시작한 1583년부터 둔다(직접 입력으로 바로 쓸 수 있다). */
val DATE_YEARS = 1583..9999
