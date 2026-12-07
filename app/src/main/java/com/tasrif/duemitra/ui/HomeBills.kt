@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasrif.duemitra.*
import java.util.Calendar

@Composable
fun groupOptions(t: Tx): Pair<List<Pair<String, String>>, Map<String, ImageVector>> {
    val opts = listOf("all" to t.s("Everyone", "সবার")) + GROUPS.map { it.key to t.s(it.en, it.bn) }
    val icons = GROUPS.associate { it.key to it.icon }
    return opts to icons
}

fun sameMonth(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }
    val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.MONTH) == y.get(Calendar.MONTH)
}

@Composable
fun HomeScreen(data: AppData, grp: String, onGrp: (String) -> Unit, khataLocked: Boolean, act: Actions, onFilter: (String) -> Unit) {
    val t = tx()
    val now = System.currentTimeMillis()
    val bills = data.bills.filter { grp == "all" || it.grp == grp }
    val open = bills.filter { !it.isPaid }.sortedBy { it.dueDate }
    val next30 = open.filter { Fmt.daysLeft(it.dueDate) <= 30 }
    val due = next30.sumOf { it.amount }
    val billGrp = data.bills.associate { it.id to it.grp }
    val paid = data.payments.filter { sameMonth(it.paidAt, now) && (grp == "all" || billGrp[it.billId] == grp) }.sumOf { it.amount }
    val pct = if (paid + due > 0) (paid / (paid + due)).toFloat() else 0f
    val overdue = open.filter { Fmt.daysLeft(it.dueDate) < 0 }
    val week = open.filter { Fmt.daysLeft(it.dueDate) in 0..7 }
    var get = 0.0; var give = 0.0
    data.people.forEach { val b = balanceOf(it.id, data.entries); if (b > 0) get += b else give -= b }
    val khataDue = data.people.count { it.returnDate > 0 && Fmt.daysLeft(it.returnDate) <= 0 && balanceOf(it.id, data.entries) != 0.0 }
    val (gOpts, gIcons) = groupOptions(t)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Hero
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(HeroBrush)
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 38.dp)
        ) {
            Column {
                Text(t.s("Bills due in next 30 days", "আগামী ৩০ দিনে বিল দিতে হবে"), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Text(Fmt.money(due), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(10.dp))
                Bar(pct, Mint, height = 8.dp, track = Color.White.copy(alpha = 0.2f))
                Spacer(Modifier.height(6.dp))
                Text(
                    t.s("Paid this month ", "এই মাসে দেওয়া হয়েছে ") + Fmt.money(paid) + " · " + t.n((pct * 100).toInt()) + "%",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                )
            }
        }
        // Stats
        Row(Modifier.fillMaxWidth().offset(y = (-24).dp).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(t.n(overdue.size), t.s("Overdue", "দেরি হয়েছে"), Danger, Icons.Filled.ErrorOutline, Modifier.weight(1f)) { onFilter("od") }
            StatTile(t.n(week.size), t.s("This week", "এই সপ্তাহে"), Warn, Icons.Filled.Event, Modifier.weight(1f)) { onFilter("week") }
            StatTile(t.n(open.size), t.s("Active", "চালু বিল"), Info, Icons.AutoMirrored.Filled.ReceiptLong, Modifier.weight(1f)) { onFilter("open") }
        }
        Column(Modifier.offset(y = (-14).dp).padding(horizontal = 14.dp)) {
            // Khata shortcut
            DCard(Modifier.fillMaxWidth(), onClick = { act.tab("khata") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Navy, Teal))), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t.s("Khata", "খাতা"), fontWeight = FontWeight.Bold)
                            if (khataDue > 0 && !khataLocked) { Spacer(Modifier.width(6.dp)); Pill(t.n(khataDue) + t.s(" due", " জনের ফেরতের দিন"), Danger, Color(0xFFFEE2E2)) }
                        }
                        if (khataLocked) Text(t.s("Log in to use khata", "খাতা চালাতে লগইন করুন"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else Row {
                            Text(t.s("Get ", "পাবো ") + Fmt.money(get), color = Success, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("  ·  ", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.s("Give ", "দেবো ") + Fmt.money(give), color = Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            ChipRow(gOpts, grp, onGrp, gIcons)

            if (overdue.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Note(
                    t.s("${overdue.size} bill(s) overdue. You'll be reminded daily until paid.",
                        "${t.n(overdue.size)}টি বিলের সময় পেরিয়েছে। না দেওয়া পর্যন্ত রোজ মনে করাবে।"),
                    Icons.Filled.Warning, Color(0xFF991B1B), Color(0xFFFEE2E2)
                )
            }

            val cards = open.filter { it.type == "cc" }
            if (cards.isNotEmpty()) {
                SectionTitle(t.s("Credit cards", "ক্রেডিট কার্ড"))
                if (cards.size > 1) { CardsTotal(cards); Spacer(Modifier.height(10.dp)) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(cards, key = { it.id }) { cc -> CreditCardTile(cc) { act.open(Sheet.BillDetail(cc.id)) } }
                }
            }

            SectionTitle(t.s("Coming up", "সামনে যা আছে")) {
                if (open.isNotEmpty()) TextButton(onClick = { onFilter("all") }) { Text(t.s("See all", "সব দেখুন")) }
            }
            if (data.bills.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.ReceiptLong, t.s("No bills yet", "এখনো কোনো বিল নেই"), t.s("Add your first bill", "প্রথম বিলটা যোগ করুন"))
                BigButton(t.s("Add a bill", "বিল যোগ করুন"), Icons.Filled.Add, Teal, Modifier.fillMaxWidth()) { act.open(Sheet.BillForm()) }
            } else if (open.isEmpty()) {
                EmptyState(Icons.Filled.DoneAll, t.s("All paid", "সব বিল দেওয়া হয়ে গেছে"), t.s("Nothing pending", "কিছু বাকি নেই"))
            } else {
                open.take(6).forEach { b -> BillRow(b) { act.open(Sheet.BillDetail(b.id)) } }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, color: Color, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** All credit cards together: total due, then how much on each bank */
@Composable
private fun CardsTotal(cards: List<Bill>) {
    val t = tx()
    val groups = cards.groupBy { bankOf(it)?.full ?: t.s("Bank not chosen", "ব্যাংক বাছা হয়নি") }
        .map { (k, v) -> Triple(k, v.sumOf { it.amount }, bankOf(v.first())?.color ?: Color(0xFF94A3B8)) }
        .sortedByDescending { it.second }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Navy, Teal))).padding(14.dp)
    ) {
        Text(t.s("All cards — total due", "সব কার্ড মিলিয়ে মোট বাকি"), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        Text(Fmt.money(cards.sumOf { it.amount }), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        groups.forEach { (name, sum, col) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(col))
                Spacer(Modifier.width(8.dp))
                Text(name, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Fmt.money(sum), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CreditCardTile(b: Bill, onClick: () -> Unit) {
    val t = tx()
    val palettes = listOf(listOf(Color(0xFF1E293B), Color(0xFF334155)), listOf(Color(0xFF5B21B6), Color(0xFF7C3AED)), listOf(Color(0xFF0F766E), Color(0xFF0D9488)))
    val bk = bankOf(b)
    val pal = if (bk != null) listOf(bk.color.copy(red = bk.color.red * 0.55f, green = bk.color.green * 0.55f, blue = bk.color.blue * 0.55f), bk.color)
              else palettes[(b.id % palettes.size).toInt()]
    Box(
        Modifier.width(240.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(pal)).clickable { onClick() }.padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bk != null) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                        Text(bk.short.take(5).uppercase(), color = bk.color, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                            fontSize = (if (bk.short.length <= 3) 10 else 8).sp)
                    }
                } else Icon(Icons.Filled.CreditCard, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(bk?.full ?: b.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = if (bk != null) b.name + (if (b.last4.isNotBlank()) " · ••" + b.last4 else "") else if (b.last4.isNotBlank()) "••" + b.last4 else ""
                    if (sub.isNotEmpty()) Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(t.s("Total due", "মোট বকেয়া"), color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            Text(Fmt.money(b.amount), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row {
                Text(if (b.minDue > 0) t.s("Min ", "ন্যূনতম ") + Fmt.money(b.minDue) else "", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text(billDueText(b, t), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun BillsScreen(data: AppData, grp: String, onGrp: (String) -> Unit, filter: String, onFilter: (String) -> Unit, act: Actions) {
    val t = tx()
    var q by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("all") }
    var list = data.bills.filter { grp == "all" || it.grp == grp }
    if (type != "all") list = list.filter { it.type == type }
    list = when (filter) {
        "od" -> list.filter { !it.isPaid && Fmt.daysLeft(it.dueDate) < 0 }
        "week" -> list.filter { !it.isPaid && Fmt.daysLeft(it.dueDate) in 0..7 }
        "open" -> list.filter { !it.isPaid }
        "paid" -> list.filter { it.isPaid }
        else -> list
    }
    if (q.isNotBlank()) {
        val s = q.trim().lowercase()
        list = list.filter {
            val bt = billType(it.type)
            (it.name + " " + it.note + " " + bt.en + " " + bt.bn + " " + (bankOf(it)?.full ?: "") + " " + it.last4).lowercase().contains(s)
        }
    }
    list = list.sortedWith(compareBy<Bill> { it.isPaid }.thenBy { it.dueDate })
    val (gOpts, gIcons) = groupOptions(t)
    val usedTypes = data.bills.map { it.type }.distinct()
    val typeOpts = listOf("all" to t.s("All types", "সব ধরন")) + usedTypes.map { k -> val bt = billType(k); k to t.s(bt.en, bt.bn) }
    val typeIcons = usedTypes.associateWith { billType(it).icon }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp)) {
        item {
            ChipRow(gOpts, grp, onGrp, gIcons)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text(t.s("Search bills", "বিল খুঁজুন")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, null) } },
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            ChipRow(
                listOf("all" to t.s("All", "সব"), "open" to t.s("Pending", "বাকি"), "week" to t.s("This week", "এই সপ্তাহে"),
                    "od" to t.s("Overdue", "দেরি"), "paid" to t.s("Paid", "পরিশোধিত")),
                filter, onFilter
            )
            if (usedTypes.size > 1) { Spacer(Modifier.height(8.dp)); ChipRow(typeOpts, type, { type = it }, typeIcons) }
            Spacer(Modifier.height(12.dp))
            if (list.isEmpty()) EmptyState(Icons.Filled.SearchOff, t.s("No bills found", "কোনো বিল পাওয়া যায়নি"), t.s("Try another filter", "অন্য ফিল্টার দেখুন"))
        }
        items(list, key = { it.id }) { b -> BillRow(b) { act.open(Sheet.BillDetail(b.id)) } }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
