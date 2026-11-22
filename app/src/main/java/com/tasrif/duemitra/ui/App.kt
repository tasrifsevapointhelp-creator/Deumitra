@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasrif.duemitra.*
import kotlinx.coroutines.launch

data class Session(val name: String, val email: String, val token: String, val guest: Boolean) {
    val loggedIn: Boolean get() = token.isNotBlank()
}

data class AppData(
    val bills: List<Bill>,
    val payments: List<Payment>,
    val people: List<Person>,
    val entries: List<KEntry>
)

sealed class Sheet {
    data class BillDetail(val id: Long) : Sheet()
    data class BillForm(val id: Long = 0, val type: String? = null) : Sheet()
    data class Pay(val id: Long, val min: Boolean) : Sheet()
    data class PersonS(val id: Long) : Sheet()
    data class PersonForm(val id: Long = 0) : Sheet()
    data class EntryForm(val personId: Long, val entryId: Long = 0, val kind: String = "g") : Sheet()
    data class Msg(val ids: List<Long>) : Sheet()
    object Plus : Sheet()
    object Safety : Sheet()
    object Upcoming : Sheet()
    object PinSet : Sheet()
}

class Actions(
    val open: (Sheet) -> Unit,
    val close: () -> Unit,
    val tab: (String) -> Unit,
    val toast: (String) -> Unit,
    val undo: (String, suspend () -> Unit) -> Unit
)

@Composable
fun DueApp(openReq: MutableState<Pair<String, Long>?>) {
    val c = LocalContext.current
    val prefs = remember { Prefs(c) }
    var bn by remember { mutableStateOf(prefs.bangla) }
    var dark by remember { mutableStateOf(prefs.dark) }
    var session by remember { mutableStateOf(Session(prefs.userName, prefs.userEmail, if (prefs.loggedIn) prefs.token else "", false)) }
    var plan by remember { mutableStateOf(prefs.plan) }
    var expiry by remember { mutableStateOf(prefs.expiry) }
    var checking by remember { mutableStateOf(false) }
    var checkMsg by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(!prefs.lockOn || prefs.pinHash.isBlank()) }
    val scope = rememberCoroutineScope()

    fun doLogout() { prefs.logout(); plan = ""; expiry = ""; checkMsg = ""; session = Session("", "", "", false) }

    /** Ask the website server again: is this member still Premium? (password changed / blocked → logout) */
    fun recheck(force: Boolean) {
        if (!session.loggedIn || checking) return
        if (!force && System.currentTimeMillis() - prefs.lastCheck < Config.RECHECK_MS && AuthApi.isPremium(plan, expiry)) return
        checking = true; checkMsg = ""
        scope.launch {
            val r = AuthApi.login(session.email, session.token)
            checking = false
            if (r.network) { if (force) checkMsg = AuthApi.message(Tx(bn), "network"); return@launch }
            if (!r.ok) { doLogout(); return@launch }
            prefs.lastCheck = System.currentTimeMillis()
            prefs.plan = r.plan; prefs.expiry = r.expiry; plan = r.plan; expiry = r.expiry
            if (r.name.isNotBlank()) { prefs.userName = r.name; session = session.copy(name = r.name) }
            if (force && !AuthApi.isPremium(r.plan, r.expiry)) checkMsg = Tx(bn).s("Premium is still not active.", "এখনো Premium চালু হয়নি।")
        }
    }
    LaunchedEffect(session.loggedIn) { recheck(false) }

    CompositionLocalProvider(LocalTx provides Tx(bn)) {
        DueTheme(dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when {
                    !unlocked -> LockScreen { unlocked = true }
                    !session.loggedIn -> LoginScreen(
                        onLoggedIn = { n, ph, h, pl, ex ->
                            prefs.userName = n; prefs.userEmail = ph; prefs.token = h; prefs.markV2()
                            prefs.plan = pl; prefs.expiry = ex; prefs.lastCheck = System.currentTimeMillis()
                            plan = pl; expiry = ex; checkMsg = ""
                            session = Session(n, ph, h, false)
                        }
                    )
                    !AuthApi.isPremium(plan, expiry) -> PremiumScreen(
                        name = session.name, phone = session.email, expiry = expiry, checking = checking, msg = checkMsg,
                        onRecheck = { recheck(true) }, onLogout = { doLogout() }
                    )
                    else -> MainScaffold(
                        prefs = prefs, session = session, openReq = openReq, bn = bn, dark = dark,
                        onLang = { bn = it; prefs.bangla = it },
                        onDark = { dark = it; prefs.dark = it },
                        onLogin = { },
                        onLogout = { doLogout() }
                    )
                }
            }
        }
    }
}

