package app.oday.core

import app.oday.data.Ev
import app.oday.data.Settings
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TimelineTest {
    private val today = LocalDate.of(2026, 12, 14)
    private val elapsed = Ev(id = "e", title = "레이", mode = Mode.ELAPSED, date = "2025-10-28")
    private val repeat = Ev(id = "r", title = "생일", mode = Mode.REPEAT, date = "2020-03-02")
    private val count = Ev(id = "c", title = "방영", mode = Mode.COUNTDOWN, date = "2027-01-09")

    @Test fun rowsAreSortedAndNamed() {
        val rows = Timeline.rows(listOf(elapsed, repeat, count), Settings(), today)
        assertEquals(rows.map { it.date }, rows.map { it.date }.sorted())
        assertEquals("1일", rows.first { it.eventId == "e" }.sub)
        assertTrue(rows.any { it.sub == "1주년" })
        val mine = rows.filter { it.eventId == "r" }
        assertEquals(LocalDate.of(2025, 3, 2), mine.first().date)
        assertEquals(listOf("1년 전", "올해", "1년 후"), mine.take(3).map { it.sub })
        assertEquals(LocalDate.of(2027, 1, 9), rows.first { it.eventId == "c" }.date)
    }

    @Test fun repeatingEventsComeBackEveryYearAsFarAsTheHorizon() {
        val rows = Timeline.rows(listOf(repeat), Settings(), today, horizonDays = 365L * 5)
        assertEquals((2025..2031).map { LocalDate.of(it, 3, 2) }, rows.map { it.date })
        assertEquals(listOf("1년 전", "올해", "1년 후", "2년 후"), rows.take(4).map { it.sub })
        // 개별 타임라인은 올해부터 시작한다.
        val mine = Timeline.rows(listOf(repeat), Settings(), today, only = "r", horizonDays = 365L * 5)
        assertEquals((2026..2031).map { LocalDate.of(it, 3, 2) }, mine.map { it.date })
        assertEquals(listOf("올해", "1년 후", "2년 후", "3년 후", "4년 후", "5년 후"), mine.map { it.sub })
        // 지평선을 넓히면 더 먼 해까지 이어진다.
        val far = Timeline.rows(listOf(repeat), Settings(), today, horizonDays = 365L * 20)
        assertTrue(far.size > rows.size)
        assertEquals(far.map { it.date }, far.map { it.date }.sorted())
    }

    @Test fun elapsedMilestonesKeepGoingWithALongerHorizon() {
        val near = Timeline.rows(listOf(elapsed), Settings(), today)
        val far = Timeline.rows(listOf(elapsed), Settings(), today, horizonDays = 365L * 10)
        assertTrue(far.size > near.size + 20)
        assertTrue(far.any { it.sub == "10주년" })
    }

    @Test fun countdownKeepsCountingAfterTheTargetDay() {
        val rows = Timeline.rows(listOf(count), Settings(), today, horizonDays = 365L * 3)
        assertEquals(LocalDate.of(2027, 1, 9), rows.first().date)
        assertNull(rows.first().sub)
        // D+100은 목표일 100일 뒤, 1주년은 목표일 1년 뒤.
        assertEquals(LocalDate.of(2027, 4, 19), rows.first { it.sub == "100일" }.date)
        assertEquals(LocalDate.of(2028, 1, 9), rows.first { it.sub == "1주년" }.date)
        val off = Timeline.rows(listOf(count), Settings(showHundred = false, showYear = false), today, horizonDays = 365L * 3)
        assertEquals(1, off.size)
    }

    @Test fun hidingHundredOrYearRowsKeepsTheFirstDay() {
        val rows = Timeline.rows(listOf(elapsed), Settings(showHundred = false, showYear = false), today)
        assertEquals(listOf("1일"), rows.map { it.sub })
        val onlyYear = Timeline.rows(listOf(elapsed), Settings(showHundred = false), today)
        assertTrue(onlyYear.all { it.sub == "1일" || it.sub!!.endsWith("주년") })
    }

    @Test fun onlyOneEventForDetail() {
        val rows = Timeline.rows(listOf(elapsed, repeat), Settings(), today, only = "e")
        assertTrue(rows.all { it.eventId == "e" })
    }

    private val noon = LocalDateTime.of(2026, 12, 14, 0, 0)

    @Test fun nothingIsPlannedWhenSwitchesAreOff() {
        assertTrue(NotiPlan.upcoming(listOf(elapsed, repeat, count), Settings(), noon).isEmpty())
        val on = elapsed.copy(notiHundred = true)
        assertTrue(NotiPlan.upcoming(listOf(on), Settings(allNoti = false), noon).isEmpty())
    }

    @Test fun elapsedPlansMilestonesOnTheDayAtTheSetTime() {
        val on = elapsed.copy(notiHundred = true, notiYear = true)
        val plan = NotiPlan.upcoming(listOf(on), Settings(notiHour = 9, notiMinute = 30), noon)
        val first = plan.first()
        assertEquals("제목은 그날의 D 표기", "D+500", first.title)
        assertEquals("부제는 기념일 이름", "레이", first.content)
        assertEquals(LocalDateTime.of(2027, 3, 11, 9, 30), first.at)
        assertTrue("주년은 주년으로", plan.any { it.at.toLocalDate() == java.time.LocalDate.of(2027, 10, 28) && it.title == "2주년" && it.content == "레이" })
        assertTrue("지난 1주년은 없음", plan.none { it.at.toLocalDate() == java.time.LocalDate.of(2026, 10, 28) })
        assertTrue(plan.none { it.at.isBefore(noon) })
    }

    @Test fun onlyTheOnSwitchesCount() {
        val onlyYear = elapsed.copy(notiYear = true)
        val plan = NotiPlan.upcoming(listOf(onlyYear), Settings(), noon, days = 400)
        assertTrue("주년만 켰으므로 10월 28일에만", plan.isNotEmpty() && plan.all { it.at.monthValue == 10 && it.at.dayOfMonth == 28 && it.title.endsWith("주년") })
    }

    @Test fun repeatAndCountdownUseTheDayAlarm() {
        val plan = NotiPlan.upcoming(listOf(repeat.copy(notiDay = true), count.copy(notiDay = true)), Settings(), noon, days = 400)
        assertEquals(listOf("D-DAY", "D-DAY"), plan.map { it.title })
        assertEquals(listOf(count.title, repeat.title), plan.map { it.content })
    }

    @Test fun sameDayEventsAreNotMerged() {
        val a = count.copy(id = "a", title = "가", notiDay = true)
        val b = count.copy(id = "b", title = "나", notiDay = true)
        val plan = NotiPlan.upcoming(listOf(a, b), Settings(), noon)
        assertEquals(2, plan.size)
    }
}
