package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import app.oday.AppVM
import app.oday.core.Timeline
import app.oday.core.TimelineRow
import kotlinx.coroutines.launch
import java.time.LocalDate

const val INITIAL_HORIZON = 1100L
const val MAX_HORIZON = 36500L

/** 아래로 내려 끝이 가까워지면 더 먼 날까지 행을 만들어 끝없이 이어지게 한다. */
@Composable
fun GrowOnScroll(state: LazyListState, itemCount: Int, onNearEnd: () -> Unit) {
    val cb by rememberUpdatedState(onNearEnd)
    LaunchedEffect(state, itemCount) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { if (it >= 0 && it >= itemCount - 6) cb() }
    }
}

/** 목록 한 줄: 오늘 줄이거나 기념일 줄. */
sealed interface TlItem { val date: LocalDate }
data class TlToday(override val date: LocalDate) : TlItem
data class TlRow(val row: TimelineRow) : TlItem { override val date: LocalDate get() = row.date }

fun buildItems(rows: List<TimelineRow>, today: LocalDate, withToday: Boolean): List<TlItem> {
    val items = ArrayList<TlItem>(rows.map { TlRow(it) })
    if (withToday) {
        val i = items.indexOfFirst { !it.date.isBefore(today) }.let { if (it < 0) items.size else it }
        items.add(i, TlToday(today))
    }
    return items
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TimelineScreen(vm: AppVM, nav: Nav) {
    val tab = vm.timelineTab.takeIf { it == null || it in vm.settings.categories }
    var horizon by remember { mutableLongStateOf(INITIAL_HORIZON) }
    val rows = remember(vm.events, vm.settings, vm.today, tab, horizon) {
        Timeline.rows(vm.visible(tab), vm.settings, vm.today, horizonDays = horizon)
    }
    val items = remember(rows, vm.today) { buildItems(rows, vm.today, true) }
    val todayIndex = items.indexOfFirst { it is TlToday }
    // 처음부터 오늘 줄에서 시작해, 지난 목록이 잠깐 보였다 사라지지 않게 한다. 탭을 바꾸면 새 목록으로 다시 시작한다.
    val state = remember(tab) { LazyListState(firstVisibleItemIndex = todayIndex.coerceAtLeast(0)) }
    val scope = rememberCoroutineScope()
    PreloadPhotos(vm, vm.visible(tab) + vm.events) // 탭을 바꿀 때 사진이 비어 보이지 않게 미리 읽어 둔다
    LaunchedEffect(tab, vm.events.size) { if (todayIndex >= 0) state.scrollToItem(todayIndex) }
    GrowOnScroll(state, items.size) { if (horizon < MAX_HORIZON) horizon += INITIAL_HORIZON }

    Column(Modifier.fillMaxSize()) {
        TopBar("타임라인") { if (vm.events.isNotEmpty()) IconBtn(Icons.target, "오늘로", { scope.launch { state.animateScrollToItem(todayIndex.coerceAtLeast(0)) } }) }
        // 탭 줄(선택 표시 포함)이 타임라인 세로선 위에 그려지게 한다.
        Box(Modifier.zIndex(1f)) { CategoryTabs(vm.settings.categories, tab, { vm.timelineTab = it }) }
        if (vm.events.isEmpty()) {
            EmptyState(Modifier.weight(1f).fillMaxWidth())
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                TimelineList(vm, nav, items, state, snapCenter = false)
            }
        }
        BottomNav(nav, Screen.Timeline)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TimelineList(vm: AppVM, nav: Nav, items: List<TlItem>, state: LazyListState, snapCenter: Boolean, modifier: Modifier = Modifier, detail: Boolean = false) {
    val fling = if (snapCenter) rememberSnapFlingBehavior(state, snapPosition = SnapPosition.Center) else androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior()
    val pad = if (detail) 24.dp else 16.dp
    LazyColumn(modifier.fillMaxSize(), state = state, flingBehavior = fling, contentPadding = PaddingValues(start = pad, end = pad, top = 0.dp)) {
        itemsIndexed(items) { _, it ->
            when (it) {
                is TlToday -> TodayRow(it.date, detail)
                is TlRow -> TimelineRowView(vm, nav, it.row, vm.today, detail)
            }
        }
    }
}

private val AxisLine = Color(0xFFBDB8C9)

/** 날짜 칸(폭 48, 오른쪽 맞춤): "10.28" 위에 연도. */
@Composable
private fun DateCol(date: LocalDate) {
    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.End) {
        Text("%02d.%02d".format(date.monthValue, date.dayOfMonth), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = C.ink)
        Text("${date.year}", fontSize = 12.sp, lineHeight = 16.sp, color = C.sub)
    }
}

/** 세로선(폭 2)과 점. 점은 배경색 속을 비우고 2dp 테두리, 오늘은 16dp로 꽉 채운다. */
@Composable
private fun Axis(today: Boolean) {
    Box(Modifier.width(12.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(AxisLine))
        if (today) Box(Modifier.requiredSize(16.dp).clip(CircleShape).background(C.ink))
        else Box(Modifier.size(12.dp).clip(CircleShape).background(C.bg).border(2.dp, C.ink, CircleShape))
    }
}

@Composable
fun TodayRow(date: LocalDate, detail: Boolean) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("오늘", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.ink, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
        Box(Modifier.width(12.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(AxisLine))
            Box(Modifier.requiredSize(16.dp).clip(CircleShape).background(C.ink))
        }
        Box(Modifier.height(28.dp).background(C.ink).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text("%d.%02d.%02d".format(date.year, date.monthValue, date.dayOfMonth), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Box(Modifier.weight(1f).height(2.dp).background(C.ink))
    }
}

@Composable
fun TimelineRowView(vm: AppVM, nav: Nav, row: TimelineRow, today: LocalDate, detail: Boolean) {
    val ev = vm.find(row.eventId) ?: return
    val past = row.date.isBefore(today)
    val photo = eventPhoto(vm, ev)
    // 타임라인의 글자는 기념일에 고른 글꼴을 쓰지 않고 시스템 글꼴로 통일한다.
    Row(
        Modifier.fillMaxWidth().height(if (detail) 56.dp else 68.dp).alpha(if (past) 0.42f else 1f).clickable(enabled = !detail) { nav.go(Screen.Detail(ev.id)) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DateCol(row.date)
        Axis(false)
        if (detail) {
            Text(row.sub ?: ev.title.ifBlank { "제목 없음" }, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = C.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        } else {
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.bg).then(if (photo == null) Modifier.border(1.dp, C.line2, CircleShape) else Modifier)) {
                if (photo != null) CroppedPhoto(photo, ev, Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f)) {
                Text(ev.title.ifBlank { "제목 없음" }, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = C.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (row.sub != null) Text(row.sub, fontSize = 12.sp, lineHeight = 17.sp, color = C.sub)
            }
        }
    }
}
