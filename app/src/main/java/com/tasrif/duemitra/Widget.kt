package com.tasrif.duemitra

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget: next 3 bills + khata totals. */
class DueWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val c = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Widget.refresh(c) } finally { pending.finish() }
        }
    }
}

object Widget {
    suspend fun refresh(c: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(c)
            val ids = mgr.getAppWidgetIds(ComponentName(c, DueWidget::class.java))
            if (ids.isEmpty()) return
            val t = Tx(Prefs(c).bangla)
            val db = AppDb.get(c)
            val next = db.bills().list().filter { !it.isPaid }.sortedBy { it.dueDate }.take(3)
            val entries = db.khata().entryList()
            var get = 0.0
            var give = 0.0
            db.khata().peopleList().forEach {
                val b = balanceOf(it.id, entries)
                if (b > 0) get += b else give -= b
            }
            val rv = RemoteViews(c.packageName, R.layout.widget_due)
            rv.setTextViewText(R.id.w_title, "DueMitra · " + t.s("Next bills", "সামনের বিল"))
            val lineIds = listOf(R.id.w_l1, R.id.w_l2, R.id.w_l3)
            lineIds.forEachIndexed { i, vid ->
                val b = next.getOrNull(i)
                rv.setTextViewText(
                    vid,
                    if (b == null) (if (i == 0) t.s("No pending bills", "কোনো বাকি বিল নেই") else "")
                    else "${b.name} · ${Fmt.money(b.amount)} · ${Fmt.dueText(t, Fmt.daysLeft(b.dueDate))}"
                )
            }
            rv.setTextViewText(R.id.w_k, t.s("Khata: get ", "খাতা: পাবো ") + Fmt.money(get) + t.s(" · give ", " · দেবো ") + Fmt.money(give))
            val open = PendingIntent.getActivity(
                c, 1, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.w_root, open)
            ids.forEach { mgr.updateAppWidget(it, rv) }
        } catch (e: Exception) {
            // widget is optional; never crash the app because of it
        }
    }
}