@Composable
fun MainScaffold(
    prefs: Prefs, session: Session, openReq: MutableState<Pair<String, Long>?>,
    bn: Boolean, dark: Boolean,
    onLang: (Boolean) -> Unit, onDark: (Boolean) -> Unit, onLogin: () -> Unit, onLogout: () -> Unit
) {
    val c = LocalContext.current
    val t = tx()
    val scope = rememberCoroutineScope()
    val db = remember { AppDb.get(c) }
    val bills by remember { db.bills().all() }.collectAsState(initial = emptyList())
    val payments by remember { db.bills().payments() }.collectAsState(initial = emptyList())
    val people by remember { db.khata().people() }.collectAsState(initial = emptyList())
    val entries by remember { db.khata().entries() }.collectAsState(initial = emptyList())
    val data = AppData(bills, payments, people, entries)

    var tab by rememberSaveable { mutableStateOf("home") }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var grp by rememberSaveable { mutableStateOf("all") }
    var billFilter by rememberSaveable { mutableStateOf("all") }
    val snack = remember { SnackbarHostState() }
    val khataLocked = false

    LaunchedEffect(openReq.value) {
        val req = openReq.value ?: return@LaunchedEffect
        if (req.first == "bill") sheet = Sheet.BillDetail(req.second)
        else { tab = "khata"; if (!khataLocked) sheet = Sheet.PersonS(req.second) }
        openReq.value = null
    }

    val act = Actions(
        open = { sheet = it },
        close = { sheet = null },
        tab = { tab = it },
        toast = { msg ->
            scope.launch {
                snack.currentSnackbarData?.dismiss()
                snack.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        },
        undo = { msg, restore ->
            scope.launch {
                snack.currentSnackbarData?.dismiss()
                val r = snack.showSnackbar(msg, actionLabel = t.s("Undo", "ফেরত আনুন"), duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) restore()
            }
        }
    )

    BackHandler(enabled = tab != "home") { tab = "home" }

    Scaffold(
        topBar = { TopBar(tab, session, act) },
        bottomBar = { BottomBar(tab, onTab = { tab = it }, onPlus = { sheet = Sheet.Plus }) },
        snackbarHost = { SnackbarHost(snack) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                "home" -> HomeScreen(data, grp, { grp = it }, khataLocked, act, onFilter = { billFilter = it; tab = "bills" })
                "bills" -> BillsScreen(data, grp, { grp = it }, billFilter, { billFilter = it }, act)
                "khata" -> if (khataLocked) KhataLocked(onLogin) else KhataScreen(data, act)
                "cal" -> CalendarScreen(data, act)
                "rep" -> ReportsScreen(data, grp, { grp = it })
                "set" -> SettingsScreen(prefs, session, bn, dark, onLang, onDark, onLogin, onLogout, data, act)
            }
        }
    }

    sheet?.let { s -> SheetHost(s, data, session, khataLocked, act) }
}

