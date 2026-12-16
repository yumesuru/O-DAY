package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.oday.AppVM
import app.oday.core.DDay
import androidx.compose.ui.semantics.semantics
import app.oday.data.Ev

/** 목록 맨 아래에 비우는 높이: + 버튼이 하단 탭 위로 올라온 만큼(버튼 56 + 간격 16). */
private val ADD_SPACE = 80.dp

@Composable
fun eventPhoto(vm: AppVM, ev: Ev) = rememberBitmap(ev.image?.let { vm.store.imageFile(it) })

/** 앞쪽 기념일의 사진부터 차례로 읽어 캐시에 둔다. */
@Composable
fun PreloadPhotos(vm: AppVM, events: List<Ev>) {
    val names = events.mapNotNull { it.image }.distinct()
    LaunchedEffect(names) {
        withContextIo { names.forEach { n -> PhotoCache.load(vm.store.imageFile(n)) } }
    }
}

@Composable
fun HomeScreen(vm: AppVM, nav: Nav, onSaveImages: (List<Ev>) -> Unit) {
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    // 직접 정렬은 '순서 바꾸기' 중에만 핸들이 보인다. 완료를 누르면 핸들이 사라지고, 앱을 다시 켜도 핸들 없이 시작한다.
    var reordering by remember { mutableStateOf(false) }
    // 아래로 스크롤하면 + 버튼을 숨기고, 위로 스크롤하면 다시 보인다.
    var addVisible by remember { mutableStateOf(true) }
    val addHider = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -2f) addVisible = false else if (available.y > 2f) addVisible = true
                return Offset.Zero
            }
        }
    }
    BackHandlerSelect(selecting) { selecting = false; picked = emptySet() }
    BackHandlerSelect(reordering && !selecting) { reordering = false }

    val tab = vm.homeTab.takeIf { it == null || it in vm.settings.categories }
    val shown = vm.sorted(vm.visible(tab))
    val s = vm.settings
    val empty = vm.events.isEmpty()

    // 직접 정렬: 오른쪽 핸들을 끌어 순서를 바꾼다. 끄는 카드는 손가락을 따라가고 나머지는 자리를 비켜 준다.
    val listState = rememberLazyListState()
    val manual = vm.sort == app.oday.Sort.MANUAL && reordering && !selecting && !empty
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    fun moveDragged(id: String, dy: Float) {
        dragOffset += dy
        val infos = listState.layoutInfo.visibleItemsInfo
        val me = infos.firstOrNull { it.key == id } ?: return
        val center = me.offset + me.size / 2f + dragOffset
        val target = infos.firstOrNull { it.key != id && center > it.offset && center < it.offset + it.size } ?: return
        val ids = vm.sorted(vm.visible(vm.homeTab)).map { it.id }.toMutableList()
        val from = ids.indexOf(id); val to = ids.indexOf(target.key as? String)
        if (from < 0 || to < 0) return
        val down = to > from
        val spacing = if (down) target.offset - (me.offset + me.size) else me.offset - (target.offset + target.size)
        val newOffset = if (down) me.offset + target.size + spacing else target.offset
        ids.add(to, ids.removeAt(from))
        dragOffset += me.offset - newOffset // 자리가 바뀌어도 카드는 손가락 밑에 그대로 있게 한다
        vm.reorder(ids)
    }
    // 화면 위나 아래 끝에 대고 끌면 목록이 따라 움직인다.
    LaunchedEffect(draggingId) {
        val id = draggingId ?: return@LaunchedEffect
        while (draggingId == id) {
            val info = listState.layoutInfo
            val me = info.visibleItemsInfo.firstOrNull { it.key == id }
            if (me != null) {
                val top = me.offset + dragOffset; val bottom = top + me.size
                val dy = when {
                    top < info.viewportStartOffset + 24 -> -14f
                    bottom > info.viewportEndOffset - 24 -> 14f
                    else -> 0f
                }
                if (dy != 0f) { dragOffset += listState.scrollBy(dy); moveDragged(id, 0f) }
            }
            delay(16)
        }
    }
    // 홈에 들어오면 사진을 미리 읽어 둔다. 지금 탭의 사진을 먼저, 나머지 탭의 사진을 뒤이어 읽어 탭을 바꿀 때 빈 카드가 보이지 않게 한다.
    PreloadPhotos(vm, shown + vm.events)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selecting) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(68.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBtn(Icons.close, "취소", { selecting = false; picked = emptySet() })
                    Text(if (picked.isEmpty()) "선택" else "${picked.size}개 선택", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    Box(Modifier.height(44.dp).clickable {
                        picked = if (picked.containsAll(shown.map { it.id }) && shown.isNotEmpty()) picked - shown.map { it.id }.toSet() else picked + shown.map { it.id }
                    }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Text(if (picked.containsAll(shown.map { it.id }) && shown.isNotEmpty()) "선택 해제" else "모두 선택", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            } else if (manual) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(68.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("순서 바꾸기", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Box(Modifier.height(44.dp).clickable { reordering = false }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Text("완료", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            } else {
                TopBar("기념일") {
                    if (!empty) {
                        // 누르면 바뀔 보기 방식의 아이콘을 보여 준다. 지금 리스트형이면 카드 아이콘, 카드형이면 리스트 아이콘.
                        IconBtn(if (s.cardListView) Icons.cards else Icons.list, if (s.cardListView) "카드형으로 보기" else "리스트형으로 보기", { vm.update { it.copy(cardListView = !it.cardListView) } }, size = 22.dp)
                        Box {
                            IconBtn(Icons.sort, "정렬: ${vm.sort.label}", { sortOpen = true }, size = 22.dp)
                            DropdownMenu(sortOpen, { sortOpen = false }, containerColor = C.bg, shadowElevation = 0.dp, tonalElevation = 0.dp) {
                                app.oday.Sort.values().forEach { so ->
                                    DropdownMenuItem(
                                        text = { Text(so.label, fontSize = 14.sp, fontWeight = if (so == vm.sort) FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { vm.sort = so; reordering = so == app.oday.Sort.MANUAL; sortOpen = false },
                                    )
                                }
                            }
                        }
                        IconBtn(Icons.checkCircle, "선택", { selecting = true }, size = 22.dp)
                    }
                }
            }
            CategoryTabs(s.categories, tab, { vm.homeTab = it })
            if (empty) {
                EmptyState(Modifier.weight(1f).fillMaxWidth())
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().nestedScroll(addHider),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(if (s.gapPadding && !s.cardListView) 12.dp else 0.dp),
                    contentPadding = PaddingValues(
                        start = if (s.sidePadding && !s.cardListView) 16.dp else 0.dp,
                        end = if (s.sidePadding && !s.cardListView) 16.dp else 0.dp,
                        // 탭 밑줄과 첫 카드가 맞닿지 않도록 (모서리·여백·간격 중 하나라도 켜져 있을 때)
                        top = if (!s.cardListView && (s.roundCorners || s.sidePadding || s.gapPadding)) 12.dp else 0.dp,
                        // 맨 아래 기념일이 + 버튼에 가리지 않도록 버튼 높이만큼 비운다(고르는 중에는 버튼이 없다)
                        bottom = if (selecting) 0.dp else ADD_SPACE,
                    ),
                ) {
                    items(shown, key = { it.id }) { ev ->
                        val on = ev.id in picked
                        val dimmed = selecting && picked.isNotEmpty() && !on
                        val click = {
                            if (selecting) picked = if (on) picked - ev.id else picked + ev.id
                            else nav.go(Screen.Detail(ev.id))
                        }
                        val dragging = ev.id == draggingId
                        val handle: (@Composable (Modifier, Boolean) -> Unit)? = if (!manual) null else { m, onPhoto ->
                            DragHandle(
                                m, onPhoto,
                                onStart = { draggingId = ev.id; dragOffset = 0f },
                                onMove = { dy -> moveDragged(ev.id, dy) },
                                onEnd = { draggingId = null; dragOffset = 0f },
                            )
                        }
                        val place = if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset; scaleX = 1.02f; scaleY = 1.02f; shadowElevation = 24f } else Modifier.animateItem()
                        Box(place) {
                            if (s.cardListView) EventRow(vm, ev, on, selecting, dimmed, click, handle)
                            else Box(Modifier.clickable(onClick = click)) {
                                CardView(ev, vm.today, s, vm.layoutOf(ev), vm.lookupFor(ev), eventPhoto(vm, ev), rounded = s.roundCorners)
                                if (dimmed) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)))
                                if (selecting) SelectDot(on, Modifier.align(Alignment.TopEnd).padding(12.dp))
                                handle?.invoke(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp), true)
                            }
                        }
                    }
                }
            }
            if (selecting) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(48.dp).clickable(enabled = picked.isNotEmpty()) { confirmDelete = true }, contentAlignment = Alignment.CenterStart) {
                        Text("삭제" + if (picked.isNotEmpty()) " (${picked.size})" else "", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = C.red, modifier = Modifier.alpha(if (picked.isEmpty()) 0.4f else 1f))
                    }
                    Box(Modifier.weight(1f).height(48.dp).clickable(enabled = picked.isNotEmpty()) {
                        onSaveImages(shown.filter { it.id in picked })
                        selecting = false; picked = emptySet()
                    }, contentAlignment = Alignment.CenterEnd) {
                        Text("이미지로 저장" + if (picked.isNotEmpty()) " (${picked.size})" else "", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.alpha(if (picked.isEmpty()) 0.4f else 1f))
                    }
                }
            } else BottomNav(nav, Screen.Home)
        }
        AnimatedVisibility(
            visible = !selecting && addVisible,
            modifier = Modifier.align(Alignment.BottomEnd),
            enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Box(
                Modifier.navigationBarsPadding().padding(end = 20.dp, bottom = 84.dp + if (vm.toast != null) 56.dp else 0.dp)
                    .size(56.dp).clip(CircleShape).background(C.ink)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "기념일 추가") {
                        val e = vm.newEvent(); nav.go(Screen.Edit(e.id, true))
                    }.semantics { contentDescription2("기념일 추가") }, contentAlignment = Alignment.Center,
            ) { Icon(Icons.plus, 28.dp, Color.White) }
        }
        Toast(vm, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 77.dp))
        if (confirmDelete) ConfirmSheet("${picked.size}개 기념일을 삭제할까요?", "삭제", true, { confirmDelete = false }) {
            vm.delete(picked); picked = emptySet(); selecting = false; confirmDelete = false; vm.flash("삭제 완료")
        }
    }
}

