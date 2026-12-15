package app.oday.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Mode { ELAPSED, REPEAT, COUNTDOWN }

enum class MilestoneKind { START, DAYS, YEAR }

data class Milestone(val date: LocalDate, val name: String, val kind: MilestoneKind)

/** 날짜 계산 규칙. 모두 기준 날짜와 오늘의 차이로만 계산한다. */
object DDay {
    /** 반복형의 2월 29일은 평년에 2월 28일로 센다. */
    fun safeDate(year: Int, month: Int, day: Int): LocalDate {
        val ym = java.time.YearMonth.of(year, month)
        return ym.atDay(minOf(day, ym.lengthOfMonth()))
    }

    fun nextOccurrence(base: LocalDate, today: LocalDate): LocalDate {
        val c = safeDate(today.year, base.monthValue, base.dayOfMonth)
        return if (c.isBefore(today)) safeDate(today.year + 1, base.monthValue, base.dayOfMonth) else c
    }

    /** 홈 카드와 상세에 보이는 "D+413", "D-78", "D-DAY". */
    fun label(mode: Mode, base: LocalDate, countFirstDay: Boolean, today: LocalDate): String = when (mode) {
        Mode.ELAPSED -> {
            val raw = ChronoUnit.DAYS.between(base, today)
            when {
                raw < 0 -> "D-${-raw}"
                raw == 0L && !countFirstDay -> "D-DAY"
                else -> "D+${raw + if (countFirstDay) 1 else 0}"
            }
        }
        Mode.REPEAT -> {
            val d = ChronoUnit.DAYS.between(today, nextOccurrence(base, today))
            if (d == 0L) "D-DAY" else "D-$d"
        }
        Mode.COUNTDOWN -> {
            val d = ChronoUnit.DAYS.between(today, base)
            when {
                d > 0 -> "D-$d"
                d == 0L -> "D-DAY"
                else -> "D+${-d}"
            }
        }
    }

    /** 카드 아래에 보이는 날짜 줄. 반복형은 '매년 3월 30일'. */
    /** 알림에 쓰는 날짜 줄. 화면의 날짜 줄과 같다. */
    fun notiDateLine(mode: Mode, base: LocalDate): String = dateLine(mode, base)

    /** 날짜 줄. 반복형은 "매년 mm.dd", 나머지는 "yyyy.mm.dd". */
    fun dateLine(mode: Mode, base: LocalDate): String =
        if (mode == Mode.REPEAT) "매년 %02d.%02d".format(base.monthValue, base.dayOfMonth)
        else "%04d.%02d.%02d".format(base.year, base.monthValue, base.dayOfMonth)

    /** 100일 단위와 주년 마일스톤. 일수는 당일을 1일로 세면 N일째 날이 기준일 + (N-1)일. */
    fun milestones(
        base: LocalDate,
        countFirstDay: Boolean,
        today: LocalDate,
        horizonDays: Long = 400,
        withDays: Boolean = true,
        withYears: Boolean = true,
    ): List<Milestone> {
        val out = ArrayList<Milestone>()
        val limit = today.plusDays(horizonDays)
        if (withDays) {
            var n = 100
            while (n <= 100_000) {
                val date = base.plusDays((n - if (countFirstDay) 1 else 0).toLong())
                out += Milestone(date, "${n}일", MilestoneKind.DAYS)
                if (date.isAfter(limit)) break
                n += 100
            }
        }
        if (withYears) {
            var k = 1
            while (k <= 300) {
                val date = base.plusYears(k.toLong())
                out += Milestone(date, "${k}주년", MilestoneKind.YEAR)
                if (date.isAfter(limit)) break
                k++
            }
        }
        return out.sortedBy { it.date }
    }

    /** 다가오는 순 정렬 기준일. 경과형은 다음 마일스톤, 지난 카운트다운형은 null(맨 뒤). */
    fun nextDate(
        mode: Mode,
        base: LocalDate,
        countFirstDay: Boolean,
        milestonesOn: Boolean,
        today: LocalDate,
    ): LocalDate? = when (mode) {
        Mode.REPEAT -> nextOccurrence(base, today)
        Mode.COUNTDOWN -> if (base.isBefore(today)) null else base
        Mode.ELAPSED -> {
            if (!milestonesOn) null
            else milestones(base, countFirstDay, today).firstOrNull { !it.date.isBefore(today) }?.date
        }
    }
}
