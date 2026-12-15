package app.oday.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import app.oday.core.DDay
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
class CardGapTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026, 12, 15)

    private var kind by mutableStateOf(LayoutKind.CORN_TD)
    private var step by mutableStateOf(0)
    private val ev0 = Ev("x", "제목입니다", Mode.COUNTDOWN, "2027-01-20")

    /** 제목 글자 아래 끝에서 날짜 글자 위 끝까지(제목이 위, 날짜가 아래인 배치). */
    private fun gapTitleToDate(k: LayoutKind, st: Int): Float {
        kind = k; step = st
        rule.waitForIdle()
        val t = rule.onNodeWithText("제목입니다").fetchSemanticsNode().boundsInRoot
        val d = rule.onNodeWithText(DDay.dateLine(ev0.mode, ev0.localDate)).fetchSemanticsNode().boundsInRoot
        return d.top - t.bottom
    }

    @org.junit.Before fun start() {
        rule.setContent { CardView(ev0.copy(gapStep = step), today, Settings(), CardLayout(kind), FontLookup.None, null, Modifier) }
    }

    @Test fun titleDateGapIsTheSameInSplitAndCornerLayouts() {
        val split = gapTitleToDate(LayoutKind.SPLIT_TD, 0)
        assertEquals("양쪽 정렬과 묶음 배치의 제목-날짜 간격", split, gapTitleToDate(LayoutKind.CORN_TD, 0), 1f)
    }

    @Test fun gapSliderMovesDateAwayFromTitle() {
        val base = gapTitleToDate(LayoutKind.CORN_TD, 0)
        val dens = 3f // xxhdpi
        val oneStep = GAP_STEP_DP * (390f / 390f) * dens
        val wide = gapTitleToDate(LayoutKind.CORN_TD, 5)
        assertTrue("간격이 넓어져야 함: $base -> $wide", wide > base + 4 * oneStep)
    }
}
