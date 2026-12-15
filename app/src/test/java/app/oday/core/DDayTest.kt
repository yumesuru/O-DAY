package app.oday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DDayTest {
    private val today = LocalDate.of(2026, 12, 14)

    @Test fun elapsedCountsFirstDay() {
        assertEquals("D+413", DDay.label(Mode.ELAPSED, LocalDate.of(2025, 10, 28), true, today))
        assertEquals("D+412", DDay.label(Mode.ELAPSED, LocalDate.of(2025, 10, 28), false, today))
    }

    @Test fun elapsedOnTheDayItself() {
        assertEquals("D+1", DDay.label(Mode.ELAPSED, today, true, today))
        assertEquals("D-DAY", DDay.label(Mode.ELAPSED, today, false, today))
    }

    @Test fun repeatCountsToNextOccurrence() {
        assertEquals("D-78", DDay.label(Mode.REPEAT, LocalDate.of(2020, 3, 2), true, today))
        assertEquals(LocalDate.of(2027, 3, 2), DDay.nextOccurrence(LocalDate.of(2020, 3, 2), today))
        assertEquals("D-DAY", DDay.label(Mode.REPEAT, LocalDate.of(2020, 12, 14), true, today))
    }

    @Test fun repeatFeb29UsesFeb28InCommonYears() {
        val base = LocalDate.of(2020, 2, 29)
        assertEquals(LocalDate.of(2027, 2, 28), DDay.nextOccurrence(base, today))
        assertEquals(LocalDate.of(2028, 2, 29), DDay.nextOccurrence(base, LocalDate.of(2028, 1, 1)))
    }

    @Test fun countdownKeepsShowingDPlusAfterTheTarget() {
        assertEquals("D-26", DDay.label(Mode.COUNTDOWN, LocalDate.of(2027, 1, 9), true, today))
        assertEquals("D-DAY", DDay.label(Mode.COUNTDOWN, today, true, today))
        assertEquals("D+3", DDay.label(Mode.COUNTDOWN, today.minusDays(3), true, today))
    }

    @Test fun milestonesMatchTheSpecTable() {
        val m = DDay.milestones(LocalDate.of(2025, 10, 28), true, today)
        fun d(name: String) = m.first { it.name == name }.date
        assertEquals(LocalDate.of(2026, 2, 4), d("100일"))
        assertEquals(LocalDate.of(2026, 5, 15), d("200일"))
        assertEquals(LocalDate.of(2026, 8, 23), d("300일"))
        assertEquals(LocalDate.of(2026, 10, 28), d("1주년"))
        assertEquals(LocalDate.of(2026, 12, 1), d("400일"))
        assertEquals(LocalDate.of(2027, 3, 11), d("500일"))
        assertEquals(87, java.time.temporal.ChronoUnit.DAYS.between(today, d("500일")))
    }

    @Test fun withoutCountingFirstDayMilestonesShiftByOne() {
        val m = DDay.milestones(LocalDate.of(2025, 10, 28), false, today)
        assertEquals(LocalDate.of(2026, 2, 5), m.first { it.name == "100일" }.date)
    }

    @Test fun milestoneSwitchesWork() {
        val onlyYears = DDay.milestones(LocalDate.of(2025, 10, 28), true, today, withDays = false)
        assertEquals(true, onlyYears.all { it.kind == MilestoneKind.YEAR })
        val none = DDay.milestones(LocalDate.of(2025, 10, 28), true, today, withDays = false, withYears = false)
        assertEquals(0, none.size)
    }

    @Test fun nextDateForSorting() {
        assertEquals(LocalDate.of(2027, 3, 11), DDay.nextDate(Mode.ELAPSED, LocalDate.of(2025, 10, 28), true, true, today))
        assertNull(DDay.nextDate(Mode.ELAPSED, LocalDate.of(2025, 10, 28), true, false, today))
        assertNull(DDay.nextDate(Mode.COUNTDOWN, today.minusDays(1), true, true, today))
    }

    @Test fun dateLine() {
        assertEquals("2025.10.28", DDay.dateLine(Mode.ELAPSED, LocalDate.of(2025, 10, 28)))
        assertEquals("매년 03.30", DDay.dateLine(Mode.REPEAT, LocalDate.of(2020, 3, 30)))
        assertEquals("매년 03.30", DDay.notiDateLine(Mode.REPEAT, LocalDate.of(2020, 3, 30)))
        assertEquals("2020.03.30", DDay.notiDateLine(Mode.ELAPSED, LocalDate.of(2020, 3, 30)))
    }
}
