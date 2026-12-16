package app.oday.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.oday.AppVM
import app.oday.Sort
import app.oday.core.Mode
import app.oday.data.Ev
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class HomeOrderTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before fun clean() { File(app.filesDir, "oday").deleteRecursively() }

    private fun seed(vm: AppVM) {
        val t = LocalDate.now()
        vm.save(Ev("a", "가", Mode.COUNTDOWN, t.plusDays(10).toString(), createdAt = 1, category = "자캐"))
        vm.save(Ev("b", "나", Mode.COUNTDOWN, t.plusDays(20).toString(), createdAt = 2, category = "2차"))
        vm.save(Ev("c", "다", Mode.COUNTDOWN, t.plusDays(30).toString(), createdAt = 3, category = "자캐"))
    }

    private fun ids(vm: AppVM) = vm.sorted(vm.visible(vm.homeTab)).map { it.id }

    @Test fun sortAndTabSurviveRestart() {
        val vm = AppVM(app); seed(vm)
        vm.sort = Sort.NAME; vm.homeTab = "자캐"
        val again = AppVM(app)
        assertEquals(Sort.NAME, again.sort)
        assertEquals("자캐", again.homeTab)
        // 그 카테고리를 지우면 전체로 돌아온다
        again.deleteCategory("자캐")
        assertNull(again.homeTab)
        assertNull(AppVM(app).homeTab)
    }

    @Test fun manualOrderStartsFromCurrentOrderAndKeepsHiddenPositions() {
        val vm = AppVM(app); seed(vm)
        assertEquals(listOf("a", "b", "c"), ids(vm)) // 다가오는 순
        vm.sort = Sort.MANUAL
        assertEquals(listOf("a", "b", "c"), ids(vm))
        vm.reorder(listOf("c", "b", "a"))
        assertEquals(listOf("c", "b", "a"), ids(vm))
        assertEquals(listOf("c", "b", "a"), ids(AppVM(app).also { it.sort })) // 다시 켜도 같음
        // '자캐' 탭만 바꾸면 2차(b)의 자리는 그대로
        vm.homeTab = "자캐"
        assertEquals(listOf("c", "a"), ids(vm))
        vm.reorder(listOf("a", "c"))
        vm.homeTab = null
        assertEquals(listOf("a", "b", "c"), ids(vm))
        // 새 기념일은 맨 위
        vm.save(Ev("d", "라", Mode.COUNTDOWN, LocalDate.now().plusDays(5).toString(), createdAt = 4))
        assertEquals("d", ids(vm).first())
    }

    @Test fun draggingTheHandleReordersTheList() {
        val vm = AppVM(app); seed(vm)
        vm.sort = Sort.MANUAL
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, FakeHost()) } }
        rule.waitForIdle()
        // 직접 정렬로 저장돼 있어도 처음에는 핸들이 없고, 메뉴에서 직접 정렬을 고르면 순서 바꾸기가 시작된다.
        assertEquals(0, rule.onAllNodesWithContentDescription("순서 바꾸기", useUnmergedTree = true).fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("정렬: 직접 정렬").performClick()
        rule.onNodeWithText("직접 정렬").performClick()
        rule.waitForIdle()
        val handles = rule.onAllNodesWithContentDescription("순서 바꾸기", useUnmergedTree = true)
        assertTrue("핸들이 보여야 함", handles.fetchSemanticsNodes().size >= 2)
        handles[0].performTouchInput {
            down(center); moveBy(Offset(0f, 300f)); moveBy(Offset(0f, 300f)); moveBy(Offset(0f, 200f)); up()
        }
        rule.waitForIdle()
        assertEquals("첫 카드를 아래로 끌면 순서가 바뀜", listOf("b", "a", "c"), ids(vm))
        // 완료를 누르면 핸들이 사라지고 순서와 정렬은 그대로다.
        rule.onNodeWithText("완료").performClick(); rule.waitForIdle()
        assertEquals(0, rule.onAllNodesWithContentDescription("순서 바꾸기", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(Sort.MANUAL, vm.sort)
        assertEquals(listOf("b", "a", "c"), ids(vm))
    }

    @Test fun handlesOnlyShowWhileReordering() {
        val vm = AppVM(app); seed(vm)
        rule.setContent { ODayTheme { ODayApp(vm, {}, {}, { it(null) }, FakeHost()) } }
        rule.waitForIdle()
        assertEquals(0, rule.onAllNodesWithContentDescription("순서 바꾸기", useUnmergedTree = true).fetchSemanticsNodes().size)
    }
}

class ListFontScaleTest {
    @org.junit.Test fun penScriptIsScaledUpAndOthersAreNot() {
        assertEquals(1.5f, listFontScale("pen"), 0f)
        assertEquals(1f, listFontScale("pretendard"), 0f)
        assertEquals(1f, listFontScale(null), 0f)
    }
}
