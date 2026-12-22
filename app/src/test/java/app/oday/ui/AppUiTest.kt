package app.oday.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import app.oday.AppVM
import app.oday.core.Mode
import app.oday.data.Ev
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

class FakeHost : Host {
    val log = mutableListOf<String>()
    var exempt = false
    override fun pickFont(onPicked: (Uri, String, Long) -> Unit) { log += "pickFont" }
    override fun pickBackup(onPicked: (String?) -> Unit) { log += "pickBackup" }
    override fun saveBackup(text: String, onDone: (Boolean) -> Unit) { log += "saveBackup:" + text.take(40); onDone(true) }
    override fun openUrl(url: String) { log += "url:$url" }
    override fun sendMail(subject: String, body: String) { log += "mail:$subject" }
    override fun requestBatteryExemption() { log += "battery"; exempt = true }
    override fun isBatteryExempt() = exempt
    override fun requestNotificationPermission() {}
    override fun versionName() = "1.0.0"
    override fun installApk(file: File) { log += "install" }
    var canInstall = true
    var grantOnRequest = true
    override fun canInstallApks() = canInstall
    override fun requestInstallPermission(onResult: (Boolean) -> Unit) { log += "installPerm"; canInstall = grantOnRequest; onResult(grantOnRequest) }
}

