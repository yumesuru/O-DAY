package app.oday.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import app.oday.core.Mode
import app.oday.data.Ev
import app.oday.data.Settings
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h400dp-xxhdpi")
class CardTitleTest {
    @get:Rule val rule = createComposeRule()

    // 18dp 글자로 한 줄에 20자쯤 들어가는 카드에서, 한 줄을 넘지만 두 줄에는 들어가는 제목
    private val title = "여름 한정 콜라보 카페 오픈 기념일까지 남은 날"

    @Test fun cornerLayoutsUseTheFullWidthAndWrapInsteadOfCuttingTheTitle() {
        var kind by mutableStateOf(LayoutKind.CORN_NT)
        rule.setContent {
            CardView(Ev("x", title, Mode.COUNTDOWN, "2027-01-20"), LocalDate.of(2026, 12, 15), Settings(), CardLayout(kind), FontLookup.None, null, Modifier)
        }
        for (k in listOf(LayoutKind.CORN_NT, LayoutKind.CORN_TN, LayoutKind.CORN_TD, LayoutKind.CORN_DT, LayoutKind.SPLIT_TD, LayoutKind.SPLIT_DT)) {
            kind = k
            rule.waitForIdle()
            val results = mutableListOf<TextLayoutResult>()
            rule.onAllNodesWithText(title).fetchSemanticsNodes().forEach { n ->
                n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            }
            assertTrue("$k: 제목 글자를 못 찾음", results.isNotEmpty())
            for (r in results) {
                assertFalse("$k: 제목이 잘림(말줄임)", r.hasVisualOverflow)
                assertTrue("$k: 제목은 두 줄 안이어야 함, 줄 수 ${r.lineCount}", r.lineCount <= 2)
            }
        }
    }
}
