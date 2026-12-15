package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import app.oday.AppVM
import app.oday.core.DDay
import app.oday.core.Timeline
import app.oday.data.Ev

@Composable
fun DetailScreen(vm: AppVM, nav: Nav, id: String, onSaveImages: (List<Ev>) -> Unit, onShare: (Ev) -> Unit) {
    val ev = vm.find(id)
    if (ev == null) { LaunchedEffect(Unit) { nav.back() }; return }
    // 처음 들어오면 반투명 버튼이 보이고, 일러스트 밖을 만지면 사라진다. 일러스트를 누르면 다시 나타나거나 사라진다.
    var selected by remember(id) { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val photo = eventPhoto(vm, ev)
    val look = vm.lookupFor(ev)
    var horizon by remember { mutableLongStateOf(INITIAL_HORIZON) }
    val rows = remember(vm.events, vm.settings, vm.today, id, horizon) { Timeline.rows(vm.events, vm.settings, vm.today, only = id, horizonDays = horizon) }
    val items = remember(rows, vm.today) { buildItems(rows, vm.today, true) }
    val todayIndex = items.indexOfFirst { it is TlToday }
    // 처음부터 오늘 줄에서 시작해, 지난 목록이 잠깐 보였다 사라지지 않게 한다.
    val state = remember(id) { androidx.compose.foundation.lazy.LazyListState(firstVisibleItemIndex = todayIndex.coerceAtLeast(0)) }
    LaunchedEffect(id) { if (todayIndex >= 0) state.scrollToItem(todayIndex) }
    GrowOnScroll(state, items.size) { if (horizon < MAX_HORIZON) horizon += INITIAL_HORIZON }

    Column(Modifier.fillMaxSize()) {
        // 상단 바는 없다. 사진만 화면 너비를 채운다.
        Box(Modifier.fillMaxWidth().aspectRatio(2f).background(C.bg).then(if (photo == null) Modifier.border(1.dp, C.line2) else Modifier)) {
            // 사진 부분만 누를 수 있는 층으로 두어, 아래의 제목 줄이 이 누르기에 묶이지 않게 한다.
            Box(Modifier.matchParentSize().clickable { selected = !selected; menu = false }) {
                if (photo != null) CroppedPhoto(photo, ev, Modifier.fillMaxSize())
            }
            if (selected) {
                Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp).size(44.dp).clip(CircleShape).background(Color(0x8C14121A)).testTag("detail_close").clickable { nav.back() }, contentAlignment = Alignment.Center) { Icon(Icons.close, 22.dp, Color.White) }
                Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0x8C14121A)).clickable { menu = true }, contentAlignment = Alignment.Center) { Icon(Icons.dots, 22.dp, Color.White) }
                    DropdownMenu(menu, { menu = false }, containerColor = C.bg, shadowElevation = 0.dp, tonalElevation = 0.dp) {
                        MenuItem("편집", Icons.pencil) { menu = false; nav.go(Screen.Edit(id, false)) }
                        MenuItem("이미지로 저장", Icons.download) { menu = false; onSaveImages(listOf(ev)) }
                        MenuItem("공유", Icons.share) { menu = false; onShare(ev) }
                        MenuItem("삭제", Icons.trash, C.red) { menu = false; confirm = true }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().zIndex(1f).drawWithLine().pointerInput(Unit) { detectTapGestures { selected = false; menu = false } }.padding(horizontal = 20.dp, vertical = 14.dp), // 아래 선이 타임라인 세로선 위에 그려진다
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(ev.title.ifBlank { "제목 없음" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontFamily = look.ko(ev.fonts["ko"]))
            // D 숫자와 날짜는 오른쪽 끝에 맞춘다.
            Column(horizontalAlignment = Alignment.End) {
                Text(DDay.label(ev.mode, ev.localDate, ev.countFirstDay, vm.today), fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.testTag("detail_d"), fontFamily = look.en(ev.fonts["en"]) ?: look.ko(ev.fonts["ko"]))
                Text(DDay.dateLine(ev.mode, ev.localDate), fontSize = 13.sp, color = C.sub, textAlign = TextAlign.End, modifier = Modifier.testTag("detail_date"))
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().navigationBarsPadding().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.type == PointerEventType.Press) { selected = false; menu = false }
                    }
                }
            },
        ) {
            TimelineList(vm, nav, items, state, snapCenter = false, detail = true)
        }
    }
    if (confirm) ConfirmSheet("기념일을 삭제할까요?", "삭제", true, { confirm = false }) {
        vm.delete(setOf(id)); confirm = false; nav.home(); vm.flash("삭제 완료")
    }
}

@Composable
private fun MenuItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color = C.ink, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 14.sp, color = color) },
        leadingIcon = { Icon(icon, 20.dp, color) },
        onClick = onClick,
    )
}
