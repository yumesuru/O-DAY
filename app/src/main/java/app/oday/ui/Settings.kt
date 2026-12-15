package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import app.oday.AppVM
import app.oday.core.Mode
import app.oday.data.Backup
import app.oday.data.Ev
import app.oday.data.SLOTS
import app.oday.data.FONT_FAIL
import java.time.LocalDate

@Composable
fun RegisterChip(onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).clip(Pill).dashedBorder(Color(0xFF8E8A9C)).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { Icon(Icons.plusBold, 16.dp, C.ink); Text("글꼴 등록", fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

@Composable
fun H2(text: String, top: Int = 0) {
    Text(text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = C.ink, modifier = Modifier.padding(top = top.dp, bottom = 4.dp))
}

val SLOT_NAMES = mapOf("ko" to "한글", "en" to "영문", "ja" to "가나", "han" to "한자")

@Composable
fun SettingsScreen(vm: AppVM, nav: Nav, host: Host) {
    val s = vm.settings
    var backupOpen by remember { mutableStateOf(false) }
    var backupError by remember { mutableStateOf<String?>(null) }
    var restoreText by remember { mutableStateOf<String?>(null) }
    var resetOpen by remember { mutableStateOf(false) }
    var batt by remember { mutableStateOf(host.isBatteryExempt()) }
    val timeText = (if (s.notiHour < 12) "오전 " else "오후 ") + (if (s.notiHour % 12 == 0) 12 else s.notiHour % 12) + ":" + "%02d".format(s.notiMinute)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("설정")
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
                H2("화면 설정")
                NavRow("카드 모양", onClick = { nav.go(Screen.CardLook) })
                NavRow("카테고리", if (s.categories.isEmpty()) "없음" else s.categories.joinToString(", "), { nav.go(Screen.Categories) })
                SwitchRow("100일 단위 기념일 표시", s.showHundred, { v -> vm.update { it.copy(showHundred = v) } })
                SwitchRow("1년 단위 기념일 표시", s.showYear, { v -> vm.update { it.copy(showYear = v) } })

                H2("알림 설정", top = 28)
                NavRow("알림 시간 선택", timeText, { if (s.allNoti) nav.go(Screen.TimePick) }, dim = !s.allNoti)
                SwitchRow("모든 알림", s.allNoti, { v -> vm.update { it.copy(allNoti = v) } })
                SwitchRow("배터리 사용량 최적화 제외", batt, { host.requestBatteryExemption() }, sub = "정확한 알림과 상단바 유지 용도")
                val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(owner) {
                    val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) batt = host.isBatteryExempt() }
                    owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
                }

                H2("앱 설정", top = 28)
                NavRow("백업 및 복원", onClick = { backupError = null; backupOpen = true })
                NavRow("문의하기", onClick = {
                    host.sendMail("[O-DAY 문의]", "\n\n---\n앱 버전: ${host.versionName()}\n기기: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE})")
                })
                NavRow("오픈소스 라이선스", onClick = { nav.go(Screen.Licenses) })
                LaunchedEffect(Unit) { vm.checkUpdate(host.versionName()) }
                NavRow("버전", host.versionName(), { nav.go(Screen.Version) }, trailing = {
                    if (vm.updateAvailable) Box(Modifier.height(24.dp).clip(Pill).background(C.ink).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("업데이트", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                })
                NavRow("초기화", onClick = { resetOpen = true }, color = C.red)
            }
            BottomNav(nav, Screen.Settings)
        }
        Toast(vm, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))

        if (backupOpen) BottomSheet({ backupOpen = false }, "백업 및 복원") {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable {
                host.saveBackup(vm.exportBackup()) { ok -> if (ok) { backupOpen = false; vm.flash("저장 성공!") } }
            }.drawLine(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.download, 22.dp, C.ink); Text("백업 파일 다운받기", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable {
                host.pickBackup { text ->
                    if (text == null) return@pickBackup
                    if (Backup.parse(text) == null) backupError = "파일에 오류가 있습니다. 다시 선택해 주세요."
                    else { backupError = null; restoreText = text }
                }
            }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.upload, 22.dp, C.ink); Text("백업 파일로 복원하기", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            if (backupError != null) Text(backupError!!, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = C.red, modifier = Modifier.padding(vertical = 4.dp))
        }
        restoreText?.let { text ->
            ConfirmSheet("현재 데이터가 지워지고, 백업 파일로 덮어 씌워집니다. 계속할까요?", "복원", false, { restoreText = null }) {
                val b = Backup.parse(text)
                restoreText = null; backupOpen = false
                if (b == null) { backupOpen = true; backupError = "파일에 오류가 있습니다. 다시 선택해 주세요." } else { vm.restore(b); vm.flash("파일 내용으로 복원되었습니다.") }
            }
        }
        if (resetOpen) ConfirmSheet("모든 기념일과 설정이 지워집니다.\n계속할까요?", "초기화", true, { resetOpen = false }) {
            resetOpen = false; vm.reset(); vm.flash("앱이 초기화되었습니다.")
        }
    }
}

