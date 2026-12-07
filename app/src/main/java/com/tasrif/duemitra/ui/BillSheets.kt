@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.tasrif.duemitra.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasrif.duemitra.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val UPI_APPS = listOf(
    "com.google.android.apps.nbu.paisa.user" to "Google Pay",
    "com.phonepe.app" to "PhonePe",
    "net.one97.paytm" to "Paytm",
    "in.org.npci.upiapp" to "BHIM",
    "in.amazon.mShop.android.shopping" to "Amazon Pay"
)

@Composable
fun BillDetailSheet(id: Long, data: AppData, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val b = data.bills.firstOrNull { it.id == id }
    if (b == null) { SheetTitle(t.s("Bill not found", "বিল পাওয়া যায়নি"), null, act.close); return }
    val s = billStatus(b, t)
    val bt = billType(b.type)
    var confirmDel by remember { mutableStateOf(false) }
    var upiMenu by remember { mutableStateOf(false) }
    val installedUpi = remember { UPI_APPS.filter { c.packageManager.getLaunchIntentForPackage(it.first) != null } }

    Row(verticalAlignment = Alignment.CenterVertically) {
        BillIcon(b, 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(b.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val bkD = bankOf(b)
            if (bkD != null) Text(bkD.full + (if (b.last4.isNotBlank()) " · ••" + b.last4 else ""), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = bkD.color)
            Text("${t.s(bt.en, bt.bn)} · ${t.s(grpOf(b.grp).en, grpOf(b.grp).bn)} · ${t.s(repeatOf(b.repeat).en, repeatOf(b.repeat).bn)}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Pill(s.label, s.fg, s.bg)
    }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(if (b.type == "cc") t.s("Total due", "মোট বকেয়া") else t.s("Amount", "পরিমাণ"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Fmt.money(b.amount), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (b.type == "cc" && b.minDue > 0) Text(t.s("Minimum ", "ন্যূনতম ") + Fmt.money(b.minDue), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(t.s("Due date", "শেষ তারিখ"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Fmt.date(b.dueDate, t.bn), fontWeight = FontWeight.SemiBold)
            Text(billDueText(b, t), fontSize = 13.sp, color = s.fg, fontWeight = FontWeight.SemiBold)
        }
    }
    if (b.type == "loan" && b.emiTotal > 0) {
        Spacer(Modifier.height(12.dp))
        Row {
            Text(t.s("EMIs paid ", "কিস্তি দেওয়া ") + t.n(b.emiDone) + "/" + t.n(b.emiTotal), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(t.s("Left ", "বাকি ") + Fmt.money((b.emiTotal - b.emiDone) * b.amount), fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        Bar(b.emiDone.toFloat() / b.emiTotal, Teal)
    }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp)) {
        val rem = b.remindDays().sortedDescending().joinToString(", ") { if (it == 0) t.s("due day", "শেষ দিনে") else t.s("${it}d before", "${t.n(it)} দিন আগে") }
        Row {
            Icon(Icons.Filled.NotificationsActive, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(rem.ifEmpty { t.s("No reminder", "কোনো রিমাইন্ডার নেই") } + if (Prefs(c).dailyLate) t.s(" + daily if late", " + দেরি হলে রোজ") else "", fontSize = 13.sp)
        }
        if (b.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Row {
                Icon(Icons.AutoMirrored.Filled.StickyNote2, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(b.note, fontSize = 13.sp)
            }
        }
    }

    if (!b.isPaid) {
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(t.s("Mark paid", "পরিশোধ করেছি"), Icons.Filled.Check, Teal, Modifier.weight(1f)) { act.open(Sheet.Pay(b.id, false)) }
            if (b.type == "cc" && b.minDue > 0)
                BigButton(t.s("Paid min", "ন্যূনতম দিয়েছি"), null, Color(0xFF7C3AED), Modifier.weight(1f)) { act.open(Sheet.Pay(b.id, true)) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { Scheduler.snoozeBill(c, b.id); act.toast(t.s("Will remind you tomorrow", "কাল আবার মনে করাবো")) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Snooze, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(t.s("Tomorrow", "কাল মনে করাও"), fontSize = 12.sp, maxLines = 1)
            }
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = {
                    if (installedUpi.isEmpty()) act.toast(t.s("No UPI app found on this phone", "এই ফোনে কোনো UPI অ্যাপ পাওয়া যায়নি")) else upiMenu = true
                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Filled.QrCode, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(t.s("Pay UPI", "UPI-তে দিন"), fontSize = 12.sp, maxLines = 1)
                }
                DropdownMenu(expanded = upiMenu, onDismissRequest = { upiMenu = false }) {
                    installedUpi.forEach { (pkg, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            upiMenu = false
                            c.packageManager.getLaunchIntentForPackage(pkg)?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        })
                    }
                }
            }
            OutlinedButton(onClick = {
                val msg = t.s("Reminder: ${b.name} — ${Fmt.money(b.amount)}, due ${Fmt.date(b.dueDate, false)}.",
                    "মনে করিয়ে দিচ্ছি: ${b.name} — ${Fmt.money(b.amount)}, শেষ তারিখ ${Fmt.date(b.dueDate, true)}।") + "\n— DueMitra"
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg)
                c.startActivity(Intent.createChooser(send, t.s("Share", "শেয়ার করুন")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(t.s("Share", "শেয়ার"), fontSize = 12.sp, maxLines = 1)
            }
        }
    }

    SectionTitle(t.s("Payment history", "আগের পেমেন্ট"))
    val pays = data.payments.filter { it.billId == b.id }.take(10)
    if (pays.isEmpty()) Text(t.s("No payments yet", "এখনো কোনো পেমেন্ট নেই"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    pays.forEach { p ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.date(p.paidAt, t.bn), fontSize = 14.sp)
                val m = METHODS.firstOrNull { it.first == p.method }
                Text(if (m != null) t.s(m.second, m.third) else p.method, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (p.photo.isNotBlank()) { Thumb(p.photo, 36.dp); Spacer(Modifier.width(8.dp)) }
            Text(Fmt.money(p.amount), fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }

    Spacer(Modifier.height(16.dp))
    if (confirmDel) {
        Text(t.s("Delete this bill and its history?", "এই বিল আর তার সব হিসাব মুছে ফেলবেন?"), color = Danger, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { confirmDel = false }, modifier = Modifier.weight(1f)) { Text(t.s("No", "না")) }
            BigButton(t.s("Delete", "মুছুন"), Icons.Filled.Delete, Danger, Modifier.weight(1f)) {
                scope.launch {
                    val (old, oldPays) = Repo.deleteBill(c, b)
                    act.close()
                    act.undo(t.s("Bill deleted", "বিল মুছে ফেলা হয়েছে")) { Repo.restoreBill(c, old, oldPays) }
                }
            }
        }
    } else {
        Row {
            TextButton(onClick = { confirmDel = true }) { Icon(Icons.Filled.Delete, null, tint = Danger); Spacer(Modifier.width(4.dp)); Text(t.s("Delete", "মুছুন"), color = Danger) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { act.open(Sheet.BillForm(b.id, b.type)) }) { Icon(Icons.Filled.Edit, null); Spacer(Modifier.width(4.dp)); Text(t.s("Edit", "এডিট")) }
        }
    }
}

@Composable
fun BillFormSheet(id: Long, initialType: String?, data: AppData, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val old = data.bills.firstOrNull { it.id == id }
    var type by remember { mutableStateOf(old?.type ?: initialType) }

    if (type == null) {
        SheetTitle(t.s("What kind of bill?", "কোন ধরনের বিল?"), null, act.close)
        Spacer(Modifier.height(8.dp))
        BILL_TYPES.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                row.forEach { bt ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .clickable { type = bt.key }.padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TypeIcon(bt.key, 40.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(t.s(bt.en, bt.bn), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 13.sp, maxLines = 2)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        return
    }

    val ty = type!!
    val bt = billType(ty)
    var name by remember(ty) { mutableStateOf(old?.name ?: t.s(bt.en, bt.bn)) }
    // credit card: which bank (key from BANKS, or "oth" + typed name) and optional last 4 digits
    var nameAuto by remember(ty) { mutableStateOf(old == null) }
    var bankSel by remember { mutableStateOf(
        when {
            old == null -> ""
            old.bank.isNotBlank() && BANKS.any { it.key == old.bank } -> old.bank
            old.bank.isNotBlank() -> "oth"
            else -> bankOf(old)?.key?.takeIf { it != "custom" } ?: ""
        }) }
    var otherBank by remember { mutableStateOf(if (old != null && old.bank.isNotBlank() && BANKS.none { it.key == old.bank }) old.bank else "") }
    var last4 by remember { mutableStateOf(old?.last4 ?: "") }
    fun autoName(short: String) { if (nameAuto && short.isNotBlank()) name = t.s("$short credit card", "$short ক্রেডিট কার্ড") }
    var amount by remember { mutableStateOf(old?.amount?.let { Fmt.money(it).removePrefix("₹") } ?: "") }
    var minDue by remember { mutableStateOf(old?.minDue?.takeIf { it > 0 }?.let { Fmt.money(it).removePrefix("₹") } ?: "") }
    var emiTotal by remember { mutableStateOf(old?.emiTotal?.takeIf { it > 0 }?.toString() ?: "") }
    var emiDone by remember { mutableStateOf(old?.emiDone?.takeIf { it > 0 }?.toString() ?: "") }
    var due by remember { mutableStateOf(old?.dueDate ?: Fmt.atHour(Fmt.addDays(System.currentTimeMillis(), 7), 9)) }
    var grp by remember { mutableStateOf(old?.grp ?: "me") }
    var rep by remember(ty) { mutableStateOf(old?.repeat ?: when (ty) { "lic" -> "h"; "dc", "ins", "veh", "tax" -> "y"; else -> "m" }) }
    var rem by remember { mutableStateOf(old?.remindDays()?.toSet() ?: setOf(7, 3, 1, 0)) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var err by remember { mutableStateOf("") }

    Row(verticalAlignment = Alignment.CenterVertically) {
        TypeIcon(ty, 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (old != null) t.s("Edit bill", "বিল এডিট") else t.s("New bill", "নতুন বিল"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (old == null) Text(t.s(bt.en, bt.bn) + " · " + t.s("change", "বদলান"), color = Info, fontSize = 13.sp, modifier = Modifier.clickable { type = null })
            else Text(t.s(bt.en, bt.bn), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = act.close) { Icon(Icons.Filled.Close, "close") }
    }
    Spacer(Modifier.height(12.dp))
    if (ty == "cc") {
        Text(t.s("1. Which bank's card?", "১. কোন ব্যাংকের কার্ড?"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BANKS.forEach { bk ->
                FilterChip(
                    selected = bankSel == bk.key,
                    onClick = { bankSel = bk.key; err = ""; autoName(bk.short) },
                    label = { Text(bk.short, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                    leadingIcon = { Box(Modifier.size(11.dp).clip(CircleShape).background(bk.color)) },
                    shape = RoundedCornerShape(50)
                )
            }
            FilterChip(
                selected = bankSel == "oth",
                onClick = { bankSel = "oth"; err = ""; autoName(otherBank.trim()) },
                label = { Text(t.s("Other bank", "অন্য ব্যাংক"), maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Edit, null, Modifier.size(14.dp)) },
                shape = RoundedCornerShape(50)
            )
        }
        if (bankSel == "oth") {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(otherBank, { otherBank = it.take(30); err = ""; autoName(it.trim()) },
                label = { Text(t.s("Bank name", "ব্যাংকের নাম")) },
                placeholder = { Text(t.s("e.g. Federal Bank", "যেমন: Federal Bank")) },
                singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
    }
    OutlinedTextField(name, { name = it.take(60); nameAuto = false; err = "" },
        label = { Text(if (ty == "cc") t.s("Card nickname (to recognise it)", "কার্ডের ডাকনাম (চিনতে সুবিধা)") else t.s("Give it a name", "একটা নাম দিন")) },
        placeholder = { Text(if (ty == "cc") t.s("e.g. HDFC Millennia — Dad", "যেমন: HDFC Millennia — বাবার") else t.s("e.g. Home electricity", "যেমন: বাড়ির কারেন্ট বিল")) },
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12); err = "" },
        label = { Text(if (ty == "cc") t.s("Total due (₹)", "মোট বকেয়া (₹)") else if (ty == "loan") t.s("EMI amount (₹)", "কিস্তির টাকা (₹)") else t.s("Amount (₹)", "টাকার পরিমাণ (₹)")) },
        leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    if (ty == "cc") {
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(minDue, { minDue = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12) },
            label = { Text(t.s("Minimum due (optional)", "ন্যূনতম বকেয়া (ইচ্ছে হলে)")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(last4, { last4 = it.filter { ch -> ch.isDigit() }.take(4); err = "" },
            label = { Text(t.s("Last 4 digits (optional)", "কার্ডের শেষ ৪ সংখ্যা (ইচ্ছে হলে)")) },
            leadingIcon = { Text("••••", fontWeight = FontWeight.Bold) },
            supportingText = { Text(t.s("Only the last 4 — never the full card number", "শুধু শেষ ৪টা — পুরো কার্ড নম্বর কখনো নয়"), fontSize = 11.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    }
    if (ty == "loan") {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(emiTotal, { emiTotal = it.filter { ch -> ch.isDigit() }.take(3) }, label = { Text(t.s("Total EMIs", "মোট কিস্তি")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(emiDone, { emiDone = it.filter { ch -> ch.isDigit() }.take(3) }, label = { Text(t.s("EMIs paid", "দেওয়া কিস্তি")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(onClick = { pickDate(c, due) { due = it } }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
        Icon(Icons.Filled.Event, null); Spacer(Modifier.width(8.dp))
        Text(t.s("Due date: ", "শেষ তারিখ: ") + Fmt.date(due, t.bn), modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, null)
    }

    Text(t.s("Whose bill?", "কার বিল?"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    ChipRow(GROUPS.map { it.key to t.s(it.en, it.bn) }, grp, { grp = it }, GROUPS.associate { it.key to it.icon })

    Text(t.s("Repeats", "কতদিন পরপর আসে"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    ChipRow(REPEATS.map { it.key to t.s(it.en, it.bn) }, rep, { rep = it })

    Text(t.s("Remind me", "কবে মনে করাবে"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        REMIND_OPTIONS.forEach { d ->
            FilterChip(
                selected = d in rem,
                onClick = { rem = if (d in rem) rem - d else rem + d; err = "" },
                label = { Text(if (d == 0) t.s("Due day", "শেষ দিনে") else t.s("${d}d before", "${t.n(d)} দিন আগে"), fontSize = 12.sp) },
                shape = RoundedCornerShape(50)
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(note, { note = it.take(120) }, label = { Text(t.s("Note (optional)", "নোট (ইচ্ছে হলে)")) },
        placeholder = { Text(t.s("e.g. pay at office", "যেমন: অফিসে গিয়ে জমা দিতে হবে")) },
        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Note(t.s("No card number, account number or ID needed. Only name, amount and date.",
        "কোনো কার্ড নম্বর, অ্যাকাউন্ট নম্বর বা আইডি লাগবে না। শুধু নাম, টাকা আর তারিখ।"))
    ErrorText(err)
    Spacer(Modifier.height(10.dp))
    BigButton(if (old != null) t.s("Save changes", "পরিবর্তন সেভ করুন") else t.s("Save bill", "বিল সেভ করুন"), Icons.Filled.Check, Navy, Modifier.fillMaxWidth()) {
        val a = Fmt.parseAmount(amount)
        when {
            ty == "cc" && bankSel.isBlank() -> err = t.s("Choose the card's bank", "কোন ব্যাংকের কার্ড, সেটা বেছে নিন")
            ty == "cc" && bankSel == "oth" && otherBank.isBlank() -> err = t.s("Write the bank name", "ব্যাংকের নাম লিখুন")
            ty == "cc" && last4.isNotEmpty() && last4.length != 4 -> err = t.s("Last digits must be exactly 4", "শেষের সংখ্যা ঠিক ৪টা দিন, নয়তো খালি রাখুন")
            name.isBlank() -> err = t.s("Give the bill a name", "বিলের একটা নাম দিন")
            a == null || a <= 0 -> err = t.s("Enter the amount", "টাকার পরিমাণ লিখুন")
            rem.isEmpty() -> err = t.s("Choose at least one reminder", "অন্তত একটা রিমাইন্ডার বেছে নিন")
            else -> {
                val tot = emiTotal.toIntOrNull() ?: 0
                val done = (emiDone.toIntOrNull() ?: 0).coerceAtMost(if (tot > 0) tot else 999)
                val bill = (old ?: Bill(type = ty, name = "", amount = 0.0, dueDate = due)).copy(
                    type = ty, name = name.trim(), amount = a, minDue = Fmt.parseAmount(minDue) ?: 0.0,
                    dueDate = due, repeat = rep, grp = grp, note = note.trim(),
                    remind = rem.sortedDescending().joinToString(","),
                    emiTotal = tot, emiDone = done,
                    bank = if (ty == "cc") (if (bankSel == "oth") otherBank.trim().take(30) else bankSel) else "",
                    last4 = if (ty == "cc") last4 else "",
                    isPaid = if (old != null && old.isPaid && due >= Fmt.startOfDay(System.currentTimeMillis())) false else (old?.isPaid ?: false)
                )
                scope.launch {
                    val newId = Repo.saveBill(c, bill)
                    if (old != null) act.open(Sheet.BillDetail(newId)) else act.close()
                    act.toast(if (old != null) t.s("Changes saved", "পরিবর্তন সেভ হয়েছে") else t.s("Bill saved · reminders set", "বিল সেভ হয়েছে · রিমাইন্ডার সেট"))
                }
            }
        }
    }
}

@Composable
fun PaySheet(id: Long, min: Boolean, data: AppData, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val b = data.bills.firstOrNull { it.id == id }
    if (b == null) { SheetTitle(t.s("Bill not found", "বিল পাওয়া যায়নি"), null, act.close); return }
    var amount by remember { mutableStateOf(Fmt.money(if (min && b.minDue > 0) b.minDue else b.amount).removePrefix("₹")) }
    var method by remember { mutableStateOf("upi") }
    var photo by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = withContext(Dispatchers.IO) { runCatching { Photos.copy(c, uri) }.getOrDefault("") } }
    }

    SheetTitle(t.s("Record payment", "পেমেন্ট লিখে রাখুন"), b.name, act.close)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12); err = "" },
        label = { Text(t.s("Amount paid (₹)", "কত টাকা দিলেন (₹)")) },
        leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
        textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Text(t.s("Paid by", "কীভাবে দিলেন"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    ChipRow(METHODS.map { it.first to t.s(it.second, it.third) }, method, { method = it })
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(14.dp))
            .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (photo.isNotBlank()) Thumb(photo, 48.dp) else Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            if (photo.isNotBlank()) t.s("Photo added · tap to change", "ছবি যোগ হয়েছে · বদলাতে চাপুন")
            else t.s("Receipt / screenshot photo (optional)", "রসিদ বা স্ক্রিনশটের ছবি (ইচ্ছে হলে)"),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    val months = repeatOf(b.repeat).months
    if (months > 0 && !(b.type == "loan" && b.emiTotal > 0 && b.emiDone + 1 >= b.emiTotal)) {
        Spacer(Modifier.height(12.dp))
        Note(t.s("Next due date will be set to ", "পরের শেষ তারিখ নিজে থেকেই হবে ") + Fmt.date(Fmt.addMonths(b.dueDate, months), t.bn),
            Icons.Filled.Repeat, Color(0xFF1E3A8A), Color(0xFFDBEAFE))
    }
    ErrorText(err)
    Spacer(Modifier.height(12.dp))
    BigButton(t.s("Save payment", "পেমেন্ট সেভ করুন"), Icons.Filled.Check, Teal, Modifier.fillMaxWidth()) {
        val a = Fmt.parseAmount(amount)
        if (a == null || a <= 0) { err = t.s("Enter the amount you paid", "কত টাকা দিলেন লিখুন"); return@BigButton }
        if (saving) return@BigButton
        saving = true
        scope.launch {
            Repo.markPaid(c, b, a, method, photo)
            act.close()
            act.toast(t.s("Payment saved", "পেমেন্ট সেভ হয়েছে") + " · " + Fmt.money(a))
        }
    }
}