@Composable
fun BackHandlerSelect(on: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled = on, onBack = onBack)

@Composable
fun SelectDot(on: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(28.dp).clip(CircleShape).background(if (on) C.ink else Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
        if (on) Icon(Icons.check, 18.dp, Color.White)
    }
}

@Composable
fun EventRow(vm: AppVM, ev: Ev, on: Boolean, selecting: Boolean, dimmed: Boolean, onClick: () -> Unit, handle: (@Composable (Modifier, Boolean) -> Unit)? = null) {
    val photo = eventPhoto(vm, ev)
    val look = vm.lookupFor(ev)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).drawWithLine().padding(horizontal = 24.dp, vertical = 12.dp).alpha(if (dimmed) 0.4f else 1f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(C.bg).then(if (photo == null) Modifier.border(1.dp, C.line2, CircleShape) else Modifier)) {
            if (photo != null) CroppedPhoto(photo, ev, Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            // 카드와 같게, 제목은 글자 종류별 글꼴(한글, 영문, 가나, 한자), 날짜는 한글 글꼴, D 숫자는 영문 글꼴(없으면 한글 글꼴)을 쓴다.
            val ko = look.ko(ev.fonts["ko"])
            val scripts = ScriptFonts(ko, look.en(ev.fonts["en"]) ?: ko, look.ja(ev.fonts["ja"]), look.han(ev.fonts["han"]))
            Text(scriptRuns(ev.title.ifBlank { "제목 없음" }, scripts), fontSize = (LIST_TEXT_SP * listFontScale(vm.fontIdFor(ev, "ko"))).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = ko)
            Text(DDay.dateLine(ev.mode, ev.localDate), fontSize = 12.sp, color = C.sub, fontFamily = ko)
        }
        Text(DDay.label(ev.mode, ev.localDate, ev.countFirstDay, vm.today), fontSize = (LIST_TEXT_SP * listFontScale(vm.fontIdFor(ev, "en") ?: vm.fontIdFor(ev, "ko"))).sp, fontWeight = FontWeight.Bold, fontFamily = look.en(ev.fonts["en"]) ?: look.ko(ev.fonts["ko"]))
        if (selecting) SelectDot(on)
        handle?.invoke(Modifier, false)
    }
}

