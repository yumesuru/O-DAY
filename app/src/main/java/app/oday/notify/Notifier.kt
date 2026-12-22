package app.oday.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import app.oday.MainActivity
import app.oday.R
import app.oday.core.DDay
import app.oday.core.NotiPlan
import app.oday.data.Store
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 상단바 고정 알림과 기념일 알림.
 * 고정 알림은 알림창 '진행 중' 칸에 하나씩 늘 떠 있고 매일 자정에 숫자가 바뀐다.
 * 기념일 알림은 당일 설정한 알림 시각에 보낸다.
 */
object Notifier {
    const val CH_PIN = "pinned"
    const val CH_EVENT = "events"
    const val CH_APP = "app"
    private const val RC_MIDNIGHT = 1
    private const val RC_DUE = 2
    private const val PIN_BASE = 10_000

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_PIN, "상단바 고정", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(CH_EVENT, "기념일 알림", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_APP, "앱 안내", NotificationManager.IMPORTANCE_LOW))
    }

    private fun open(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** 누르면 그 기념일의 상세 화면이 열린다. 알림마다 요청 번호를 달리해 서로 덮어쓰지 않게 한다. */
    private fun openEvent(ctx: Context, eventId: String, rc: Int) = PendingIntent.getActivity(
        ctx, rc, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("go", "event:$eventId"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun builder(ctx: Context, ch: String) = Notification.Builder(ctx, ch)
        .setSmallIcon(R.drawable.ic_noti_d)
        .setContentIntent(open(ctx))
        .setShowWhen(false)

    fun rescheduleAll(ctx: Context) {
        val app = ctx.applicationContext
        channels(app)
        val store = Store(File(app.filesDir, "oday"))
        val events = store.loadEvents()
        val settings = store.loadSettings()
        val nm = app.getSystemService(NotificationManager::class.java)
        val today = LocalDate.now()

        // 고정 알림: 켠 기념일마다 하나씩, 껐거나 지운 기념일의 알림은 지운다.
        val keep = HashSet<Int>()
        events.filter { it.pin }.forEach { e ->
            val id = PIN_BASE + (e.id.hashCode() and 0xFFFF)
            keep += id
            val title = e.title.ifBlank { "O-DAY" }
            val big = DDay.label(e.mode, e.localDate, e.countFirstDay, today)
            val rv = android.widget.RemoteViews(app.packageName, R.layout.noti_pin).apply {
                setTextViewText(R.id.noti_title, title); setTextViewText(R.id.noti_big, big); setTextViewText(R.id.noti_sub, DDay.notiDateLine(e.mode, e.localDate))
            }
            val n = builder(app, CH_PIN)
                .setContentIntent(openEvent(app, e.id, id))
                .setContentTitle(title)
                .setContentText(big + "  " + DDay.notiDateLine(e.mode, e.localDate))
                .setStyle(Notification.DecoratedCustomViewStyle())
                .setCustomContentView(rv)
                .setWhen(today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()).setShowWhen(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .build()
            if (canNotify(app)) nm.notify(id, n)
        }
        nm.activeNotifications.filter { it.id >= PIN_BASE && it.id < PIN_BASE + 0x10000 && it.id !in keep }.forEach { nm.cancel(it.id) }

        val am = app.getSystemService(AlarmManager::class.java)
        // 다음 자정
        val midnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(app, am, RC_MIDNIGHT, midnight)
        // 다음 기념일 알림 하나
        val next = NotiPlan.upcoming(events, settings, LocalDateTime.now()).firstOrNull()
        if (next != null) setAlarm(app, am, RC_DUE, next.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        else cancelAlarm(app, am, RC_DUE)
    }

    /** 알림 시각이 된 기념일 알림을 보낸다. 같은 날 여러 개여도 합치지 않는다. */
    fun fireDue(ctx: Context) {
        val app = ctx.applicationContext
        channels(app)
        val store = Store(File(app.filesDir, "oday"))
        val settings = store.loadSettings()
        val now = LocalDateTime.now()
        val prefs = app.getSharedPreferences("noti", Context.MODE_PRIVATE)
        val lastMs = prefs.getLong("lastFired", now.minusMinutes(2).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val last = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(lastMs), ZoneId.systemDefault())
        val due = NotiPlan.upcoming(store.loadEvents(), settings, last.toLocalDate().atStartOfDay())
            .filter { it.at.isAfter(last) && !it.at.isAfter(now) }
        val nm = app.getSystemService(NotificationManager::class.java)
        if (canNotify(app)) due.forEach {
            val nid = (it.eventId + it.at).hashCode()
            val n = builder(app, CH_EVENT).setContentIntent(openEvent(app, it.eventId, nid)).setContentTitle(it.title).setContentText(it.content).setWhen(System.currentTimeMillis()).setShowWhen(true).setAutoCancel(true).build()
            nm.notify(nid, n)
        }
        prefs.edit().putLong("lastFired", now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).apply()
        rescheduleAll(app)
    }

    private const val ID_UPDATE = 9001
    private const val ID_BATTERY = 9002

    /** 앱 안내: 새 버전이 나왔을 때(버전마다 한 번). */
    fun updateNotice(ctx: Context, version: String) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences("noti", Context.MODE_PRIVATE)
        if (prefs.getString("updateNotified", null) == version || !canNotify(app)) return
        channels(app)
        val i = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("go", "version")
        val pi = PendingIntent.getActivity(app, 3, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = builder(app, CH_APP).setContentTitle("v$version 출시").setContentText("눌러서 업데이트")
            .setContentIntent(pi).setWhen(System.currentTimeMillis()).setShowWhen(true).setAutoCancel(true).build()
        app.getSystemService(NotificationManager::class.java).notify(ID_UPDATE, n)
        prefs.edit().putString("updateNotified", version).apply()
    }

    /** 앱 안내: 배터리 사용량 최적화 제외가 꺼져 있을 때 한 번 알려 준다. 켜면 다시 알릴 수 있게 표시를 지운다. */
    fun batteryNotice(ctx: Context) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences("noti", Context.MODE_PRIVATE)
        val exempt = app.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName)
        if (exempt) { prefs.edit().remove("batteryNotified").apply(); app.getSystemService(NotificationManager::class.java).cancel(ID_BATTERY); return }
        if (prefs.getBoolean("batteryNotified", false) || !canNotify(app)) return
        channels(app)
        val n = builder(app, CH_APP).setContentTitle("알림이 정확한 시각에 오지 않을 수 있습니다.")
            .setContentText("배터리 사용량 최적화 제외를 켜 주세요.").setWhen(System.currentTimeMillis()).setShowWhen(true).setAutoCancel(true).build()
        app.getSystemService(NotificationManager::class.java).notify(ID_BATTERY, n)
        prefs.edit().putBoolean("batteryNotified", true).apply()
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun pi(ctx: Context, rc: Int) = PendingIntent.getBroadcast(
        ctx, rc, Intent(ctx, AlarmReceiver::class.java).setAction("app.oday.ALARM_$rc"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun setAlarm(ctx: Context, am: AlarmManager, rc: Int, at: Long) {
        val p = pi(ctx, rc)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
    }

    private fun cancelAlarm(ctx: Context, am: AlarmManager, rc: Int) = am.cancel(pi(ctx, rc))
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifier.fireDue(context)
    }
}

/** 기기를 다시 켤 때, 날짜나 시간대를 바꿀 때, 앱을 업데이트할 때 같은 방식으로 다시 계산한다. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifier.rescheduleAll(context)
    }
}