/** 왼쪽 이름, 오른쪽 둘 중 하나를 고르는 알약(180x52). */
@Composable
private fun SegRow(label: String, a: String, b: String, second: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Row(Modifier.width(180.dp).height(52.dp).clip(Pill).background(Color(0xFFEFEDF3)).padding(4.dp)) {
            listOf(a to false, b to true).forEach { (t, v) ->
                val on = second == v
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(Pill).background(if (on) C.ink else Color.Transparent)
                        .selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton) { onChange(v) },
                    contentAlignment = Alignment.Center,
                ) { Text(t, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else C.sub) }
            }
        }
    }
}

@Composable
fun CardLookScreen(vm: AppVM, nav: Nav, host: Host) {
    val s = vm.settings
    var slot by remember { mutableStateOf("ko") }
    var mySlot by remember { mutableStateOf("ko") }
    var guide by remember { mutableStateOf(false) }
    var guideError by remember { mutableStateOf<String?>(null) }
    var fontError by remember { mutableStateOf(false) }

    val samples = remember(vm.today) {
        val t = vm.today
        listOf(
            Ev("s1", "아야나미 레이 입덕", Mode.ELAPSED, "2022-10-15", textColor = 0xFF000000),
            Ev("s2", "레이 생일", Mode.REPEAT, "2000-03-30", textColor = 0xFFFFFFFF),
            Ev("s3", "에반게리온 방영일", Mode.COUNTDOWN, "1995-10-04", textColor = 0xFFFFFFFF),
        )
    }
    val sampleBg = listOf(Color(0xFF84C2FF), Color(0xFFB385ED), Color(0xFFB3261E))
    val layout = CardLayout.decode(s.layout)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("카드 모양", { nav.back() })
            // 미리보기는 위에 고정하고, 아래 설정만 스크롤한다.
            // 견본 카드 세 장을 연회색 판 위에 쌓아 보여준다(시안: 폭 176, 카드 2:1).
            Box(Modifier.fillMaxWidth().background(Color(0xFFEFEDF3)).padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.width(176.dp).background(C.bg).padding(horizontal = if (s.sidePadding) 8.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(if (s.gapPadding) 6.dp else 0.dp),
                ) {
                    samples.forEachIndexed { i, e -> CardView(e, vm.today, s, layout, vm.lookupFor(e), null, rounded = s.roundCorners, bg = sampleBg[i]) }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                SegRow("카드 모서리", "각지게", "둥글게", s.roundCorners) { v -> vm.update { it.copy(roundCorners = v) } }
                SegRow("좌우 여백", "없음", "있음", s.sidePadding) { v -> vm.update { it.copy(sidePadding = v) } }
                SegRow("상하 여백", "없음", "있음", s.gapPadding) { v -> vm.update { it.copy(gapPadding = v) } }
                Spacer(Modifier.height(0.dp))
                }
                Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.line2))
                Text("글자 배치", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 0.dp))
                SwitchRow("개별 배치 적용", s.perLayout, { v -> vm.update { it.copy(perLayout = v) } },
                    sub = if (s.perLayout) "카드마다 배치를 다르게 설정합니다." else "모든 카드의 배치를 통일합니다.")
                if (!s.perLayout) LayoutPicker(layout) { l -> vm.update { it.copy(layout = l.encode()) } }

                Box(Modifier.fillMaxWidth().height(1.dp).background(C.line2))
                Text("글꼴", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                SwitchRow("개별 글꼴 적용", s.perFont, { v -> vm.update { it.copy(perFont = v) } },
                    sub = if (s.perFont) "카드마다 글꼴을 다르게 설정합니다." else "모든 카드의 글꼴을 통일합니다.")
                if (!s.perFont) {
                    val cur = s.defaultFonts[slot]
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("기본 글꼴", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(vm.fontName(cur) ?: "기본", fontSize = 13.sp, color = C.sub)
                        }
                        SegmentedTabs(SLOTS.map { SLOT_NAMES.getValue(it) }, SLOTS.indexOf(slot), { slot = SLOTS[it] })
                        FontChips(vm, slot, cur, { id -> vm.update { it.copy(defaultFonts = if (id == null) it.defaultFonts - slot else it.defaultFonts + (slot to id)) } },
                            trailing = { RegisterChip { guideError = null; mySlot = slot; guide = true } })
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 32.dp)) {
                    Text("내 글꼴", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    SegmentedTabs(SLOTS.map { SLOT_NAMES.getValue(it) }, SLOTS.indexOf(mySlot), { mySlot = SLOTS[it] })
                    Row(Modifier.fillMaxWidth().horizontalScrollPer(mySlot), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.fonts.filter { it.slot == mySlot }.forEach { f ->
                            Row(
                                Modifier.height(44.dp).clip(Pill).background(Color.White).border(1.dp, C.line2, Pill).padding(start = 19.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(f.name, fontSize = 15.sp, fontFamily = vm.fontFamily(f.id), maxLines = 1)
                                Box(Modifier.size(24.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { vm.removeFont(f.id) }.semantics { contentDescription2("${f.name} 지우기") }, contentAlignment = Alignment.Center) {
                                    Icon(Icons.closeBold, 16.dp, C.ink)
                                }
                            }
                        }
                        RegisterChip { guideError = null; guide = true }
                    }
                    if (fontError) Text(FONT_FAIL, fontSize = 13.sp, color = C.red)
                }
                }
            }
        }
        Toast(vm, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp))
        if (guide) FontGuideSheet(s.fonts.size, guideError, { guide = false }) {
            host.pickFont { uri, name, size ->
                val err = vm.registerFont(uri, name, size, mySlot)
                if (err == null) { guide = false; fontError = false }
                else { guideError = err; if (err == FONT_FAIL) { guide = false; fontError = true } }
            }
        }
    }
}