@Composable
private fun TopBar(tab: String, session: Session, act: Actions) {
    val t = tx()
    val titles = mapOf(
        "bills" to t.s("All bills", "সব বিল"), "khata" to t.s("Khata", "খাতা"),
        "cal" to t.s("Calendar", "ক্যালেন্ডার"), "rep" to t.s("Reports", "রিপোর্ট"), "set" to t.s("Settings", "সেটিংস")
    )
    Box(Modifier.fillMaxWidth().background(TopBrush).statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (tab == "home") {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = Navy, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("DueMitra", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    Text(
                        if (session.name.isNotBlank()) t.s("Hello, ", "নমস্কার, ") + session.name
                        else t.s("Bills & khata, like a friend", "বিল আর খাতা, বন্ধুর মতো"),
                        color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(titles[tab] ?: "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
            }
            IconButton(onClick = { act.tab("cal") }) { Icon(Icons.Filled.CalendarMonth, t.s("Calendar", "ক্যালেন্ডার"), tint = Color.White) }
            IconButton(onClick = { act.open(Sheet.Upcoming) }) { Icon(Icons.Filled.NotificationsActive, t.s("Reminders", "রিমাইন্ডার"), tint = Color.White) }
            IconButton(onClick = { act.tab("set") }) { Icon(Icons.Filled.Settings, t.s("Settings", "সেটিংস"), tint = Color.White) }
        }
    }
}

@Composable
private fun BottomBar(tab: String, onTab: (String) -> Unit, onPlus: () -> Unit) {
    val t = tx()
    // Raised round "+" button exactly in the middle, sitting above the bar
    Box(Modifier.fillMaxWidth()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 14.dp, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
                NavItem("home", Icons.Filled.Home, t.s("Home", "হোম"), tab, onTab)
                NavItem("bills", Icons.AutoMirrored.Filled.ReceiptLong, t.s("Bills", "বিল"), tab, onTab)
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onPlus() }.padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom
                ) {
                    Text(t.s("Add", "যোগ করুন"), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                NavItem("khata", Icons.AutoMirrored.Filled.MenuBook, t.s("Khata", "খাতা"), tab, onTab)
                NavItem("rep", Icons.Filled.BarChart, t.s("Reports", "রিপোর্ট"), tab, onTab)
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-26).dp).size(66.dp)
                .clip(CircleShape).background(MaterialTheme.colorScheme.background).padding(5.dp)
                .clip(CircleShape).background(Brush.linearGradient(listOf(Navy, Teal))).clickable { onPlus() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Add, t.s("Add", "যোগ করুন"), tint = Color.White, modifier = Modifier.size(32.dp)) }
    }
}

@Composable
private fun RowScope.NavItem(key: String, icon: ImageVector, label: String, tab: String, onTab: (String) -> Unit) {
    val sel = tab == key
    val col = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onTab(key) }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 3.dp)
        ) { Icon(icon, label, tint = col, modifier = Modifier.size(22.dp)) }
        Text(label, fontSize = 11.sp, color = col, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
private fun SheetHost(s: Sheet, data: AppData, session: Session, khataLocked: Boolean, act: Actions) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = act.close, sheetState = state, containerColor = MaterialTheme.colorScheme.surface) {
        key(s) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp).imePadding()
            ) {
                when (s) {
                    is Sheet.BillDetail -> BillDetailSheet(s.id, data, act)
                    is Sheet.BillForm -> BillFormSheet(s.id, s.type, data, act)
                    is Sheet.Pay -> PaySheet(s.id, s.min, data, act)
                    is Sheet.PersonS -> PersonSheet(s.id, data, session, act)
                    is Sheet.PersonForm -> PersonFormSheet(s.id, data, act)
                    is Sheet.EntryForm -> EntrySheet(s.personId, s.entryId, s.kind, data, act)
                    is Sheet.Msg -> MessageSheet(s.ids, data, session, act)
                    Sheet.Plus -> PlusSheet(khataLocked, act)
                    Sheet.Safety -> SafetySheet(act)
                    Sheet.Upcoming -> UpcomingSheet(data, khataLocked, act)
                    Sheet.PinSet -> PinSetSheet(act)
                }
            }
        }
    }
}

@Composable
private fun PlusSheet(khataLocked: Boolean, act: Actions) {
    val t = tx()
    SheetTitle(t.s("What do you want to add?", "কী যোগ করবেন?"), null, act.close)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlusTile(Icons.AutoMirrored.Filled.ReceiptLong, Teal, t.s("New bill", "নতুন বিল"), t.s("Electricity, card, EMI…", "কারেন্ট, কার্ড, EMI…"), Modifier.weight(1f)) {
            act.open(Sheet.BillForm())
        }
        PlusTile(Icons.AutoMirrored.Filled.MenuBook, Info, t.s("Khata", "খাতায় লিখুন"), t.s("Gave / got money", "দিলাম / পেলাম"), Modifier.weight(1f)) {
            if (khataLocked) { act.close(); act.tab("khata") } else act.open(Sheet.PersonForm())
        }
    }
}

