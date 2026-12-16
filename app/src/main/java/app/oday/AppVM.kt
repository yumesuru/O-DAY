package app.oday

import app.oday.update.Updater
import android.app.Application
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.AndroidViewModel
import app.oday.core.DDay
import app.oday.core.Mode
import app.oday.data.*
import app.oday.notify.Notifier
import app.oday.ui.CardLayout
import app.oday.ui.FontLookup
import java.io.File
import java.time.LocalDate
import java.util.UUID

enum class Sort(val label: String) { UPCOMING("다가오는 순"), ELAPSED("경과일 순"), RECENT("최근 추가 순"), NAME("이름 순"), MANUAL("직접 정렬") }

class AppVM(private val app: Application) : AndroidViewModel(app) {
    val store = Store(File(app.filesDir, "oday"))
    var events by mutableStateOf(store.loadEvents()); private set
    var settings by mutableStateOf(store.loadSettings()); private set
    var today by mutableStateOf(LocalDate.now()); private set

    /** 홈과 타임라인은 카테고리 탭 선택을 따로 쓴다. null은 전체. */
    var homeTab: String?
        get() = settings.homeTab?.takeIf { it in settings.categories }
        set(v) { if (v != settings.homeTab) saveSettingsOnly { it.copy(homeTab = v) } }
    var timelineTab by mutableStateOf<String?>(null)
    var sort: Sort
        get() = Sort.values().firstOrNull { it.name == settings.homeSort } ?: Sort.UPCOMING
        set(v) {
            if (v == sort) return
            // 직접 정렬로 처음 바꿀 때는 지금 보이는 순서에서 시작한다.
            val seed = if (v == Sort.MANUAL) sorted(events).map { it.id } else settings.manualOrder
            saveSettingsOnly { it.copy(homeSort = v.name, manualOrder = seed) }
        }
    /** 정렬이나 탭을 바꿀 때마다 알림을 다시 걸 필요는 없으므로 설정 파일만 저장한다. */
    private fun saveSettingsOnly(block: (Settings) -> Settings) { settings = block(settings); store.saveSettings(settings) }
    var toast by mutableStateOf<String?>(null); private set

