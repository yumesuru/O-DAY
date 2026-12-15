package app.oday

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import app.oday.data.Ev
import app.oday.export.CardExport
import app.oday.notify.Notifier
import app.oday.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity(), Host {
    private val vm: AppVM by viewModels()

    // 결과를 받는 창구는 시작 전에 만들어 두어야 한다.
    private var onPhoto: ((String?) -> Unit)? = null
    private val photoLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val cb = onPhoto; onPhoto = null
        if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
        lifecycleScope.launch { cb?.invoke(withContext(Dispatchers.IO) { vm.importImage(uri) }.also { if (it == null) vm.flash("사진을 불러오지 못했습니다.") }) }
    }
    private var onFont: ((Uri, String, Long) -> Unit)? = null
    private val fontLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = onFont; onFont = null
        if (uri != null) {
            var name = "font.ttf"; var size = 0L
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = c.getLong(it) }
                }
            }
            cb?.invoke(uri, name, size)
        }
    }
    private var onBackupPicked: ((String?) -> Unit)? = null
    private val backupPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = onBackupPicked; onBackupPicked = null
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val text = try { withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } } } catch (e: Exception) { "" }
            cb?.invoke(text)
        }
    }
    private var pendingBackup: String? = null
    private var onBackupSaved: ((Boolean) -> Unit)? = null
    private val backupSaver = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val cb = onBackupSaved; onBackupSaved = null
        val text = pendingBackup; pendingBackup = null
        if (uri == null || text == null) { cb?.invoke(false); return@registerForActivityResult }
        val ok = try { contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }; true } catch (e: Exception) { false }
        if (!ok) vm.flash("저장 실패")
        cb?.invoke(ok)
    }
    private val notiPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Notifier.rescheduleAll(this) }
    private var afterStorage: (() -> Unit)? = null
    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val cb = afterStorage; afterStorage = null
        if (ok) cb?.invoke() else vm.flash("사진 저장 시 권한이 필요합니다.")
    }

    private var onInstallPermission: ((Boolean) -> Unit)? = null
    private val installPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val cb = onInstallPermission; onInstallPermission = null
        cb?.invoke(packageManager.canRequestPackageInstalls())
    }

    private var goTo by mutableStateOf<String?>(null)
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); goTo = intent.getStringExtra("go") }

    private var preview by mutableStateOf<List<Bitmap>?>(null)
    private var previewCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        Notifier.channels(this)
        requestNotificationPermission()
        Notifier.rescheduleAll(this)
        goTo = intent?.getStringExtra("go")
        lifecycleScope.launch {
            vm.checkUpdate(versionName())
            vm.latestVersion?.let { Notifier.updateNotice(this@MainActivity, it) }
        }
        setContent {
            ODayTheme {
                Box(Modifier.fillMaxSize()) {
                    ODayApp(vm, ::saveImages, ::shareCard, ::pickPhoto, this@MainActivity, goTo) { goTo = null }
                    preview?.let { pages ->
                        ExportPreview(pages, { preview = null }) { val p = pages; preview = null; writePages(p, previewCount) }
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); vm.refreshToday(); Notifier.rescheduleAll(this); Notifier.batteryNotice(this) }

    private fun pickPhoto(cb: (String?) -> Unit) {
        onPhoto = cb
        photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // ---- 카드 저장과 공유 ----
    private fun saveImages(list: List<Ev>) {
        if (list.isEmpty()) return
        lifecycleScope.launch {
            vm.flash("이미지 생성 중……", hold = true)
            val pages = try { CardExport.stitch(list.map { CardExport.renderCard(this@MainActivity, vm, it) }) } catch (e: Exception) { vm.flash("저장 실패"); return@launch }
            if (list.size >= 2) { vm.dismissToast(); previewCount = list.size; preview = pages } else writePages(pages, 1)
        }
    }

    private fun writePages(pages: List<Bitmap>, cards: Int) {
        val go = {
            lifecycleScope.launch {
                vm.flash("이미지 저장 중……", hold = true)
                val ok = withContext(Dispatchers.IO) { pages.withIndex().all { (i, b) -> CardExport.saveToGallery(this@MainActivity, b, CardExport.fileName(i)) } }
                vm.flash(if (ok) "저장 성공!" else "저장 실패")
            }
            Unit
        }
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            afterStorage = go; storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else go()
    }

    private fun shareCard(ev: Ev) {
        lifecycleScope.launch {
            val bmp = try { CardExport.renderCard(this@MainActivity, vm, ev) } catch (e: Exception) { vm.flash("저장 실패"); return@launch }
            val file = withContext(Dispatchers.IO) { CardExport.writeShareFile(this@MainActivity, bmp) }
            val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", file)
            val send = Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            startActivity(Intent.createChooser(send, null))
        }
    }

    // ---- Host ----
    override fun pickFont(onPicked: (Uri, String, Long) -> Unit) { onFont = onPicked; fontLauncher.launch(arrayOf("*/*")) }
    override fun pickBackup(onPicked: (String?) -> Unit) { onBackupPicked = onPicked; backupPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }
    override fun saveBackup(text: String, onDone: (Boolean) -> Unit) {
        pendingBackup = text; onBackupSaved = onDone
        backupSaver.launch("O-DAY-backup-${LocalDate.now()}.json")
    }
    override fun openUrl(url: String) { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { vm.flash("열 수 있는 앱이 없습니다.") } }
    override fun sendMail(subject: String, body: String) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf("yumesuru@gmail.com")); putExtra(Intent.EXTRA_SUBJECT, subject); putExtra(Intent.EXTRA_TEXT, body)
        }
        try { startActivity(i) } catch (e: ActivityNotFoundException) { vm.notice = "휴대폰에 메일 앱이 없습니다. 문의사항을 yumesuru@gmail.com으로 보내주세요." }
    }
    override fun requestBatteryExemption() {
        val uri = Uri.parse("package:$packageName")
        try {
            startActivity(if (isBatteryExempt()) Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri))
        } catch (e: Exception) { vm.flash("설정을 열지 못했습니다.") }
    }
    override fun isBatteryExempt() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    override fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notiPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    override fun versionName(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    override fun canInstallApks() = packageManager.canRequestPackageInstalls()
    override fun requestInstallPermission(onResult: (Boolean) -> Unit) {
        onInstallPermission = onResult
        try { installPermission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
        catch (e: Exception) { onInstallPermission = null; vm.flash("설정을 열지 못했습니다."); onResult(false) }
    }
    override fun installApk(file: File) {
        if (!canInstallApks()) { vm.flash("출처를 알 수 없는 앱 설치를 허용해 주세요."); return }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