@Composable
private fun PlusTile(icon: ImageVector, color: Color, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    DCard(modifier, onClick = onClick) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UpcomingSheet(data: AppData, khataLocked: Boolean, act: Actions) {
    val t = tx()
    SheetTitle(t.s("Reminders", "রিমাইন্ডার"), t.s("Late and next 7 days", "দেরি হয়েছে আর আগামী ৭ দিন"), act.close)
    val list = data.bills.filter { !it.isPaid && Fmt.daysLeft(it.dueDate) <= 7 }.sortedBy { it.dueDate }
    val kl = if (khataLocked) emptyList() else data.people.filter {
        it.returnDate > 0 && balanceOf(it.id, data.entries) != 0.0 && Fmt.daysLeft(it.returnDate) <= 7
    }
    Spacer(Modifier.height(8.dp))
    if (list.isEmpty() && kl.isEmpty()) EmptyState(Icons.Filled.DoneAll, t.s("All clear", "সব ঠিক আছে"), t.s("Nothing due in the next 7 days", "আগামী ৭ দিনে কিছু নেই"))
    list.forEach { b -> BillRow(b) { act.open(Sheet.BillDetail(b.id)) } }
    kl.forEach { p ->
        PersonRow(p, balanceOf(p.id, data.entries), data.entries.filter { it.personId == p.id }.maxOfOrNull { it.date }) {
            act.tab("khata"); act.open(Sheet.PersonS(p.id))
        }
    }
}

@Composable
fun SafetySheet(act: Actions) {
    val t = tx()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.VerifiedUser, null, tint = Success, modifier = Modifier.size(48.dp))
        Text(t.s("Why DueMitra is safe", "DueMitra নিরাপদ কেন"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(10.dp))
    val items = listOf(
        Triple(Icons.Filled.CreditCardOff, t.s("No bank or card details", "ব্যাংক বা কার্ডের তথ্য চায় না"), t.s("No card number, account number, Aadhaar, PIN or bank OTP. Ever.", "কার্ড নম্বর, অ্যাকাউন্ট নম্বর, আধার, PIN বা ব্যাংকের OTP কখনো না।")),
        Triple(Icons.Filled.PhoneAndroid, t.s("Your data stays on your phone", "সব তথ্য আপনার ফোনেই থাকে"), t.s("Bills, khata and customer numbers are never uploaded.", "বিল, খাতা আর গ্রাহকের নম্বর কোথাও আপলোড হয় না।")),
        Triple(Icons.Filled.Lock, t.s("One login for website and app", "ওয়েবসাইট আর অ্যাপে একই লগইন"), t.s("Your ${Config.BRAND} mobile number + password. The password is sent only as a secure code (hash).", "${Config.BRAND}-এর মোবাইল নম্বর আর পাসওয়ার্ড। পাসওয়ার্ড শুধু নিরাপদ কোড (hash) হয়ে যায়।")),
        Triple(Icons.Filled.MoneyOff, t.s("Never takes money", "অ্যাপ কখনো টাকা নেয় না"), t.s("The UPI button only opens your own payment app.", "UPI বোতাম শুধু আপনার নিজের পেমেন্ট অ্যাপ খোলে।")),
        Triple(Icons.Filled.Sms, t.s("No SMS permission", "SMS পড়ার অনুমতি নেই"), t.s("Messages open in your own WhatsApp / SMS app. You press Send.", "মেসেজ আপনার নিজের WhatsApp বা SMS অ্যাপে খোলে, Send আপনি চাপেন।")),
        Triple(Icons.Filled.Warning, t.s("Never share OTP / PIN", "কাউকে OTP বা PIN দেবেন না"), t.s("DueMitra will never call or ask for them.", "DueMitra কখনো ফোন করে এগুলো চাইবে না।"))
    )
    items.forEach { (ic, title, sub) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Icon(ic, null, tint = Success, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
    Spacer(Modifier.height(12.dp))
    Text("by ${Config.BRAND} · ${Config.SUPPORT_EMAIL}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    BigButton(t.s("Got it", "বুঝেছি"), null, Navy, Modifier.fillMaxWidth()) { act.close() }
}

@Composable
private fun KhataLocked(onLogin: () -> Unit) {
    val t = tx()
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Navy, Teal))), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(t.s("Khata needs login", "খাতা চালাতে লগইন করুন"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            t.s("Log in once with your name and Gmail. Your khata still stays only on this phone.",
                "শুধু একবার নাম আর Gmail দিয়ে লগইন করুন। খাতার হিসাব তবুও শুধু এই ফোনেই থাকবে।"),
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        BigButton(t.s("Log in with Gmail", "Gmail দিয়ে লগইন"), Icons.Filled.Email, Navy, Modifier.fillMaxWidth()) { onLogin() }
    }
}