class UpdateGateTest {
    private fun run(h: FakeHost): List<String> {
        val out = mutableListOf<String>()
        beginUpdate(h, { out += "notice" }, { out += "download" }) { out += "denied" }
        return out
    }
    @Test fun allowedStartsDownloadWithoutAsking() {
        val h = FakeHost()
        assertEquals(listOf("download"), run(h)); assertTrue("installPerm" !in h.log)
    }
    @Test fun missingPermissionAsksFirstThenDownloads() {
        val h = FakeHost().apply { canInstall = false }
        assertEquals(listOf("notice", "download"), run(h)); assertEquals(listOf("installPerm"), h.log)
    }
    @Test fun deniedPermissionNeverDownloads() {
        val h = FakeHost().apply { canInstall = false; grantOnRequest = false }
        assertEquals(listOf("notice", "denied"), run(h))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AppUiTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val host = FakeHost()

    @org.junit.Before fun cleanAppData() { File(app.filesDir, "oday").deleteRecursively() }

    private fun shot(name: String) {
        Thread.sleep(600) // 사진은 백그라운드에서 읽는다
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun photo(vm: AppVM, name: String, c1: Int, c2: Int) {
        val b = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
        val p = Paint().apply { shader = LinearGradient(0f, 0f, 1600f, 800f, c1, c2, Shader.TileMode.CLAMP) }
        Canvas(b).drawRect(0f, 0f, 1600f, 800f, p)
        vm.store.imageFile(name).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** 사진이 있는 카드는 사진을 읽는 동안 글자를 숨기므로, 글자가 뜰 때까지 기다린다. */
    private fun waitText(text: String) {
        repeat(100) {
            rule.waitForIdle()
            if (rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(100) // 사진은 백그라운드에서 읽는다
        }
        rule.onNodeWithText(text).assertExists()
    }

    private fun launch(vm: AppVM) = rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host) } }

    private fun seed(vm: AppVM) {
        val t = LocalDate.now()
        vm.save(Ev("e1", "아야나미 레이 입덕", Mode.ELAPSED, t.minusDays(412).toString(), createdAt = 1, image = "a.jpg", notiHundred = true, pin = true))
        vm.save(Ev("e2", "레이 생일", Mode.REPEAT, "2000-03-30", createdAt = 2, image = "b.jpg", category = "오타쿠", layout = "TITLE|0|0"))
        vm.save(Ev("e3", "에반게리온 극장판 개봉", Mode.COUNTDOWN, t.plusDays(78).toString(), createdAt = 3, notiDay = true))
        // 저장하면 쓰지 않는 사진 파일이 지워지므로, 사진은 기념일을 저장한 뒤에 넣는다.
        photo(vm, "a.jpg", AColor.rgb(120, 170, 230), AColor.rgb(250, 200, 220))
        photo(vm, "b.jpg", AColor.rgb(40, 40, 70), AColor.rgb(200, 90, 120))
    }

    @Test fun emptyHomeAndSettingsFlow() {
        val vm = AppVM(app)
        launch(vm)
        rule.onNodeWithContentDescription("기념일 추가").assertExists()
        shot("01_home_empty")
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle(); shot("02_settings")
        rule.onNodeWithText("카드 모양").performClick(); rule.waitForIdle(); shot("03_cardlook")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("카테고리").performClick(); rule.waitForIdle(); shot("04_categories_empty")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("알림 시간 선택").performClick(); rule.waitForIdle(); shot("05_timepick")
        rule.onNodeWithText("오후").performClick(); rule.onNodeWithText("9").performScrollTo().performClick()
        assertEquals(21, vm.settings.notiHour)
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("오픈소스 라이선스").performScrollTo().performClick(); rule.waitForIdle(); shot("06_licenses")
        rule.onNodeWithText("SIL Open Font License 1.1 (OFL 1.1)").performClick(); rule.waitForIdle(); shot("07_licenses_ofl")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("버전").performScrollTo().performClick(); rule.waitForIdle(); shot("08_version")
        rule.onNodeWithText("업데이트 내역").assertExists() // 릴리스 목록은 네트워크에 따라 달라지므로 고정 문구는 보지 않는다
    }

    @Test fun addButtonHidesWhileScrollingDown() {
        val vm = AppVM(app)
        val t = LocalDate.now()
        (1..12).forEach { i -> vm.save(Ev("x$i", "기념일 $i", Mode.COUNTDOWN, t.plusDays(10L + i).toString(), createdAt = i.toLong())) }
        launch(vm)
        rule.onNodeWithContentDescription("기념일 추가").assertExists()
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.75f, endY = height * 0.3f) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithContentDescription("기념일 추가").assertDoesNotExist()
        rule.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.75f) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithContentDescription("기념일 추가").assertExists()
    }

    @Test fun homeDetailEdit() {
        val vm = AppVM(app); seed(vm)
        vm.addCategory("오타쿠")
        launch(vm)
        shot("10_home")
        waitText("레이 생일")
        rule.onNodeWithText("레이 생일").performClick(); rule.waitForIdle(); shot("11_detail")
        // 상세 맨 위는 홈 카드와 같은 카드라서 제목, D+N, 날짜가 카드 안에 보인다.
        rule.onNodeWithTag("detail_card").assertExists()
        rule.onAllNodesWithText("레이 생일").assertCountEquals(1)
        // 처음에는 일러스트 위에 반투명 버튼이 보이고, 일러스트 밖을 만지면 사라진다.
        rule.onNodeWithTag("detail_close").assertExists()
        rule.onNodeWithTag("detail_card").performClick(); rule.waitForIdle()
        rule.onNodeWithTag("detail_close").assertDoesNotExist()
    }

    @Test fun tappingAnEventNotificationOpensThatEventsDetail() {
        val vm = AppVM(app); seed(vm)
        vm.save(Ev("zz", "알림 기념일", Mode.COUNTDOWN, LocalDate.now().plusDays(3).toString(), createdAt = 99))
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host, "event:zz") } }
        rule.waitForIdle()
        rule.onNodeWithTag("detail_close").assertExists()
        rule.onNodeWithTag("detail_card").assertExists()
        assertTrue(rule.onAllNodesWithText("알림 기념일").fetchSemanticsNodes().isNotEmpty())
        // 뒤로 가면 홈이다
        rule.onNodeWithTag("detail_close").performClick(); rule.waitForIdle()
        rule.onNodeWithTag("detail_card").assertDoesNotExist()
    }

    @Test fun notificationOfADeletedEventJustShowsHome() {
        val vm = AppVM(app); seed(vm)
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host, "event:gone") } }
        rule.waitForIdle()
        rule.onNodeWithTag("detail_card").assertDoesNotExist()
    }

    @Test fun editNewEvent() {
        val vm = AppVM(app)
        launch(vm)
        rule.onNodeWithContentDescription("기념일 추가").performClick(); rule.waitForIdle(); shot("20_edit_new")
        rule.onNodeWithText("기념일 이름을 입력하세요.").performClick()
        rule.onNodeWithText("기념일 이름을 입력하세요.").performTextInput("테스트 기념일")
        rule.onNodeWithContentDescription("저장").performClick(); rule.waitForIdle()
        assertEquals(1, vm.events.size); assertEquals("테스트 기념일", vm.events[0].title)
        shot("21_after_save")
    }
}