    /** 새 버전이 있으면 설정의 버전 줄에 "업데이트" 표시를 띄운다. 앱을 켠 뒤 한 번만 확인한다. */
    var updateAvailable by mutableStateOf(false); private set
    private var updateChecked = false
    var latestVersion by mutableStateOf<String?>(null); private set
    suspend fun checkUpdate(current: String) {
        if (updateChecked) return
        updateChecked = true
        updateAvailable = try {
            val latest = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Updater.fetchReleases() }.firstOrNull()
            (latest != null && latest.apkUrl != null && Updater.isNewer(latest.version, current)).also { if (it) latestVersion = latest!!.version }
        } catch (e: Exception) { false }
    }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    fun dismissToast() { handler.removeCallbacksAndMessages(null); toast = null }
    /** 화면 가운데 모달로 띄우는 안내(예: 메일 앱이 없을 때). 확인을 누르면 닫힌다. */
    var notice by mutableStateOf<String?>(null)
    /** hold가 true면 다음 안내가 올 때까지 계속 보인다(진행 중 안내용). */
    fun flash(msg: String, hold: Boolean = false) {
        toast = msg
        handler.removeCallbacksAndMessages(null)
        if (!hold) handler.postDelayed({ toast = null }, 2400)
    }

    private val typefaces = HashMap<String, FontFamily?>()
    val builtins: List<BuiltinFont> = Builtin.all(app)
    fun builtinsFor(slot: String) = builtins.filter { slot in it.slots }
    /** 글꼴 이름. 내장 글꼴과 내가 등록한 글꼴 모두에서 찾는다. */
    fun fontName(id: String?): String? = id?.let { i -> builtins.firstOrNull { it.id == i }?.name ?: settings.fonts.firstOrNull { it.id == i }?.name }

    fun refreshToday() { today = LocalDate.now() }

    private fun commit() {
        store.saveEvents(events); store.saveSettings(settings)
        Notifier.rescheduleAll(app)
    }

    fun find(id: String?) = events.firstOrNull { it.id == id }

    fun save(ev: Ev) {
        val i = events.indexOfFirst { it.id == ev.id }
        events = if (i >= 0) events.toMutableList().also { it[i] = ev } else events + ev
        val oldImages = store.images.listFiles()?.map { it.name }.orEmpty()
        val used = events.mapNotNull { it.image }.toSet()
        oldImages.filter { it !in used }.forEach { store.imageFile(it).delete() }
        commit()
    }

    fun newEvent(): Ev = Ev(
        id = UUID.randomUUID().toString(), date = LocalDate.now().toString(), createdAt = System.currentTimeMillis(),
    )

    fun delete(ids: Set<String>) {
        events = events.filter { it.id !in ids }
        val used = events.mapNotNull { it.image }.toSet()
        store.images.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
        commit()
    }

    fun update(block: (Settings) -> Settings) { settings = block(settings); commit() }

    /** 사진을 앱 안에 복사해 파일 이름을 돌려준다. */
    fun importImage(uri: Uri): String? = try {
        val name = "p_" + UUID.randomUUID().toString().take(8) + ".jpg"
        val bmp = app.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return null
        val maxSide = 2400
        val sc = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val out = if (sc < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * sc).toInt(), (bmp.height * sc).toInt(), true) else bmp
        store.imageFile(name).outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
        name
    } catch (e: Exception) { null }

    // ---- 글꼴 ----
    /** 글꼴 등록. 오류 문구를 돌려주고, 성공하면 null. */
    fun registerFont(uri: Uri, displayName: String, size: Long, slot: String): String? {
        fontRegisterError(displayName, size, settings.fonts.size)?.let { return it }
        return try {
            val id = "u_" + UUID.randomUUID().toString().take(8)
            val ext = displayName.substringAfterLast('.', "ttf").lowercase()
            val file = "$id.$ext"
            app.contentResolver.openInputStream(uri)!!.use { i -> store.fontFile(file).outputStream().use { o -> i.copyTo(o) } }
            val f = store.fontFile(file)
            // 이름만 ttf인 파일, 깨진 파일은 글꼴 표시와 읽기 검사로 거른다.
            val head = ByteArray(4).also { b -> f.inputStream().use { i -> var n = 0; while (n < 4) { val r = i.read(b, n, 4 - n); if (r < 0) break; n += r } } }
            val ok = looksLikeFont(head) && try {
                if (android.os.Build.VERSION.SDK_INT >= 29) android.graphics.fonts.Font.Builder(f).build()
                Typeface.createFromFile(f) != Typeface.DEFAULT
            } catch (e: Exception) { false }
            if (!ok) { f.delete(); return FONT_FAIL }
            settings = settings.copy(fonts = settings.fonts + FontEntry(id, displayName.substringBeforeLast('.'), slot, file))
            commit()
            null
        } catch (e: Exception) { FONT_FAIL }
    }

    fun removeFont(id: String) {
        val f = settings.fonts.firstOrNull { it.id == id } ?: return
        store.fontFile(f.file).delete()
        typefaces.remove(id)
        settings = settings.copy(
            fonts = settings.fonts - f,
            defaultFonts = settings.defaultFonts.filterValues { it != id },
        )
        events = events.map { e -> if (e.fonts.containsValue(id)) e.copy(fonts = e.fonts.filterValues { it != id }) else e }
        commit()
    }

    fun fontFamily(id: String): FontFamily? = typefaces.getOrPut(id) {
        builtins.firstOrNull { it.id == id }?.let { b ->
            return@getOrPut try { FontFamily(androidx.compose.ui.text.font.Font("fonts/${b.file}", app.assets, androidx.compose.ui.text.font.FontWeight.Bold)) } catch (e: Exception) { null }
        }
        val f = settings.fonts.firstOrNull { it.id == id } ?: return@getOrPut null
        try { FontFamily(Typeface.createFromFile(store.fontFile(f.file))) } catch (e: Exception) { null }
    }

    /** 칸(ko, en, ja, han)마다 지금 기념일에 쓰는 글꼴 id. 개별 글꼴 적용이 꺼져 있으면 기본 글꼴의 id다. */
    fun fontIdFor(ev: Ev, slot: String): String? = (if (settings.perFont) ev.fonts else settings.defaultFonts)[slot]

    /** 카드에 쓰는 글꼴. 개별 글꼴 적용이 꺼져 있으면 기본 글꼴을 쓴다. */
    fun lookupFor(ev: Ev): FontLookup = FontLookup { slot, _ ->
        val m = if (settings.perFont) ev.fonts else settings.defaultFonts
        val id = m[slot]
        if (id == null) null else fontFamily(id)
    }

    // ---- 백업과 복원 ----
    fun exportBackup(): String = Backup.export(store, java.time.Instant.now().toString())

    fun restore(b: BackupFile) {
        Backup.restore(store, b)
        events = store.loadEvents(); settings = store.loadSettings(); typefaces.clear()
        Notifier.rescheduleAll(app)
    }

    fun reset() {
        store.wipe()
        events = emptyList(); settings = Settings(); typefaces.clear(); timelineTab = null
        Notifier.rescheduleAll(app)
    }

    // ---- 목록 ----
    fun visible(tab: String?): List<Ev> = events.filter { tab == null || it.category == tab }

    fun sorted(list: List<Ev>): List<Ev> = when (sort) {
        Sort.UPCOMING -> list.sortedWith(compareBy<Ev> {
            DDay.nextDate(it.mode, it.localDate, it.countFirstDay, settings.showHundred || settings.showYear, today) ?: LocalDate.MAX
        }.thenBy { it.createdAt })
        Sort.ELAPSED -> list.sortedByDescending { java.time.temporal.ChronoUnit.DAYS.between(it.localDate, today) }
        Sort.RECENT -> list.sortedByDescending { it.createdAt }
        Sort.NAME -> list.sortedBy { it.title }
        // 직접 정렬: 정해 둔 순서대로, 순서에 없는 새 기념일은 맨 위에 최근 것부터
        Sort.MANUAL -> {
            val idx = settings.manualOrder.withIndex().associate { (i, id) -> id to i }
            list.sortedWith(compareBy<Ev> { idx[it.id] ?: -1 }.thenByDescending { it.createdAt })
        }
    }

    /** 직접 정렬에서 지금 보이는 목록을 [visibleIds] 순서로 바꾼다. 보이지 않는 기념일의 자리는 그대로 둔다. */
    fun reorder(visibleIds: List<String>) {
        val full = events.sortedWith(compareBy<Ev> { e -> settings.manualOrder.indexOf(e.id).let { if (it < 0) -1 else it } }.thenByDescending { it.createdAt }).map { it.id }
        val vis = visibleIds.toSet(); val next = visibleIds.iterator()
        val merged = full.map { if (it in vis) next.next() else it }
        saveSettingsOnly { it.copy(manualOrder = merged) }
    }

    fun layoutOf(ev: Ev): CardLayout =
        CardLayout.decode(if (settings.perLayout) (ev.layout ?: "DATE|0|0") else settings.layout)

    // ---- 카테고리 ----
    fun addCategory(name: String): Boolean {
        val n = name.trim()
        if (n.isEmpty() || n in settings.categories) return false
        update { it.copy(categories = it.categories + n) }; return true
    }
    fun renameCategory(old: String, new: String): Boolean {
        val n = new.trim()
        if (n.isEmpty() || (n != old && n in settings.categories)) return false
        update { it.copy(categories = it.categories.map { c -> if (c == old) n else c }) }
        events = events.map { if (it.category == old) it.copy(category = n) else it }
        if (settings.homeTab == old) settings = settings.copy(homeTab = n); if (timelineTab == old) timelineTab = n
        commit(); return true
    }
    fun moveCategory(name: String, delta: Int) {
        val l = settings.categories.toMutableList(); val i = l.indexOf(name); val j = i + delta
        if (i < 0 || j !in l.indices) return
        l.add(j, l.removeAt(i)); update { it.copy(categories = l) }
    }
    fun deleteCategory(name: String) {
        update { it.copy(categories = it.categories - name) }
        events = events.map { if (it.category == name) it.copy(category = null) else it }
        if (settings.homeTab == name) settings = settings.copy(homeTab = null); if (timelineTab == name) timelineTab = null
        commit()
    }
}
