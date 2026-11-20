package com.tasrif.duemitra

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** An alarm fired: show the reminder if the bill / khata is still pending. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(Scheduler.EX_KIND) ?: return
        val id = intent.getLongExtra(Scheduler.EX_ID, -1L)
        if (id < 0) return
        val c = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDb.get(c)
                if (kind == "bill") {
                    val b = db.bills().get(id)
                    if (b != null && !b.isPaid) {
                        Notifier.bill(c, b)
                        Scheduler.scheduleBill(c, b) // sets the next daily late reminder
                    }
                } else {
                    val p = db.khata().person(id)
                    if (p != null) {
                        val bal = balanceOf(p.id, db.khata().entriesOf(p.id))
                        if (bal != 0.0) Notifier.person(c, p, bal)
                        Scheduler.schedulePerson(c, p, bal)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Buttons inside the notification: "Paid", "Remind tomorrow". */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Scheduler.EX_ID, -1L)
        if (id < 0) return
        val c = context.applicationContext
        val nm = c.getSystemService(NotificationManager::class.java)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_PAID -> {
                        val b = AppDb.get(c).bills().get(id)
                        if (b != null && !b.isPaid) Repo.markPaid(c, b, b.amount, "other", "")
                        nm.cancel(Notifier.billNotifId(id))
                    }
                    ACTION_SNOOZE_BILL -> {
                        Scheduler.snoozeBill(c, id)
                        nm.cancel(Notifier.billNotifId(id))
                    }
                    ACTION_SNOOZE_PERSON -> {
                        Scheduler.snoozePerson(c, id)
                        nm.cancel(Notifier.personNotifId(id))
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAID = "com.tasrif.duemitra.PAID"
        const val ACTION_SNOOZE_BILL = "com.tasrif.duemitra.SNOOZE_BILL"
        const val ACTION_SNOOZE_PERSON = "com.tasrif.duemitra.SNOOZE_PERSON"
    }
}

/** Phone restart / app update / alarm permission change: set all reminders again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Scheduler.rescheduleAll(c)
                Widget.refresh(c)
            } finally {
                pending.finish()
            }
        }
    }
}

object Notifier {
    private const val CHANNEL = "duemitra_reminders"

    fun billNotifId(id: Long) = 300_000 + (id % 9_000).toInt()
    fun personNotifId(id: Long) = 400_000 + (id % 9_000).toInt()

    private fun channel(c: Context, t: Tx): NotificationManager {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, t.s("Bill & khata reminders", "বিল ও খাতার রিমাইন্ডার"),
                NotificationManager.IMPORTANCE_HIGH)
        )
        return nm
    }

    private fun openApp(c: Context, extraKey: String, id: Long, rc: Int): PendingIntent =
        PendingIntent.getActivity(
            c, rc,
            Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(extraKey, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun action(c: Context, act: String, id: Long, rc: Int, label: String): Notification.Action {
        val pi = PendingIntent.getBroadcast(
            c, rc, Intent(c, ActionReceiver::class.java).setAction(act).putExtra(Scheduler.EX_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat_bell), label, pi).build()
    }

    fun bill(c: Context, b: Bill) {
        val t = Tx(Prefs(c).bangla)
        val nm = channel(c, t)
        val d = Fmt.daysLeft(b.dueDate)
        val title = "${b.name} — ${Fmt.dueText(t, d)}"
        val extra = if (b.type == "cc" && b.minDue > 0) " · ${t.s("Min", "ন্যূনতম")} ${Fmt.money(b.minDue)}" else ""
        val text = "${Fmt.money(b.amount)}$extra · ${Fmt.date(b.dueDate, t.bn)}"
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setColor(0xFF0B3D6B.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(c, "openBill", b.id, billNotifId(b.id)))
            .addAction(action(c, ActionReceiver.ACTION_PAID, b.id, billNotifId(b.id) + 1, t.s("Paid", "পরিশোধ করেছি")))
            .addAction(action(c, ActionReceiver.ACTION_SNOOZE_BILL, b.id, billNotifId(b.id) + 2, t.s("Remind tomorrow", "কাল মনে করাও")))
            .setAutoCancel(true)
            .build()
        nm.notify(billNotifId(b.id), n)
    }

    fun person(c: Context, p: Person, bal: Double) {
        val t = Tx(Prefs(c).bangla)
        val nm = channel(c, t)
        val d = Fmt.daysLeft(p.returnDate)
        val title = "${t.s("Khata", "খাতা")}: ${p.name} — ${Fmt.dueText(t, d)}"
        val text = (if (bal > 0) t.s("You will get ", "আপনি পাবেন ") else t.s("You will give ", "আপনি দেবেন ")) + Fmt.money(bal)
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setColor(0xFF0B3D6B.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(c, "openPerson", p.id, personNotifId(p.id)))
            .addAction(action(c, ActionReceiver.ACTION_SNOOZE_PERSON, p.id, personNotifId(p.id) + 1, t.s("Remind tomorrow", "কাল মনে করাও")))
            .setAutoCancel(true)
            .build()
        nm.notify(personNotifId(p.id), n)
    }
}
