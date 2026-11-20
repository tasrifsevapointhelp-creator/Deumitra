@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

@Composable
fun KhataScreen(data: AppData, act: Actions) {
    val t = tx()
    var q by rememberSaveable { mutableStateOf("") }
    var f by rememberSaveable { mutableStateOf("all") }
    val bal = data.people.associate { it.id to balanceOf(it.id, data.entries) }
    val last = data.entries.groupBy { it.personId }.mapValues { (_, v) -> v.maxOf { it.date } }
    val get = bal.values.filter { it > 0 }.sum()
    val give = -bal.values.filter { it < 0 }.sum()
    var list = data.people
    list = when (f) {
        "get" -> list.filter { (bal[it.id] ?: 0.0) > 0 }
        "give" -> list.filter { (bal[it.id] ?: 0.0) < 0 }
        "due" -> list.filter { it.returnDate > 0 && (bal[it.id] ?: 0.0) != 0.0 }.sortedBy { it.returnDate }
        "set" -> list.filter { (bal[it.id] ?: 0.0) == 0.0 }
        else -> list
    }
    if (q.isNotBlank()) list = list.filter { it.name.contains(q.trim(), ignoreCase = true) }
    if (f != "due") list = list.sortedWith(compareBy<Person> { (bal[it.id] ?: 0.0) == 0.0 }.thenByDescending { kotlin.math.abs(bal[it.id] ?: 0.0) })
    val owing = data.people.filter { (bal[it.id] ?: 0.0) > 0 }.map { it.id }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(HeroBrush)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp)
            ) {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KhataTotal(t.s("You will get", "মোট পাবো"), Fmt.money(get), Color(0xFF6EE7B7), Icons.AutoMirrored.Filled.CallReceived, Modifier.weight(1f))
                        KhataTotal(t.s("You will give", "মোট দেবো"), Fmt.money(give), Color(0xFFFCA5A5), Icons.AutoMirrored.Filled.CallMade, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    val net = get - give
                    Text(
                        t.s("Net: ", "সব মিলিয়ে: ") + (if (net >= 0) t.s("you get ", "আপনি পাবেন ") else t.s("you give ", "আপনি দেবেন ")) +
                            Fmt.money(net) + " · " + t.n(data.people.size) + t.s(" people", " জন"),
                        color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text(t.s("Search name", "নাম দিয়ে খুঁজুন")) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, null) } },
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                ChipRow(
                    listOf("all" to t.s("All", "সব"), "get" to t.s("To get", "পাবো"), "give" to t.s("To give", "দেবো"),
                        "due" to t.s("Return date", "ফেরতের তারিখ"), "set" to t.s("Settled", "মিটে গেছে")),
                    f, { f = it }
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(t.s("New name", "নতুন নাম"), Icons.Filled.PersonAdd, Navy, Modifier.weight(1f)) { act.open(Sheet.PersonForm()) }
                    BigButton(t.s("Message all", "সবাইকে মেসেজ"), Icons.AutoMirrored.Filled.Send, WhatsGreen, Modifier.weight(1f)) {
                        if (owing.isEmpty()) act.toast(t.s("No one owes you money", "কারও কাছে বাকি নেই"))
                        else act.open(Sheet.Msg(owing))
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (data.people.isEmpty()) {
                    EmptyState(Icons.AutoMirrored.Filled.MenuBook, t.s("Khata is empty", "খাতা এখনো খালি"), t.s("Add a name to start", "একটা নাম যোগ করে শুরু করুন"))
                } else if (list.isEmpty()) {
                    EmptyState(Icons.Filled.SearchOff, t.s("No one here", "কেউ নেই"), t.s("Try another filter", "অন্য ফিল্টার দেখুন"))
                }
            }
        }
        items(list, key = { it.id }) { p ->
            Box(Modifier.padding(horizontal = 14.dp)) {
                PersonRow(p, bal[p.id] ?: 0.0, last[p.id]) { act.open(Sheet.PersonS(p.id)) }
            }
        }
        item {
            Box(Modifier.padding(14.dp)) {
                Note(t.s("Khata stays only on this phone. Customer numbers are never uploaded.",
                    "খাতার হিসাব শুধু এই ফোনেই থাকে। গ্রাহকের নম্বর কোথাও আপলোড হয় না।"), Icons.Filled.Lock)
            }
        }
    }
}