/** 리스트 보기의 제목과 D+N 글자 크기(sp). 둘을 같게 두고, 기념일마다 정한 크기는 따르지 않는다(글꼴만 따른다). */
const val LIST_TEXT_SP = 14

/** 글꼴마다 같은 크기에서 글자가 작게 보이는 정도가 달라, 눈에 띄게 작은 글꼴은 리스트에서 키워 크기를 맞춘다.
 *  나눔펜은 글자 높이가 다른 글꼴의 약 0.62배(한글 0.57em 대 0.87~0.92em)라서 1.5배로 키운다. */
fun listFontScale(fontId: String?): Float = when (fontId) { "pen" -> 1.5f; else -> 1f }

/** 직접 정렬의 순서 바꾸기 핸들. [onPhoto]가 true면 사진 위에 놓이므로 어두운 원 위에 흰 아이콘으로 그린다. */
@Composable
fun DragHandle(modifier: Modifier, onPhoto: Boolean, onStart: () -> Unit, onMove: (Float) -> Unit, onEnd: () -> Unit) {
    Box(
        modifier.size(48.dp).pointerInput(Unit) {
            detectDragGestures(onDragStart = { onStart() }, onDrag = { change, d -> change.consume(); onMove(d.y) }, onDragEnd = onEnd, onDragCancel = onEnd)
        }.semantics { contentDescription2("순서 바꾸기") },
        contentAlignment = Alignment.Center,
    ) {
        if (onPhoto) Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) { Icon(Icons.drag, 22.dp, Color.White) }
        else Icon(Icons.drag, 24.dp, C.sub)
    }
}

@Composable
fun Toast(vm: AppVM, modifier: Modifier = Modifier) {
    val t = vm.toast ?: return
    Row(
        modifier.padding(horizontal = 24.dp).fillMaxWidth().height(48.dp).background(C.ink),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) { Text(t, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White) }
}

/** 아래에서 올라오는 확인 창. */
@Composable
fun ConfirmSheet(text: String, confirm: String, danger: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x73141218)).clickable(onClick = onCancel), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().background(C.bg).clickable(enabled = false) {}.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).border(1.dp, C.ink, Pill).clickable(onClick = onCancel), contentAlignment = Alignment.Center) { Text("취소", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1f).height(52.dp).clip(Pill).background(if (danger) C.red else C.ink).clickable(onClick = onConfirm), contentAlignment = Alignment.Center) { Text(confirm, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            }
        }
    }
}

/** 기념일이 하나도 없을 때(시안: 빈 달력 아이콘과 한 줄 안내). */
@Composable
fun EmptyState(modifier: Modifier) {
    Column(modifier.padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.calendarEmpty, 44.dp, Color(0xFFBDB8C9))
        Text("기념일이 없습니다.", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.sub, modifier = Modifier.padding(top = 14.dp))
    }
}
