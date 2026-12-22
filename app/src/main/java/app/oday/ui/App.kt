package app.oday.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.oday.AppVM

sealed interface Screen {
    data object Home : Screen
    data object Timeline : Screen
    data object Settings : Screen
    data class Detail(val id: String) : Screen
    data class Edit(val id: String, val isNew: Boolean) : Screen
    data object CardLook : Screen
    data object Categories : Screen
    data object TimePick : Screen
    data object Version : Screen
    data object Licenses : Screen
}

class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = stack.last()
    fun go(s: Screen) { stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    /** 하단 탭: 탭끼리 옮길 때는 쌓지 않고 바꾼다. */
    fun tab(s: Screen) { stack.clear(); stack.add(s) }
    fun home() { stack.clear(); stack.add(Screen.Home) }
}

@Composable
fun ODayApp(vm: AppVM, onSaveImages: (List<app.oday.data.Ev>) -> Unit, onShare: (app.oday.data.Ev) -> Unit, pickPhoto: ((String?) -> Unit) -> Unit, host: Host, goTo: String? = null, onWent: () -> Unit = {}) {
    val nav = remember { Nav() }
    LaunchedEffect(goTo) {
        if (goTo == "version") { nav.tab(Screen.Settings); nav.go(Screen.Version) }
        // 기념일 알림을 누르면 그 기념일의 상세 화면을 연다. 이미 지운 기념일이면 홈에 둔다.
        if (goTo != null && goTo.startsWith("event:")) {
            val id = goTo.removePrefix("event:")
            nav.home()
            if (vm.find(id) != null) nav.go(Screen.Detail(id))
        }
        if (goTo != null) onWent()
    }
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
    LaunchedEffect(Unit) { vm.refreshToday() }
    Box(Modifier.fillMaxSize().background(C.bg)) {
        when (val s = nav.current) {
            Screen.Home -> HomeScreen(vm, nav, onSaveImages)
            Screen.Timeline -> TimelineScreen(vm, nav)
            Screen.Settings -> SettingsScreen(vm, nav, host)
            is Screen.Detail -> DetailScreen(vm, nav, s.id, onSaveImages, onShare)
            is Screen.Edit -> EditScreen(vm, nav, s.id, s.isNew, pickPhoto, host)
            Screen.CardLook -> CardLookScreen(vm, nav, host)
            Screen.Categories -> CategoriesScreen(vm, nav)
            Screen.TimePick -> TimePickScreen(vm, nav)
            Screen.Version -> VersionScreen(vm, nav, host)
            Screen.Licenses -> LicensesScreen(nav)
        }
        vm.notice?.let { CenterNotice(it) { vm.notice = null } }
    }
}

/** 화면 가운데에 뜨는 안내 창. 글자와 확인 버튼 하나. */
@Composable
fun CenterNotice(text: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x73141218)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth().background(C.bg).clickable(enabled = false) {}.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(text, fontSize = 16.sp, lineHeight = 24.sp, color = C.ink)
            Box(Modifier.fillMaxWidth().height(52.dp).clip(Pill).background(C.ink).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Text("확인", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

/** 파일 고르기, 권한 같은 안드로이드 쪽 동작을 화면에 넘겨 주는 창구. */
interface Host {
    fun pickFont(onPicked: (android.net.Uri, String, Long) -> Unit)
    fun pickBackup(onPicked: (String?) -> Unit)
    fun saveBackup(text: String, onDone: (Boolean) -> Unit)
    fun openUrl(url: String)
    fun sendMail(subject: String, body: String)
    fun requestBatteryExemption()
    fun isBatteryExempt(): Boolean
    fun requestNotificationPermission()
    fun versionName(): String
    fun installApk(file: java.io.File)
    /** '출처를 알 수 없는 앱 설치'가 허용돼 있는지. */
    fun canInstallApks(): Boolean
    /** 허용 설정 화면을 열고, 돌아오면 허용 여부를 알려 준다. */
    fun requestInstallPermission(onResult: (Boolean) -> Unit)
}

@Composable
fun BottomNav(nav: Nav, selected: Screen) {
    Row(
        Modifier.fillMaxWidth().background(C.bg).drawBehind { drawLine(C.line, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1f) }
            .navigationBarsPadding().padding(horizontal = 24.dp, vertical = 6.dp),
    ) {
        @Composable fun Item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, target: Screen) {
            val on = selected == target
            Column(
                Modifier.weight(1f).heightIn(min = 56.dp).clickable { if (!on) nav.tab(target) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, 24.dp, if (on) C.ink else C.sub)
                Text(label, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) C.ink else C.sub)
            }
        }
        Item("홈", Icons.home, Screen.Home)
        Item("타임라인", Icons.timeline, Screen.Timeline)
        Item("설정", Icons.gear, Screen.Settings)
    }
}

@Composable
fun CategoryTabs(categories: List<String>, selected: String?, onSelect: (String?) -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).drawBehind { drawLine(C.line, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f) }
            .padding(start = 12.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).fillMaxHeight().horizontalScrollCompat()) {
            @Composable fun Tab(label: String, on: Boolean, click: () -> Unit) {
                Box(
                    Modifier.fillMaxHeight().clickable(onClick = click).padding(horizontal = 12.dp)
                        .drawBehind { if (on) drawLine(C.ink, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 2.dp.toPx()) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) C.ink else C.sub, maxLines = 1)
                }
            }
            Tab("전체", selected == null) { onSelect(null) }
            categories.forEach { c -> Tab(c, selected == c) { onSelect(c) } }
        }
        trailing()
    }
}

fun Modifier.horizontalScrollCompat(): Modifier = this.then(Modifier.horizontalScroll2())
