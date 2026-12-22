package app.oday.core

import app.oday.data.Ev
import app.oday.data.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class TimelineRow(
    val date: LocalDate,
    val eventId: String,
    val title: String,
    /** 제목 아래에 적는 이름: '1일', '100일', '1주년', 반복형은 '올해', '1년 후'. 이름이 없는 행은 null. */
    val sub: String?,
    val kind: MilestoneKind?,
)

object Timeline {
    /** 반복형 행 이름. 올해를 0으로 센다. */
    fun yearLabel(k: Int): String = when {
        k == 0 -> "올해"
        k < 0 -> "${-k}년 전"
        else -> "${k}년 후"
    }

    /** 타임라인에 보이는 행. 설정에서 100일, 1년 표시를 끄면 그 행이 숨겨지고 등록한 날 '1일' 행은 늘 보인다. */
    fun rows(events: List<Ev>, settings: Settings, today: LocalDate, only: String? = null, horizonDays: Long = 400): List<TimelineRow> {
        val out = ArrayList<TimelineRow>()
        for (e in events) {
            if (only != null && e.id != only) continue
            val base = e.localDate
            when (e.mode) {
                Mode.ELAPSED -> {
                    out += TimelineRow(base, e.id, e.title, if (e.countFirstDay) "1일" else "기준일", MilestoneKind.START)
                    DDay.milestones(base, e.countFirstDay, today, horizonDays = horizonDays, withDays = settings.showHundred, withYears = settings.showYear)
                        .forEach { out += TimelineRow(it.date, e.id, e.title, it.name, it.kind) }
                }
                Mode.REPEAT -> {
                    // 매년 돌아오는 날을 지평선까지 넣는다. 개별 타임라인은 올해부터, 공통 타임라인은 1년 전부터 보여 주고,
                    // 행 이름은 '1년 전', '올해', '1년 후'처럼 올해를 기준으로 적는다.
                    val limit = today.plusDays(horizonDays)
                    var k = if (only != null) 0 else -1
                    while (true) {
                        val d = DDay.safeDate(today.year + k, base.monthValue, base.dayOfMonth)
                        if (d.isAfter(limit)) break
                        out += TimelineRow(d, e.id, e.title, yearLabel(k), null)
                        k++
                    }
                }
                Mode.COUNTDOWN -> {
                    out += TimelineRow(base, e.id, e.title, null, null)
                    // 목표일이 지나도 D+N으로 계속 세므로 목표일 다음 날부터 100일 단위와 주년 행을 잇는다(알림은 없다).
                    DDay.milestones(base, false, today, horizonDays = horizonDays, withDays = settings.showHundred, withYears = settings.showYear)
                        .forEach { out += TimelineRow(it.date, e.id, e.title, it.name, it.kind) }
                }
            }
        }
        return out.sortedWith(compareBy({ it.date }, { it.eventId }))
    }
}

/** 보낼 알림. 제목은 D 표기(D+500, D-DAY, 카드와 같음)이고 주년 알림만 '1주년'처럼 쓴다. 부제는 기념일 이름이다. */
data class PlannedNoti(val at: LocalDateTime, val eventId: String, val title: String, val content: String)

/** 알림 계획. 알림은 당일에만 보낸다. 모든 알림과 그 기념일의 스위치가 모두 켜져 있어야 한다. */
object NotiPlan {
    fun upcoming(events: List<Ev>, settings: Settings, from: LocalDateTime, days: Long = 400): List<PlannedNoti> {
        if (!settings.allNoti) return emptyList()
        val time = LocalTime.of(settings.notiHour, settings.notiMinute)
        val today = from.toLocalDate()
        val last = today.plusDays(days)
        val out = ArrayList<PlannedNoti>()
        fun add(date: LocalDate, ev: Ev, title: String, name: String) {
            val at = LocalDateTime.of(date, time)
            if (!at.isBefore(from) && !date.isAfter(last)) out += PlannedNoti(at, ev.id, title, name.ifBlank { "O-DAY" })
        }
        for (e in events) {
            val base = e.localDate
            when (e.mode) {
                Mode.ELAPSED -> {
                    val ms = DDay.milestones(base, e.countFirstDay, today.minusDays(1), horizonDays = days + 1)
                    ms.forEach {
                        val on = (it.kind == MilestoneKind.DAYS && e.notiHundred) || (it.kind == MilestoneKind.YEAR && e.notiYear)
                        // 주년은 '1주년', '2주년'으로, 100일 단위는 D 표기로 알린다.
                        val count = if (it.kind == MilestoneKind.YEAR) it.name else DDay.label(e.mode, base, e.countFirstDay, it.date)
                        if (on) add(it.date, e, count, e.title)
                    }
                }
                Mode.REPEAT -> if (e.notiDay) {
                    var d = DDay.nextOccurrence(base, today)
                    while (!d.isAfter(last)) {
                        add(d, e, "D-DAY", e.title)
                        d = DDay.nextOccurrence(base, d.plusDays(1))
                    }
                }
                Mode.COUNTDOWN -> if (e.notiDay) add(base, e, "D-DAY", e.title)
            }
        }
        return out.sortedWith(compareBy({ it.at }, { it.eventId }))
    }
}