@Composable
private fun KhataTotal(label: String, value: String, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.10f)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
fun PersonSheet(id: Long, data: AppData, session: Session, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = data.people.firstOrNull { it.id == id }
    if (p == null) { SheetTitle(t.s("Not found", "পাওয়া যায়নি"), null, act.close); return }
    val list = data.entries.filter { it.personId == id }
    val bal = list.sumOf { if (it.kind == "g") it.amount else -it.amount }
    var confirmDel by remember { mutableStateOf(false) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val lines = mutableListOf<Pdf.Line>()
            var run = 0.0
            list.sortedWith(compareBy<KEntry> { it.date }.thenBy { it.id }).forEach { e ->
                run += if (e.kind == "g") e.amount else -e.amount
                val sign = if (e.kind == "g") t.s("Gave ", "দিলাম ") else t.s("Got ", "পেলাম ")
                lines += Pdf.Line(Fmt.date(e.date, t.bn) + "  " + e.note.take(40), sign + Fmt.money(e.amount) + "   (" + Fmt.money(run) + ")",
                    color = if (e.kind == "g") 0xFFDC2626.toInt() else 0xFF059669.toInt())
            }
            lines += Pdf.Line("")
            lines += Pdf.Line(if (bal >= 0) t.s("Balance: you will get", "বাকি: আপনি পাবেন") else t.s("Balance: you will give", "বাকি: আপনি দেবেন"), Fmt.money(bal), bold = true)
            val ok = Pdf.write(c, uri, p.name + " — " + t.s("Khata statement", "খাতার হিসাব"),
                (if (session.name.isNotBlank()) session.name + " · " else "") + Fmt.date(System.currentTimeMillis(), t.bn), lines)
            act.toast(if (ok) t.s("PDF saved", "PDF সেভ হয়েছে") else t.s("Could not save PDF", "PDF সেভ করা গেল না"))
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(p.name, p.id, 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (p.phone.isNotBlank()) "☎ " + maskPhone(p.phone) else t.s("No number saved", "কোনো নম্বর নেই"),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = { act.open(Sheet.PersonForm(p.id)) }) { Icon(Icons.Filled.Edit, t.s("Edit", "এডিট")) }
        IconButton(onClick = act.close) { Icon(Icons.Filled.Close, "close") }
    }
    Spacer(Modifier.height(12.dp))
    val (bg, fg) = when {
        bal > 0 -> Color(0xFFD1FAE5) to Color(0xFF065F46)
        bal < 0 -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).padding(14.dp)) {
        Text(when { bal > 0 -> t.s("You will get", "আপনি পাবেন"); bal < 0 -> t.s("You will give", "আপনি দেবেন"); else -> t.s("All settled", "হিসাব মিটে গেছে") },
            color = fg, fontSize = 13.sp)
        Text(Fmt.money(bal), color = fg, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        if (bal != 0.0) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Event, null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (p.returnDate > 0) t.s("Return date: ", "ফেরতের তারিখ: ") + Fmt.date(p.returnDate, t.bn) + " · " + Fmt.dueText(t, Fmt.daysLeft(p.returnDate))
                    else t.s("Set a return date & reminder", "ফেরতের তারিখ ও রিমাইন্ডার দিন"),
                    color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).clickable {
                        pickDate(c, if (p.returnDate > 0) p.returnDate else Fmt.addDays(System.currentTimeMillis(), 7)) { d ->
                            scope.launch { Repo.savePerson(c, p.copy(returnDate = d)); act.toast(t.s("Return date & reminder set", "ফেরতের তারিখ ও রিমাইন্ডার সেট হয়েছে")) }
                        }
                    }
                )
                if (p.returnDate > 0) Text(t.s("Remove", "বাদ দিন"), color = fg, fontSize = 12.sp,
                    modifier = Modifier.clickable { scope.launch { Repo.savePerson(c, p.copy(returnDate = 0)) } }.padding(4.dp))
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (bal != 0.0) OutlinedButton(onClick = { act.open(Sheet.Msg(listOf(p.id))) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp), tint = WhatsGreen); Spacer(Modifier.width(6.dp)); Text(t.s("Send message", "মেসেজ পাঠান"), maxLines = 1)
        }
        OutlinedButton(onClick = { pdf.launch("${p.name}-khata.pdf") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Filled.PictureAsPdf, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(t.s("Statement", "হিসাবের PDF"), maxLines = 1)
        }
    }

    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(t.s("Date · note", "তারিখ · নোট"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(t.s("Gave", "দিলাম"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(76.dp), textAlign = TextAlign.End)
        Text(t.s("Got", "পেলাম"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(76.dp), textAlign = TextAlign.End)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    val sorted = list.sortedWith(compareBy<KEntry> { it.date }.thenBy { it.id })
    val running = HashMap<Long, Double>()
    var run = 0.0
    sorted.forEach { run += if (it.kind == "g") it.amount else -it.amount; running[it.id] = run }
    if (list.isEmpty()) Text(t.s("No entries yet", "এখনো কোনো লেনদেন নেই"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
    sorted.reversed().forEach { e ->
        Row(
            Modifier.fillMaxWidth().clickable { act.open(Sheet.EntryForm(p.id, e.id, e.kind)) }.padding(horizontal = 4.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Fmt.date(e.date, t.bn, true), fontSize = 14.sp)
                    if (e.photo.isNotBlank()) { Spacer(Modifier.width(4.dp)); Icon(Icons.Filled.Image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Text((e.note.ifBlank { "—" }) + " · " + t.s("bal ", "বাকি ") + Fmt.money(running[e.id] ?: 0.0),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(if (e.kind == "g") Fmt.money(e.amount) else "", color = Danger, fontWeight = FontWeight.Bold, modifier = Modifier.width(76.dp), textAlign = TextAlign.End)
            Text(if (e.kind == "r") Fmt.money(e.amount) else "", color = Success, fontWeight = FontWeight.Bold, modifier = Modifier.width(76.dp), textAlign = TextAlign.End)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton(t.s("Gave", "দিলাম"), Icons.AutoMirrored.Filled.CallMade, Danger, Modifier.weight(1f)) { act.open(Sheet.EntryForm(p.id, 0, "g")) }
        BigButton(t.s("Got", "পেলাম"), Icons.AutoMirrored.Filled.CallReceived, Success, Modifier.weight(1f)) { act.open(Sheet.EntryForm(p.id, 0, "r")) }
    }
    Text(t.s("\"Gave\" = money/goods you gave · \"Got\" = you received", "\"দিলাম\" = আপনি টাকা বা মাল দিলেন · \"পেলাম\" = আপনি পেলেন"),
        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    Spacer(Modifier.height(12.dp))
    if (confirmDel) {
        Text(t.s("Delete this name and all entries?", "এই নাম আর সব হিসাব মুছবেন?"), color = Danger, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton(onClick = { confirmDel = false }, modifier = Modifier.weight(1f)) { Text(t.s("No", "না")) }
            BigButton(t.s("Delete", "মুছুন"), Icons.Filled.Delete, Danger, Modifier.weight(1f)) {
                scope.launch {
                    val (op, oe) = Repo.deletePerson(c, p)
                    act.close()
                    act.undo(t.s("Name deleted", "নাম মুছে ফেলা হয়েছে")) { Repo.restorePerson(c, op, oe) }
                }
            }
        }
    } else {
        TextButton(onClick = { confirmDel = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, null, tint = Danger); Spacer(Modifier.width(4.dp)); Text(t.s("Delete this name", "এই নাম মুছুন"), color = Danger)
        }
    }
}

@Composable
fun PersonFormSheet(id: Long, data: AppData, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val old = data.people.firstOrNull { it.id == id }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var phone by remember { mutableStateOf(old?.phone ?: "") }
    var kind by remember { mutableStateOf("g") }
    var opening by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    SheetTitle(if (old != null) t.s("Edit name", "নাম এডিট") else t.s("Add to khata", "খাতায় নতুন নাম"), null, act.close)
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(name, { name = it.take(50); err = "" }, label = { Text(t.s("Name or nickname", "নাম বা ডাকনাম")) },
        placeholder = { Text(t.s("e.g. Rahim tea stall", "যেমন: রহিম চা দোকান")) }, leadingIcon = { Icon(Icons.Filled.Person, null) },
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(phone, { phone = it.filter { ch -> ch.isDigit() }.take(10); err = "" },
        label = { Text(t.s("Mobile number (optional)", "মোবাইল নম্বর (ইচ্ছে হলে)")) },
        leadingIcon = { Text("+91", fontWeight = FontWeight.SemiBold) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        supportingText = { Text(t.s("Only to send WhatsApp/SMS directly. Stays only on this phone.", "শুধু সরাসরি WhatsApp/SMS পাঠাতে। শুধু এই ফোনেই থাকবে।")) },
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    if (old == null) {
        Text(t.s("Opening entry (optional)", "প্রথম লেনদেন (ইচ্ছে হলে)"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
        KindToggle(kind) { kind = it }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(opening, { opening = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) }, label = { Text(t.s("Amount (₹)", "টাকার পরিমাণ (₹)")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    }
    ErrorText(err)
    Spacer(Modifier.height(12.dp))
    BigButton(if (old != null) t.s("Save", "সেভ করুন") else t.s("Add", "যোগ করুন"), Icons.Filled.Check, Navy, Modifier.fillMaxWidth()) {
        val n = name.trim()
        when {
            n.length < 2 -> err = t.s("Enter a name", "একটা নাম লিখুন")
            data.people.any { it.id != id && it.name.trim().equals(n, ignoreCase = true) } -> err = t.s("This name already exists in khata", "এই নামে খাতায় আগে থেকেই আছে")
            phone.isNotEmpty() && phone.length != 10 -> err = t.s("Mobile number must be 10 digits", "মোবাইল নম্বর ১০ সংখ্যার হতে হবে")
            else -> scope.launch {
                val pid = Repo.savePerson(c, (old ?: Person(name = n)).copy(name = n, phone = phone))
                val a = Fmt.parseAmount(opening)
                if (old == null && a != null && a > 0)
                    Repo.saveEntry(c, KEntry(personId = pid, kind = kind, amount = a, note = t.s("Opening", "শুরুর হিসাব"), date = System.currentTimeMillis()))
                act.open(Sheet.PersonS(pid))
                act.toast(if (old != null) t.s("Saved", "সেভ হয়েছে") else t.s("Added to khata", "খাতায় যোগ হয়েছে"))
            }
        }
    }
}

@Composable
private fun KindToggle(kind: String, onKind: (String) -> Unit) {
    val t = tx()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple("g", t.s("I gave", "দিলাম"), Danger), Triple("r", t.s("I got", "পেলাম"), Success)).forEach { (k, label, col) ->
            val sel = kind == k
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) col else Color.Transparent)
                    .border(BorderStroke(1.5.dp, col), RoundedCornerShape(14.dp))
                    .clickable { onKind(k) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (k == "g") Icons.AutoMirrored.Filled.CallMade else Icons.AutoMirrored.Filled.CallReceived, null, tint = if (sel) Color.White else col, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, color = if (sel) Color.White else col, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun EntrySheet(personId: Long, entryId: Long, initialKind: String, data: AppData, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = data.people.firstOrNull { it.id == personId }
    if (p == null) { SheetTitle(t.s("Not found", "পাওয়া যায়নি"), null, act.close); return }
    val old = data.entries.firstOrNull { it.id == entryId }
    var kind by remember { mutableStateOf(old?.kind ?: initialKind) }
    var amount by remember { mutableStateOf(old?.amount?.let { Fmt.money(it).removePrefix("₹") } ?: "") }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var date by remember { mutableStateOf(old?.date ?: System.currentTimeMillis()) }
    var photo by remember { mutableStateOf(old?.photo ?: "") }
    var err by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = withContext(Dispatchers.IO) { runCatching { Photos.copy(c, uri) }.getOrDefault("") } }
    }

    SheetTitle(if (old != null) t.s("Edit entry", "লেনদেন এডিট") else t.s("New entry", "নতুন লেনদেন"), p.name, act.close)
    Spacer(Modifier.height(10.dp))
    KindToggle(kind) { kind = it }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12); err = "" },
        label = { Text(t.s("Amount (₹)", "টাকার পরিমাণ (₹)")) }, leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
        textStyle = LocalTextStyle.current.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(50, 100, 500, 1000).forEach { v ->
            AssistChip(onClick = {
                val cur = Fmt.parseAmount(amount) ?: 0.0
                amount = Fmt.money(cur + v).removePrefix("₹")
            }, label = { Text("+" + t.n(v)) }, shape = RoundedCornerShape(50))
        }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(note, { note = it.take(80) }, label = { Text(t.s("Note (optional)", "নোট (ইচ্ছে হলে)")) },
        placeholder = { Text(t.s("e.g. photocopy, cash returned", "যেমন: ফটোকপি, নগদ ফেরত")) },
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { pickDate(c, date) { date = it } }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.Event, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(Fmt.date(date, t.bn), maxLines = 1)
        }
        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
            if (photo.isNotBlank()) Thumb(photo, 28.dp) else Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp)); Text(if (photo.isNotBlank()) t.s("Photo ✓", "ছবি ✓") else t.s("Memo photo", "মেমোর ছবি"), maxLines = 1)
        }
    }
    ErrorText(err)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (old != null) {
            OutlinedButton(onClick = {
                scope.launch {
                    Repo.deleteEntry(c, old)
                    act.open(Sheet.PersonS(personId))
                    act.undo(t.s("Entry deleted", "লেনদেন মুছে ফেলা হয়েছে")) { Repo.restoreEntry(c, old) }
                }
            }, modifier = Modifier.height(50.dp), shape = RoundedCornerShape(14.dp)) { Icon(Icons.Filled.Delete, t.s("Delete", "মুছুন"), tint = Danger) }
        }
        BigButton(t.s("Save", "সেভ করুন"), Icons.Filled.Check, if (kind == "g") Danger else Success, Modifier.weight(1f)) {
            val a = Fmt.parseAmount(amount)
            if (a == null || a <= 0) { err = t.s("Enter the amount", "টাকার পরিমাণ লিখুন"); return@BigButton }
            scope.launch {
                Repo.saveEntry(c, (old ?: KEntry(personId = personId, kind = kind, amount = a, date = date))
                    .copy(kind = kind, amount = a, note = note.trim(), date = date, photo = photo))
                act.open(Sheet.PersonS(personId))
                act.toast((if (kind == "g") t.s("Saved: gave ", "সেভ: দিলাম ") else t.s("Saved: got ", "সেভ: পেলাম ")) + Fmt.money(a))
            }
        }
    }
}

@Composable
fun MessageSheet(ids: List<Long>, data: AppData, session: Session, act: Actions) {
    val t = tx()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var idx by remember { mutableStateOf(0) }
    var channel by remember { mutableStateOf("wa") }
    var tpl by remember { mutableStateOf(0) }
    val p = data.people.firstOrNull { it.id == ids.getOrNull(idx) }
    if (p == null) { SheetTitle(t.s("Done", "সব শেষ"), null, act.close); return }
    val bal = balanceOf(p.id, data.entries)
    val shop = session.name.ifBlank { t.s("my shop", "আমার দোকান") }
    val dateTxt = if (p.returnDate > 0) Fmt.date(p.returnDate, t.bn) else ""
    val templates = if (bal >= 0) listOf(
        t.s("Polite", "বিনীত মনে করানো") to t.s(
            "Hello ${p.name}, as per $shop's khata your due is ${Fmt.money(bal)}. Please pay when convenient. Thank you.",
            "নমস্কার ${p.name}, $shop-এর খাতায় আপনার বাকি ${Fmt.money(bal)}। সুবিধামতো জমা দিয়ে দেবেন। ধন্যবাদ।"),
        t.s("Return date", "ফেরতের তারিখ") to t.s(
            "Hello ${p.name}, your due is ${Fmt.money(bal)}" + (if (dateTxt.isNotEmpty()) ", return date $dateTxt" else "") + ". Kindly pay on time. — $shop",
            "নমস্কার ${p.name}, আপনার বাকি ${Fmt.money(bal)}" + (if (dateTxt.isNotEmpty()) "। ফেরতের তারিখ $dateTxt" else "") + "। অনুগ্রহ করে সময়মতো দিয়ে দেবেন। — $shop"),
        t.s("Thank you", "ধন্যবাদ (টাকা পেলাম)") to t.s(
            "Hello ${p.name}, I received your payment. Thank you! — $shop",
            "নমস্কার ${p.name}, আপনার টাকা পেয়েছি। ধন্যবাদ! — $shop")
    ) else listOf(
        t.s("I will return", "আমি ফেরত দেব") to t.s(
            "Hello ${p.name}, I owe you ${Fmt.money(bal)}. I will return it" + (if (dateTxt.isNotEmpty()) " by $dateTxt" else " soon") + ". — $shop",
            "নমস্কার ${p.name}, আপনার কাছে আমার বাকি ${Fmt.money(bal)}। " + (if (dateTxt.isNotEmpty()) "$dateTxt-এর মধ্যে" else "শীঘ্রই") + " ফেরত দেব। — $shop")
    )
    val safeTpl = tpl.coerceIn(0, templates.size - 1)
    var phone by remember(p.id) { mutableStateOf(p.phone) }
    var msg by remember(p.id, safeTpl, t.bn) { mutableStateOf(templates[safeTpl].second) }
    var err by remember { mutableStateOf("") }

    fun next() {
        if (idx < ids.size - 1) { idx++; err = "" } else { act.close(); act.toast(t.s("All done", "সব পাঠানো শেষ")) }
    }

    SheetTitle(
        t.s("Send message", "মেসেজ পাঠান") + if (ids.size > 1) " · ${t.n(idx + 1)}/${t.n(ids.size)}" else "",
        p.name + " · " + (if (bal >= 0) t.s("due ", "বাকি ") else t.s("you owe ", "আপনার বাকি ")) + Fmt.money(bal), act.close
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(phone, { phone = it.filter { ch -> ch.isDigit() }.take(10); err = "" },
        label = { Text(t.s("Customer mobile (optional)", "গ্রাহকের মোবাইল নম্বর (ইচ্ছে হলে)")) },
        leadingIcon = { Text("+91", fontWeight = FontWeight.SemiBold) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        supportingText = { Text(t.s("With a number the chat opens directly. Saved only on this phone.", "নম্বর থাকলে সোজা চ্যাট খুলবে। শুধু এই ফোনেই সেভ থাকবে।")) },
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    Text(t.s("Send by", "কীভাবে পাঠাবেন"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple("wa", "WhatsApp", WhatsGreen), Triple("sms", "SMS", Info)).forEach { (k, label, col) ->
            val sel = channel == k
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) col else Color.Transparent)
                    .border(BorderStroke(1.5.dp, col), RoundedCornerShape(14.dp)).clickable { channel = k },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (k == "wa") Icons.AutoMirrored.Filled.Chat else Icons.Filled.Sms, null, tint = if (sel) Color.White else col, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, color = if (sel) Color.White else col, fontWeight = FontWeight.Bold)
            }
        }
    }
    Text(t.s("Message", "মেসেজ"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    ChipRow(templates.mapIndexed { i, x -> i.toString() to x.first }, safeTpl.toString(), { tpl = it.toInt() })
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(msg, { msg = it.take(500) }, minLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = if (channel == "wa") Color(0xFFDCF8C6) else Color(0xFFE0ECFF),
            focusedContainerColor = if (channel == "wa") Color(0xFFDCF8C6) else Color(0xFFE0ECFF),
            unfocusedTextColor = Color(0xFF0F172A), focusedTextColor = Color(0xFF0F172A)
        ))
    Text(
        if (channel == "wa") t.s("WhatsApp opens with this message. You just press Send.", "WhatsApp-এ মেসেজ লেখা অবস্থায় খুলবে। আপনি শুধু Send চাপবেন।")
        else t.s("Your SMS app opens; it goes from your own SIM. DueMitra has no SMS permission.", "আপনার SMS অ্যাপ খুলবে, আপনার সিম থেকেই যাবে। DueMitra কোনো SMS অনুমতি নেয় না।"),
        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)
    )
    ErrorText(err)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ids.size > 1) OutlinedButton(onClick = { next() }, modifier = Modifier.height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(t.s("Skip", "বাদ দিন")) }
        BigButton(if (channel == "wa") t.s("Open WhatsApp", "WhatsApp খুলুন") else t.s("Open SMS", "SMS খুলুন"),
            Icons.AutoMirrored.Filled.Send, if (channel == "wa") WhatsGreen else Info, Modifier.weight(1f)) {
            if (phone.isNotEmpty() && phone.length != 10) { err = t.s("Mobile number must be 10 digits", "মোবাইল নম্বর ১০ সংখ্যার হতে হবে"); return@BigButton }
            if (phone != p.phone) scope.launch { Repo.savePerson(c, p.copy(phone = phone)) }
            val ok = openMessage(c, channel, phone, msg)
            if (!ok) act.toast(t.s("App not found on this phone", "এই ফোনে অ্যাপটা পাওয়া যায়নি"))
            next()
        }
    }
}

/** Opens WhatsApp / SMS app with the message ready. Returns false if nothing could open it. */
fun openMessage(c: android.content.Context, channel: String, phone: String, msg: String): Boolean {
    val intents = mutableListOf<Intent>()
    if (channel == "wa") {
        if (phone.length == 10) intents += Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$phone?text=" + Uri.encode(msg)))
        intents += Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg).setPackage("com.whatsapp")
        intents += Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg).setPackage("com.whatsapp.w4b")
    } else {
        intents += Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).putExtra("sms_body", msg)
    }
    intents += Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), "DueMitra")
    for (i in intents) {
        try {
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (e: Exception) { /* try next */ }
    }
    return false
}
