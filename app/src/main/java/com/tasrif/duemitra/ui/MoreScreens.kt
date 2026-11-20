@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tasrif.duemitra.*
import kotlinx.coroutines.launch
import java.util.Calendar

/** Small bus so the settings screen notices when the PIN sheet changes the lock. */
object UiBus {
    val lockTick = mutableIntStateOf(0)
}

// ======================= Calendar =======================

@Composable
fun CalendarScreen(data: AppData, act: Actions) {
    val t = tx()
    var offset by rememberSaveable { mutableStateOf(0) }
    var sel by rememberSaveable { mutableStateOf(Fmt.startOfDay(System.currentTimeMillis())) }
    val first = Calendar.getInstance().apply {
        add(Calendar.MONTH, offset); set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val year = first.get(Calendar.YEAR)
    val month = first.get(Calendar.MONTH)
    val lead = first.get(Calendar.DAY_OF_WEEK) - 1
    val dim = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    fun dayOf(ms: Long): Int? {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return if (c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month) c.get(Calendar.DAY_OF_MONTH) else null
    }
    val openBills = data.bills.filter { !it.isPaid }
    val billDays = openBills.mapNotNull { b -> dayOf(b.dueDate)?.let { it to b } }.groupBy({ it.first }, { it.second })
    val khataPeople = data.people.filter { it.returnDate > 0 && balanceOf(it.id, data.entries) != 0.0 }
    val kDays = khataPeople.mapNotNull { p -> dayOf(p.returnDate)?.let { it to p } }.groupBy({ it.first }, { it.second })
    val today = Fmt.startOfDay(System.currentTimeMillis())
    val monthTotal = billDays.values.flatten().sumOf { it.amount }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        DCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset-- }) { Icon(Icons.Filled.ChevronLeft, "previous") }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.monthYear(first.timeInMillis, t.bn), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(t.s("Bills this month ", "এই মাসের বিল ") + Fmt.money(monthTotal), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { offset++ }) { Icon(Icons.Filled.ChevronRight, "next") }
            }
            Spacer(Modifier.height(8.dp))
            val wd = if (t.bn) listOf("র", "সো", "ম", "বু", "বৃ", "শু", "শ") else listOf("S", "M", "T", "W", "T", "F", "S")
            Row { wd.forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            Spacer(Modifier.height(4.dp))
            val cells = lead + dim
            val rows = (cells + 6) / 7
            for (r in 0 until rows) {
                Row {
                    for (col in 0 until 7) {
                        val day = r * 7 + col - lead + 1
                        if (day < 1 || day > dim) { Spacer(Modifier.weight(1f).height(46.dp)); continue }
                        val ms = Calendar.getInstance().apply { set(year, month, day, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                        val isSel = ms == sel
                        val isToday = ms == today
                        val bl = billDays[day]
                        val late = bl?.any { Fmt.daysLeft(it.dueDate) < 0 } == true
                        Column(
                            Modifier.weight(1f).height(46.dp).padding(2.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .then(if (isToday && !isSel) Modifier.border(1.5.dp, Info, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable { sel = ms },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                        ) {
                            Text(t.n(day), fontSize = 14.sp, color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (bl != null) Box(Modifier.size(6.dp).clip(CircleShape).background(if (late) Danger else Saffron))
                                if (kDays[day] != null) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF7C3AED)))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend(Saffron, t.s("Bill", "বিল")); Legend(Danger, t.s("Late", "দেরি")); Legend(Color(0xFF7C3AED), t.s("Khata return", "খাতার ফেরত"))
            }
        }
        SectionTitle(Fmt.date(sel, t.bn))
        val selDay = dayOf(sel)
        val bl = selDay?.let { billDays[it] } ?: emptyList()
        val kl = selDay?.let { kDays[it] } ?: emptyList()
        if (bl.isEmpty() && kl.isEmpty()) Text(t.s("Nothing on this day", "এই দিনে কিছু নেই"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        bl.forEach { b -> BillRow(b) { act.open(Sheet.BillDetail(b.id)) } }
        kl.forEach { p -> PersonRow(p, balanceOf(p.id, data.entries), null) { act.open(Sheet.PersonS(p.id)) } }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ======================= Reports =======================

@Composable
fun ReportsScreen(data: AppData, grp: String, onGrp: (String) -> Unit) {
    val t = tx()
    val (gOpts, gIcons) = groupOptions(t)
    val billGrp = data.bills.associate { it.id to it.grp }
    val months = (5 downTo 0).map { k ->
        val m = Calendar.getInstance().apply { add(Calendar.MONTH, -k); set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        val sum = data.payments.filter { sameMonth(it.paidAt, m) && (grp == "all" || billGrp[it.billId] == grp) }.sumOf { it.amount }
        m to sum
    }
    val maxV = (months.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    val avg = months.dropLast(1).map { it.second }.average().let { if (it.isNaN()) 0.0 else it }
    val next30 = data.bills.filter { !it.isPaid && Fmt.daysLeft(it.dueDate) <= 30 }
    val byType = next30.filter { grp == "all" || it.grp == grp }.groupBy { it.type }.mapValues { e -> e.value.sumOf { it.amount } }.toList().sortedByDescending { it.second }
    val typeMax = (byType.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    val byGrp = next30.groupBy { it.grp }.mapValues { e -> e.value.sumOf { it.amount } }
    val bal = data.people.associateWith { balanceOf(it.id, data.entries) }
    val get = bal.values.filter { it > 0 }.sum()
    val give = -bal.values.filter { it < 0 }.sum()
    val top = bal.filter { it.value > 0 }.toList().sortedByDescending { it.second }.take(3)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        ChipRow(gOpts, grp, onGrp, gIcons)
        Spacer(Modifier.height(12.dp))
        DCard(Modifier.fillMaxWidth()) {
            Text(t.s("Bills paid per month", "মাস অনুযায়ী বিলের খরচ"), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                months.forEachIndexed { i, (m, v) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (v > 0) Text(if (v >= 1000) String.format("%.1fk", v / 1000) else v.toInt().toString(), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(
                            Modifier.fillMaxWidth().height((110 * (v / maxV)).toInt().coerceAtLeast(3).dp)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(if (i == months.size - 1) Teal else Color(0xFF93C5FD))
                        )
                        Text(Fmt.monthShort(m, t.bn), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(t.s("Average per month ", "মাসে গড় খরচ ") + Fmt.money(avg), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        DCard(Modifier.fillMaxWidth()) {
            Text(t.s("Khata summary", "খাতার হিসাব"), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniBox(t.s("To get", "পাবো"), Fmt.money(get), Color(0xFF065F46), Color(0xFFD1FAE5), Modifier.weight(1f))
                MiniBox(t.s("To give", "দেবো"), Fmt.money(give), Color(0xFF991B1B), Color(0xFFFEE2E2), Modifier.weight(1f))
            }
            if (top.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(t.s("Owes you the most", "সবচেয়ে বেশি বাকি"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                top.forEach { (p, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(p.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Fmt.money(v), color = Success, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DCard(Modifier.fillMaxWidth()) {
            Text(t.s("Bills in next 30 days — whose", "আগামী ৩০ দিনের বিল: কার কত"), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GROUPS.forEach { g ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(g.icon, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text(t.s(g.en, g.bn), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(Fmt.money(byGrp[g.key] ?: 0.0), fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DCard(Modifier.fillMaxWidth()) {
            Text(t.s("Bills in next 30 days — by type", "আগামী ৩০ দিনের বিল: কোন খাতে কত"), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (byType.isEmpty()) Text(t.s("Nothing due", "কিছু বাকি নেই"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            byType.forEach { (k, v) ->
                val bt = billType(k)
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TypeIcon(k, 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row { Text(t.s(bt.en, bt.bn), fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(Fmt.money(v), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.height(4.dp))
                        Bar((v / typeMax).toFloat(), bt.color, height = 6.dp)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun MiniBox(label: String, value: String, fg: Color, bg: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(10.dp)) {
        Text(label, fontSize = 11.sp, color = fg)
        Text(value, fontWeight = FontWeight.Bold, color = fg, fontSize = 17.sp)
    }
}

// ======================= Settings =======================

@Composable
fun SettingsScreen(
    prefs: Prefs, session: Session, bn: Boolean, dark: Boolean,
    onLang: (Boolean) -> Unit, onDark: (Boolean) -> Unit, onLogin: () -> Unit, onLogout: () -> Unit,
    data: AppData, act: Actions
) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var resumeTick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumeTick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val notifOn = remember(resumeTick) { c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }
    val exactOn = remember(resumeTick) { Scheduler.canExact(c) }
    val lockTick = UiBus.lockTick.intValue
    val lockOn = remember(lockTick, resumeTick) { prefs.lockOn && prefs.pinHash.isNotBlank() }
    var hour by remember { mutableStateOf(prefs.remindHour) }
    var daily by remember { mutableStateOf(prefs.dailyLate) }
    var confirmRestore by remember { mutableStateOf(false) }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            act.toast(if (Backup.export(c, uri)) t.s("Backup saved", "ব্যাকআপ সেভ হয়েছে") else t.s("Backup failed", "ব্যাকআপ করা গেল না"))
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            act.toast(if (Backup.import(c, uri)) t.s("Everything restored", "সব ফিরিয়ে আনা হয়েছে") else t.s("This is not a DueMitra backup file", "এটা DueMitra-র ব্যাকআপ ফাইল নয়"))
        }
    }
    val report = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val lines = mutableListOf<Pdf.Line>()
            lines += Pdf.Line(t.s("Pending bills", "বাকি বিল"), bold = true)
            val open = data.bills.filter { !it.isPaid }.sortedBy { it.dueDate }
            open.forEach { b -> lines += Pdf.Line(Fmt.date(b.dueDate, t.bn) + "  " + b.name.take(40), Fmt.money(b.amount)) }
            lines += Pdf.Line(t.s("Total", "মোট"), Fmt.money(open.sumOf { it.amount }), bold = true)
            lines += Pdf.Line("")
            lines += Pdf.Line(t.s("Khata", "খাতা"), bold = true)
            data.people.forEach { p ->
                val b = balanceOf(p.id, data.entries)
                if (b != 0.0) lines += Pdf.Line(p.name.take(40), (if (b > 0) t.s("get ", "পাবো ") else t.s("give ", "দেবো ")) + Fmt.money(b),
                    color = if (b > 0) 0xFF059669.toInt() else 0xFFDC2626.toInt())
            }
            val ok = Pdf.write(c, uri, "DueMitra " + t.s("report", "রিপোর্ট"),
                (if (session.name.isNotBlank()) session.name + " · " else "") + Fmt.date(System.currentTimeMillis(), t.bn), lines)
            act.toast(if (ok) t.s("PDF saved", "PDF সেভ হয়েছে") else t.s("Could not save PDF", "PDF সেভ করা গেল না"))
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        // Safety banner
        Card(
            onClick = { act.open(Sheet.Safety) }, shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)), modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, null, tint = Color(0xFF065F46), modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.s("Why DueMitra is safe", "DueMitra নিরাপদ কেন"), fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                    Text(t.s("No bank details · data stays on phone", "ব্যাংকের তথ্য নেই · সব ফোনেই থাকে"), fontSize = 12.sp, color = Color(0xFF065F46))
                }
                Icon(Icons.Filled.ChevronRight, null, tint = Color(0xFF065F46))
            }
        }

        if (!notifOn || !exactOn) {
            Spacer(Modifier.height(10.dp))
            if (!notifOn) PermissionCard(t.s("Notifications are OFF — reminders won't show", "নোটিফিকেশন বন্ধ — রিমাইন্ডার দেখাবে না"), t.s("Turn on", "চালু করুন")) {
                runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            if (!exactOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PermissionCard(t.s("Allow 'Alarms & reminders' for on-time reminders", "ঠিক সময়ে রিমাইন্ডারের জন্য 'Alarms & reminders' অনুমতি দিন"), t.s("Allow", "অনুমতি দিন")) {
                runCatching { c.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }

        SectionTitle(t.s("Account", "অ্যাকাউন্ট"))
        DCard(Modifier.fillMaxWidth()) {
            if (session.loggedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(session.name.ifBlank { "D" }, 1, 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(session.name, fontWeight = FontWeight.Bold)
                        Text(session.email, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onLogout) { Text(t.s("Log out", "লগআউট"), color = Danger) }
                }
            } else {
                Text(t.s("Using without login", "লগইন ছাড়া চালাচ্ছেন"), fontWeight = FontWeight.SemiBold)
                Text(t.s("Log in with Gmail to use khata and customer messages.", "খাতা আর গ্রাহককে মেসেজ চালাতে Gmail দিয়ে লগইন করুন।"),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                BigButton(t.s("Log in with Gmail", "Gmail দিয়ে লগইন"), Icons.Filled.Email, Navy, Modifier.fillMaxWidth()) { onLogin() }
            }
        }

        SectionTitle(t.s("App", "অ্যাপ"))
        DCard(Modifier.fillMaxWidth()) {
            SetRow(Icons.Filled.Language, t.s("Language", "ভাষা"), null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = bn, onClick = { onLang(true); scope.launch { Widget.refresh(c) } }, label = { Text("বাংলা") })
                    FilterChip(selected = !bn, onClick = { onLang(false); scope.launch { Widget.refresh(c) } }, label = { Text("English") })
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.DarkMode, t.s("Dark mode", "ডার্ক মোড"), t.s("Easy on eyes at night", "রাতে চোখে আরাম")) {
                Switch(checked = dark, onCheckedChange = { onDark(it) })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.Lock, t.s("App lock (PIN)", "অ্যাপ লক (PIN)"), t.s("PIN stays only on this phone", "PIN শুধু এই ফোনেই থাকে")) {
                Switch(checked = lockOn, onCheckedChange = { on ->
                    if (on) act.open(Sheet.PinSet) else { prefs.lockOn = false; UiBus.lockTick.intValue++ ; act.toast(t.s("App lock off", "অ্যাপ লক বন্ধ")) }
                })
            }
            if (lockOn) TextButton(onClick = { act.open(Sheet.PinSet) }) { Text(t.s("Change PIN", "PIN বদলান")) }
        }

        SectionTitle(t.s("Reminders", "রিমাইন্ডার"))
        DCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = Info)
                Spacer(Modifier.width(12.dp))
                Text(t.s("Reminder time", "রিমাইন্ডারের সময়"), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            ChipRow(
                listOf(7, 8, 9, 10, 12, 18, 20).map { h ->
                    h.toString() to (if (h < 12) t.s("$h AM", "সকাল ${t.n(h)}টা") else if (h == 12) t.s("12 PM", "দুপুর ১২টা") else t.s("${h - 12} PM", (if (h < 18) "বিকেল " else "সন্ধ্যা ") + t.n(h - 12) + "টা"))
                },
                hour.toString(),
                { v -> hour = v.toInt(); prefs.remindHour = hour; scope.launch { Scheduler.rescheduleAll(c) }; act.toast(t.s("Reminder time saved", "রিমাইন্ডারের সময় সেভ হয়েছে")) }
            )
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.Repeat, t.s("Daily reminder when late", "দেরি হলে রোজ মনে করাবে"), t.s("Bills and khata return dates", "বিল আর খাতার ফেরতের তারিখ")) {
                Switch(checked = daily, onCheckedChange = { daily = it; prefs.dailyLate = it; scope.launch { Scheduler.rescheduleAll(c) } })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.Widgets, t.s("Home screen widget", "হোম স্ক্রিন উইজেট"), t.s("See next bills without opening the app", "অ্যাপ না খুলেই সামনের বিল দেখুন")) {
                TextButton(onClick = {
                    val mgr = AppWidgetManager.getInstance(c)
                    if (mgr.isRequestPinAppWidgetSupported) mgr.requestPinAppWidget(ComponentName(c, DueWidget::class.java), null, null)
                    else act.toast(t.s("Long-press the home screen → Widgets → DueMitra", "হোম স্ক্রিনে লম্বা চাপুন → Widgets → DueMitra"))
                }) { Text(t.s("Add", "যোগ করুন")) }
            }
        }

        SectionTitle(t.s("Backup & reports", "ব্যাকআপ ও রিপোর্ট"))
        DCard(Modifier.fillMaxWidth()) {
            SetRow(Icons.Filled.CloudUpload, t.s("Backup", "ব্যাকআপ"), t.s("Save bills + khata to phone or Google Drive", "বিল + খাতা ফোনে বা Google Drive-এ রাখুন")) {
                TextButton(onClick = { backup.launch("DueMitra-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) + ".json") }) { Text(t.s("Save", "সেভ")) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.CloudDownload, t.s("Restore", "ব্যাকআপ থেকে ফেরত"), t.s("New phone? Get everything back", "নতুন ফোনে সব ফিরিয়ে আনুন")) {
                TextButton(onClick = { confirmRestore = true }) { Text(t.s("Restore", "ফেরত")) }
            }
            if (confirmRestore) {
                Note(t.s("Restore will REPLACE all bills and khata on this phone with the backup file. Photos are not in backups.",
                    "ফেরত আনলে এই ফোনের সব বিল আর খাতা মুছে ব্যাকআপ ফাইলের হিসাব বসবে। ছবি ব্যাকআপে থাকে না।"),
                    Icons.Filled.Warning, Color(0xFF92400E), Color(0xFFFEF3C7))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { confirmRestore = false }, modifier = Modifier.weight(1f)) { Text(t.s("Cancel", "বাতিল")) }
                    Button(onClick = { confirmRestore = false; restore.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Warn)) { Text(t.s("Choose file", "ফাইল বাছুন")) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SetRow(Icons.Filled.PictureAsPdf, t.s("PDF report", "PDF রিপোর্ট"), t.s("Pending bills + khata", "বাকি বিল + খাতা")) {
                TextButton(onClick = { report.launch("DueMitra-report.pdf") }) { Text("PDF") }
            }
        }

        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LogoTile(44)
            Spacer(Modifier.height(8.dp))
            Text("DueMitra 1.0", fontWeight = FontWeight.Bold)
            Text("by ${Config.BRAND}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = {
                runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Config.SUPPORT_EMAIL)).putExtra(Intent.EXTRA_SUBJECT, "DueMitra help").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Icon(Icons.Filled.Email, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(Config.SUPPORT_EMAIL, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionCard(text: String, button: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFFEF3C7)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Warning, null, tint = Color(0xFF92400E))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFF92400E), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = Warn), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(button, fontSize = 12.sp) }
    }
}

@Composable
private fun SetRow(icon: ImageVector, title: String, sub: String?, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Info)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
fun PinSetSheet(act: Actions) {
    val t = tx()
    val prefs = Prefs(LocalContext.current)
    var first by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    SheetTitle(if (first.isEmpty()) t.s("Set a 4-digit PIN", "৪ সংখ্যার PIN দিন") else t.s("Type the PIN again", "PIN আবার লিখুন"), null, act.close)
    Spacer(Modifier.height(16.dp))
    BasicTextField(
        value = pin,
        onValueChange = { v ->
            val d = v.filter { it.isDigit() }.take(4)
            pin = d; err = ""
            if (d.length == 4) {
                if (first.isEmpty()) { first = d; pin = "" }
                else if (first == d) {
                    prefs.pinHash = Fmt.sha256(d); prefs.lockOn = true; UiBus.lockTick.intValue++
                    act.close(); act.toast(t.s("App lock on", "অ্যাপ লক চালু হয়েছে"))
                } else { err = t.s("PINs did not match. Start again.", "দুবারের PIN মেলেনি। আবার শুরু করুন।"); first = ""; pin = "" }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                for (i in 0 until 4) {
                    Box(
                        Modifier.padding(horizontal = 8.dp).size(56.dp).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(if (i == pin.length) 2.dp else 1.dp, if (i == pin.length) Teal else MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) { if (i < pin.length) Box(Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface)) }
                }
            }
        }
    )
    ErrorText(err)
    Spacer(Modifier.height(12.dp))
    Note(t.s("If you forget the PIN, you must clear the app data (bills will be lost unless you have a backup).",
        "PIN ভুলে গেলে অ্যাপের ডেটা মুছতে হবে (ব্যাকআপ না থাকলে হিসাব হারাবে)।"), Icons.Filled.Info, Color(0xFF92400E), Color(0xFFFEF3C7))
}
