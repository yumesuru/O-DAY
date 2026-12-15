package app.oday.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.oday.AppVM
import app.oday.update.REPO_URL
import app.oday.update.Release
import app.oday.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 업데이트를 누르면 내려받기 전에 '출처를 알 수 없는 앱 설치' 허용부터 확인한다. */
internal fun beginUpdate(host: Host, notice: (String) -> Unit, go: () -> Unit, denied: (String) -> Unit) {
    if (host.canInstallApks()) { go(); return }
    notice("업데이트를 설치하려면 '출처를 알 수 없는 앱 설치'를 허용해 주세요.")
    host.requestInstallPermission { ok ->
        if (ok) go() else denied("설치 허용이 없어 업데이트를 시작하지 않았습니다. 허용한 뒤 다시 눌러 주세요.")
    }
}

private sealed interface Check {
    data object Loading : Check
    data object Failed : Check
    data class Done(val releases: List<Release>) : Check
}

@Composable
fun VersionScreen(vm: AppVM, nav: Nav, host: Host) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = host.versionName()
    var check by remember { mutableStateOf<Check>(Check.Loading) }
    var progress by remember { mutableStateOf<Int?>(null) } // null이면 내려받는 중이 아님
    var cancel by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        check = try { Check.Done(withContext(Dispatchers.IO) { Updater.fetchReleases() }) } catch (e: Exception) { Check.Failed }
    }
    val releases = (check as? Check.Done)?.releases.orEmpty()
    val latest = releases.firstOrNull()
    val canUpdate = latest != null && Updater.isNewer(latest.version, current) && latest.apkUrl != null

    fun startDownload(r: Release) {
        error = null; cancel = false; progress = 0
        scope.launch {
            val dest = File(File(ctx.cacheDir, "updates").also { it.mkdirs() }, "O-DAY-${r.version}.apk")
            val ok = try {
                withContext(Dispatchers.IO) { Updater.download(r.apkUrl!!, dest, { p -> progress = p }, { cancel }) }
            } catch (e: Exception) { error = "다운로드에 실패했습니다. 인터넷 연결을 확인한 뒤 다시 시도해 주세요."; progress = null; return@launch }
            progress = null
            if (ok) host.installApk(dest)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("버전", { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(96.dp)
                Text("O-DAY", fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = 0.44.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                Text(current, fontSize = 15.sp, lineHeight = 19.sp, color = C.sub, modifier = Modifier.padding(top = 4.dp))
                when {
                    progress != null -> Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("다운로드 중", fontSize = 14.sp, fontWeight = FontWeight.Bold); Text("${progress}%", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.fillMaxWidth().height(8.dp).background(C.line2)) {
                            Box(Modifier.fillMaxWidth((progress ?: 0) / 100f).fillMaxHeight().background(C.ink))
                        }
                        Box(Modifier.align(Alignment.CenterHorizontally).height(44.dp).clip(Pill).border(1.dp, C.ink, Pill).clickable { cancel = true }.padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                            Text("취소", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    canUpdate -> Row(
                        Modifier.padding(top = 16.dp).height(40.dp).clip(Pill).background(C.ink).clickable { beginUpdate(host, { vm.flash(it) }, { startDownload(latest!!) }) { error = it } }.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.download, 18.dp, Color.White)
                        Text("${latest!!.version}으로 업데이트", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    check == Check.Failed -> Text("새 버전을 확인하지 못했습니다.", fontSize = 13.sp, color = C.sub, modifier = Modifier.padding(top = 8.dp))
                    check is Check.Done && !canUpdate -> Text("최신 버전입니다.", fontSize = 13.sp, color = C.sub, modifier = Modifier.padding(top = 8.dp))
                }
                if (error != null) Text(error!!, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.red, modifier = Modifier.padding(top = 8.dp))
            }

            H2("업데이트 내역")
            // 앱을 막 내놓은 때에는 릴리스가 없어도 현재 버전 한 줄은 보여준다.
            val list = releases.ifEmpty { listOf(Release(current, "", listOf("O-DAY 출시"), null, 0)) }
            val shown = if (expanded) list else list.take(3)
            shown.forEach { r ->
                Column(Modifier.fillMaxWidth().drawLine().padding(top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(r.version, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(r.date, fontSize = 13.sp, color = C.sub)
                    }
                    r.notes.forEach { Text(it, fontSize = 14.sp, lineHeight = 22.sp, color = C.ink) }
                }
            }
            if (list.size > 3) Row(
                Modifier.fillMaxWidth().height(53.dp).clickable { expanded = !expanded }.drawLine(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Text(if (expanded) "접기" else "이전 내역 ${list.size - 3}개 더 보기", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Icon(if (expanded) Icons.up else Icons.down, 16.dp, C.ink)
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 24.dp).heightIn(min = 53.dp).clickable { host.openUrl(REPO_URL) }.drawLine(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("기여하기", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Icon(Icons.github, 20.dp, C.ink)
                Icon(Icons.external, 16.dp, C.sub)
            }
        }
    }
}

private class LicenseData(val sections: List<Pair<String, List<Pair<String, String>>>>, val folds: List<Pair<String, String>>)

private fun parseLicenses(text: String): LicenseData {
    val sections = mutableListOf<Pair<String, MutableList<Pair<String, String>>>>()
    val folds = mutableListOf<Pair<String, StringBuilder>>()
    for (line in text.lines()) {
        when {
            line.startsWith("## ") -> sections.add(line.removePrefix("## ") to mutableListOf())
            line.startsWith("=== ") -> folds.add(line.removePrefix("=== ") to StringBuilder())
            folds.isNotEmpty() -> folds.last().second.appendLine(line)
            sections.isNotEmpty() && '\t' in line -> sections.last().second.add(line.substringBefore('\t') to line.substringAfter('\t'))
        }
    }
    return LicenseData(sections, folds.map { it.first to it.second.toString().trim() })
}

@Composable
fun LicensesScreen(nav: Nav) {
    val ctx = LocalContext.current
    val data = remember { parseLicenses(ctx.assets.open("licenses.txt").bufferedReader().readText()) }
    var open by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("오픈소스 라이선스", { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            data.sections.forEachIndexed { si, (title, rows) ->
                H2(title, top = if (si == 0) 0 else 28)
                rows.forEach { (name, lic) ->
                    Row(Modifier.fillMaxWidth().height(49.dp).drawLine(), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)); Text(lic, fontSize = 13.sp, color = C.sub)
                    }
                }
            }
            H2("라이선스 전문", top = 28)
            data.folds.forEach { (title, body) ->
                val on = open == title
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { open = if (on) null else title }.drawLine(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Icon(if (on) Icons.up else Icons.down, 16.dp, C.sub)
                }
                if (on) SelectionContainer {
                    Text(body, fontSize = 12.sp, lineHeight = 18.sp, color = C.sub, fontFamily = FontFamily.Default, modifier = Modifier.padding(vertical = 16.dp))
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** 앱 아이콘: 짙은 판 위에 흰 D 모양(시안의 96 격자 그대로). */
@Composable
fun AppIcon(size: androidx.compose.ui.unit.Dp) {
    val vec = remember {
        androidx.compose.ui.graphics.vector.ImageVector.Builder("icon", 96.dp, 96.dp, 96f, 96f).apply {
            addPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M0 0H96V96H0Z").toNodes(), fill = androidx.compose.ui.graphics.SolidColor(Color(0xFF1F1D26)))
            addPath(
                androidx.compose.ui.graphics.vector.PathParser().parsePathString("M30 26H44A22 22 0 0 1 44 70H30ZM39 34H44A14 14 0 0 1 44 62H39Z").toNodes(),
                fill = androidx.compose.ui.graphics.SolidColor(Color.White), pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
            )
        }.build()
    }
    Image(vec, "O-DAY 앱 아이콘", Modifier.size(size))
}
