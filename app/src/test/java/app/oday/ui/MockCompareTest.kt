package app.oday.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import app.oday.AppVM
import app.oday.core.Mode
import app.oday.data.Ev
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** 시안과 나란히 보려고 시안과 같은 자료로 화면을 찍는다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class MockCompareTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val host = FakeHost()

    private fun shot(name: String) {
        Thread.sleep(400); rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/app").mkdirs()
        File("/tmp/app/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun screens() {
        File(app.filesDir, "oday").deleteRecursively()
        val vm = AppVM(app)
        vm.addCategory("자캐"); vm.addCategory("2차")
        val t = LocalDate.now()
        vm.save(Ev("e1", "하루 × 시아", Mode.ELAPSED, t.minusDays(412).toString(), createdAt = 1, category = "자캐", notiHundred = true))
        vm.save(Ev("e2", "카이 생일", Mode.REPEAT, "2000-03-02", createdAt = 2, category = "2차"))
        vm.save(Ev("e3", "[작품명] 극장판 개봉", Mode.COUNTDOWN, t.plusDays(26).toString(), createdAt = 3))
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host) } }
        shot("home")
        rule.onNodeWithText("타임라인").performClick(); rule.waitForIdle(); shot("timeline")
        rule.onNodeWithText("홈").performClick(); rule.waitForIdle()
        rule.onNodeWithText("하루 × 시아").performClick(); rule.waitForIdle(); shot("detail")
        rule.onNodeWithContentDescription("뒤로").let { }
        vm.update { it.copy(perFont = true, perLayout = true) }
    }

    @Test fun settingsScreens() {
        File(app.filesDir, "oday").deleteRecursively()
        val vm = AppVM(app)
        vm.addCategory("자캐"); vm.addCategory("2차")
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host) } }
        shot("home_empty")
        rule.onNodeWithText("타임라인").performClick(); rule.waitForIdle(); shot("timeline_empty")
        rule.onNodeWithText("설정").performClick(); rule.waitForIdle(); shot("settings")
        rule.onNodeWithText("카드 모양").performClick(); rule.waitForIdle(); shot("cardlook")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("카테고리", useUnmergedTree = false).performClick(); rule.waitForIdle(); shot("categories")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("알림 시간 선택").performClick(); rule.waitForIdle(); shot("timepick")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("오픈소스 라이선스").performScrollTo().performClick(); rule.waitForIdle(); shot("licenses")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("버전").performScrollTo().performClick(); rule.waitForIdle(); shot("version")
        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("백업 및 복원").performScrollTo().performClick(); rule.waitForIdle(); shot("backup_sheet")
    }

    @Test fun editScreen() {
        File(app.filesDir, "oday").deleteRecursively()
        val vm = AppVM(app)
        vm.addCategory("자캐")
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, host) } }
        rule.onNodeWithContentDescription("기념일 추가").performClick(); rule.waitForIdle(); shot("edit")
        rule.onNodeWithText("유형").performClick(); rule.waitForIdle(); shot("edit_mode_sheet")
    }
}
