package com.tasrif.duemitra

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Alarm slots per bill:   0..3 = 7/3/1/0 days before, 4 = daily after due date, 5 = snooze
 * Alarm slots per person: 0 = on return date, 1 = daily after return date, 2 = snooze
 */
object Scheduler {
    const val EX_KIND = "kind"
    const val EX_ID = "id"

    private fun am(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am(c).canScheduleExactAlarms()

    fun billRc(id: Long, slot: Int): Int = 100_000 + (id % 9_000).toInt() * 10 + slot
    fun personRc(id: Long, slot: Int): Int = 200_000 + (id % 9_000).toInt() * 10 + slot

    private fun intent(c: Context, kind: String, id: Long) =
        Intent(c, ReminderReceiver::class.java).putExtra(EX_KIND, kind).putExtra(EX_ID, id)

    private fun set(c: Context, rc: Int, kind: String, id: Long, at: Long) {
        val pi = PendingIntent.getBroadcast(
            c, rc, intent(c, kind, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val m = am(c)
        try {
            if (canExact(c)) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelRc(c: Context, rc: Int) {
        val pi = PendingIntent.getBroadcast(
            c, rc, Intent(c, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am(c).cancel(pi)
            pi.cancel()
        }
    }

    /** Next time "hour:00" that is after [now] and not before [notBefore]. */
    private fun nextDaily(hour: Int, notBefore: Long): Long {
        val now = System.currentTimeMillis()
        var next = Fmt.atHour(now, hour)
        if (next <= now) next = Fmt.addDays(next, 1)
        while (next < notBefore) next = Fmt.addDays(next, 1)
        return next
    }

    fun scheduleBill(c: Context, b: Bill) {
        cancelBill(c, b.id, keepSnooze = true)
        if (b.isPaid || b.id <= 0) return
        val prefs = Prefs(c)
        val hour = prefs.remindHour
        val now = System.currentTimeMillis()
        b.remindDays().forEach { d ->
            val slot = REMIND_OPTIONS.indexOf(d)
            if (slot < 0) return@forEach
            val at = Fmt.atHour(Fmt.addDays(b.dueDate, -d), hour)
            if (at > now) set(c, billRc(b.id, slot), "bill", b.id, at)
        }
        if (prefs.dailyLate) {
            val firstLate = Fmt.atHour(Fmt.addDays(b.dueDate, 1), hour)
            set(c, billRc(b.id, 4), "bill", b.id, nextDaily(hour, firstLate))
        }
    }

    fun cancelBill(c: Context, id: Long, keepSnooze: Boolean = false) {
        for (slot in 0..5) if (!(keepSnooze && slot == 5)) cancelRc(c, billRc(id, slot))
    }

    fun snoozeBill(c: Context, id: Long) {
        val hour = Prefs(c).remindHour
        set(c, billRc(id, 5), "bill", id, Fmt.atHour(Fmt.addDays(System.currentTimeMillis(), 1), hour))
    }

    fun schedulePerson(c: Context, p: Person, balance: Double) {
        cancelPerson(c, p.id, keepSnooze = true)
        if (p.returnDate == 0L || balance == 0.0) return
        val prefs = Prefs(c)
        val hour = prefs.remindHour
        val at = Fmt.atHour(p.returnDate, hour)
        if (at > System.currentTimeMillis()) set(c, personRc(p.id, 0), "person", p.id, at)
        if (prefs.dailyLate) {
            val firstLate = Fmt.atHour(Fmt.addDays(p.returnDate, 1), hour)
            set(c, personRc(p.id, 1), "person", p.id, nextDaily(hour, firstLate))
        }
    }

    fun cancelPerson(c: Context, id: Long, keepSnooze: Boolean = false) {
        for (slot in 0..2) if (!(keepSnooze && slot == 2)) cancelRc(c, personRc(id, slot))
    }

    fun snoozePerson(c: Context, id: Long) {
        val hour = Prefs(c).remindHour
        set(c, personRc(id, 2), "person", id, Fmt.atHour(Fmt.addDays(System.currentTimeMillis(), 1), hour))
    }

    /** Set every reminder again (after restart, update, settings change or app open). */
    suspend fun rescheduleAll(c: Context) {
        val db = AppDb.get(c)
        db.bills().list().forEach { scheduleBill(c, it) }
        val entries = db.khata().entryList()
        db.khata().peopleList().forEach { schedulePerson(c, it, balanceOf(it.id, entries)) }
    }
}