@Composable
fun CategoriesScreen(vm: AppVM, nav: Nav) {
    val cats = vm.settings.categories
    var newName by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("카테고리", { nav.back() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                cats.forEachIndexed { i, c ->
                    key(c) {
                        var text by remember(c) { mutableStateOf(c) }
                        fun commit() {
                            if (text == c) return
                            if (text.isBlank() || !vm.renameCategory(c, text)) { text = c; if (text.isNotBlank()) vm.flash("중복된 이름입니다.") }
                        }
                        Row(Modifier.fillMaxWidth().height(53.dp).drawLine(), verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                text, { text = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.ink), cursorBrush = SolidColor(C.ink),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit() }),
                                modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) commit() },
                            )
                            IconBtn(Icons.up, "$c 위로", { vm.moveCategory(c, -1) }, tint = if (i == 0) Color(0xFFBDB8C9) else C.ink, size = 20.dp)
                            IconBtn(Icons.down, "$c 아래로", { vm.moveCategory(c, 1) }, tint = if (i == cats.lastIndex) Color(0xFFBDB8C9) else C.ink, size = 20.dp)
                            IconBtn(Icons.trash, "$c 지우기", { deleting = c }, tint = C.red, size = 20.dp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicTextField(newName, { newName = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.ink), cursorBrush = SolidColor(C.ink),
                        modifier = Modifier.weight(1f).height(44.dp).drawBehind { drawLine(C.ink, Offset(0f, size.height - 0.5.dp.toPx()), Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx()) },
                        decorationBox = { inner -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { if (newName.isEmpty()) Text("새 카테고리 이름", fontSize = 15.sp, color = C.sub.copy(alpha = 0.8f)); inner() } })
                    val can = newName.isNotBlank()
                    Box(Modifier.width(70.dp).height(44.dp).alpha(if (can) 1f else 0.4f).clip(Pill).background(C.ink).clickable(enabled = can) {
                        if (vm.addCategory(newName)) newName = "" else vm.flash("중복된 이름입니다.")
                    }, contentAlignment = Alignment.Center) { Text("추가", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                }
            }
        }
        Toast(vm, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp))
        deleting?.let { c ->
            ConfirmSheet("'$c' 카테고리를 삭제할까요?", "삭제", true, { deleting = null }) { vm.deleteCategory(c); deleting = null }
        }
    }
}

@Composable
fun TimePickScreen(vm: AppVM, nav: Nav) {
    val s = vm.settings
    val pm = s.notiHour >= 12
    val h12 = if (s.notiHour % 12 == 0) 12 else s.notiHour % 12
    fun set(pm: Boolean, h12: Int, m: Int) { vm.update { it.copy(notiHour = (h12 % 12) + if (pm) 12 else 0, notiMinute = m) } }
    Column(Modifier.fillMaxSize()) {
        TopBar("알림 시간 선택", { nav.back() })
        // 화면은 스크롤하지 않고, 오전/오후·시·분 열만 따로 스크롤한다.
        Column(Modifier.weight(1f).padding(horizontal = 24.dp)) {
            Text(
                (if (pm) "오후 " else "오전 ") + h12 + ":" + "%02d".format(s.notiMinute), fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = (-0.68).sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 29.dp, bottom = 36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                TimeColumn(listOf("오전", "오후"), if (pm) 1 else 0, Modifier.weight(1f)) { i -> set(i == 1, h12, s.notiMinute) }
                // 시안과 같이 12, 1, 2 … 11 순서
                TimeColumn((0..11).map { "${if (it == 0) 12 else it}" }, h12 % 12, Modifier.weight(1f)) { i -> set(pm, if (i == 0) 12 else i, s.notiMinute) }
                TimeColumn((0..55 step 5).map { "%02d".format(it) }, s.notiMinute / 5, Modifier.weight(1f)) { i -> set(pm, h12, i * 5) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * 휠: 검은 알약은 열 가운데에 고정돼 있고, 숫자(글자)만 위아래로 움직인다.
 * 멈추면 가운데에 온 값으로 맞춰지고 그 값이 선택된다. 값을 눌러도 가운데로 와서 선택된다.
 */
@Composable
private fun TimeColumn(items: List<String>, selected: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val state = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pitch = with(density) { 52.dp.toPx() } // 알약 높이 48dp + 간격 4dp
    val centered by remember(items.size, pitch) { derivedStateOf { (state.value / pitch).roundToInt().coerceIn(0, items.lastIndex) } }
    val curSelected by rememberUpdatedState(selected)
    val curPick by rememberUpdatedState(onPick)
    LaunchedEffect(Unit) {
        state.scrollTo((selected * pitch).roundToInt())
        snapshotFlow { state.isScrollInProgress }.collect { moving ->
            if (!moving) {
                val i = centered
                state.animateScrollTo((i * pitch).roundToInt())
                if (i != curSelected) curPick(i)
            }
        }
    }
    Box(modifier.height(300.dp)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(48.dp).clip(Pill).background(C.ink))
        Column(
            Modifier.verticalScroll(state).padding(vertical = 126.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEachIndexed { i, t ->
                val on = i == centered
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(Pill)
                        .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) {
                            scope.launch { state.animateScrollTo((i * pitch).roundToInt()) }
                            curPick(i)
                        },
                    contentAlignment = Alignment.Center,
                ) { Text(t, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) Color.White else C.sub) }
            }
        }
    }
}
