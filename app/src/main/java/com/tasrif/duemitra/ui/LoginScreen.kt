@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasrif.duemitra.AuthApi
import com.tasrif.duemitra.Config
import com.tasrif.duemitra.Fmt
import com.tasrif.duemitra.Prefs
import kotlinx.coroutines.launch

/** Decorative background used by login and lock screens. */
@Composable
fun HeroBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(HeroBrush)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.6f, center = Offset(size.width * 1.0f, size.height * 0.05f))
            drawCircle(Mint.copy(alpha = 0.13f), radius = size.width * 0.38f, center = Offset(-size.width * 0.05f, size.height * 0.36f))
            drawCircle(Saffron.copy(alpha = 0.10f), radius = size.width * 0.12f, center = Offset(size.width * 0.82f, size.height * 0.30f))
            for (i in 0 until 7) {
                drawCircle(Color.White.copy(alpha = 0.18f), radius = 3f,
                    center = Offset(size.width * (0.12f + i * 0.04f), size.height * 0.08f))
            }
        }
        content()
    }
}

@Composable
fun LogoTile(size: Int = 78) {
    Box(contentAlignment = Alignment.BottomEnd) {
        Box(
            Modifier.size(size.dp).clip(RoundedCornerShape((size / 3.2).dp)).background(Color.White),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = Navy, modifier = Modifier.size((size * 0.55).dp)) }
        Box(
            Modifier.offset(6.dp, 6.dp).size((size * 0.36).dp).clip(CircleShape).background(Mint).border(3.dp, Navy, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Check, null, tint = Navy, modifier = Modifier.size((size * 0.22).dp)) }
    }
}

@Composable
private fun GlassPill(icon: ImageVector, text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Mint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = Color.White, fontSize = 12.sp)
    }
}

/** Opens the Tasrif Seva Point website (register / buy Premium / forgot password). */
fun openSite(c: android.content.Context, path: String = "") {
    runCatching {
        c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Config.SITE_URL + path))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun LoginScreen(onLoggedIn: (name: String, phone: String, hash: String, plan: String, expiry: String) -> Unit) {
    val t = tx()
    val c = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = Prefs(c)
    var phone by rememberSaveable { mutableStateOf(prefs.userEmail) }
    var pass by rememberSaveable { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    fun login() {
        err = ""
        val ph = AuthApi.cleanPhone(phone)
        if (ph.length != 10) { err = AuthApi.message(t, "bad_phone"); return }
        if (pass.isBlank()) { err = AuthApi.message(t, "bad_pass"); return }
        loading = true
        val h = AuthApi.hash(ph, pass.trim())
        scope.launch {
            val r = AuthApi.login(ph, h)
            loading = false
            if (r.ok) onLoggedIn(r.name, ph, h, r.plan, r.expiry)
            else err = AuthApi.message(t, r.msg)
        }
    }

    HeroBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 56.dp, bottom = 26.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LogoTile()
                Spacer(Modifier.height(16.dp))
                Text("DueMitra", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Text(t.s("Bills & khata, remembered like a friend", "বিল আর খাতা, বন্ধুর মতো মনে রাখে"),
                    color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPill(Icons.Filled.NotificationsActive, t.s("Reminders", "রিমাইন্ডার"))
                    GlassPill(Icons.AutoMirrored.Filled.MenuBook, t.s("Khata", "খাতা"))
                    GlassPill(Icons.AutoMirrored.Filled.Chat, "WhatsApp/SMS")
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 460.dp)
            ) {
                Column(Modifier.padding(horizontal = 22.dp, vertical = 24.dp)) {
                    Text(t.s("Sign in", "লগইন করুন"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(t.s("Use the same mobile number and password as the ${Config.BRAND} website.",
                        "${Config.BRAND} ওয়েবসাইটের একই মোবাইল নম্বর আর পাসওয়ার্ড দিন।"),
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = phone, onValueChange = { phone = it.take(16); err = "" },
                        label = { Text(t.s("Mobile number", "মোবাইল নম্বর")) },
                        placeholder = { Text("98XXXXXXXX") },
                        leadingIcon = { Icon(Icons.Filled.Phone, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pass, onValueChange = { pass = it.take(60); err = "" },
                        label = { Text(t.s("Password", "পাসওয়ার্ড")) },
                        leadingIcon = { Icon(Icons.Filled.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { show = !show }) {
                                Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "show")
                            }
                        },
                        visualTransformation = if (show) androidx.compose.ui.text.input.VisualTransformation.None
                            else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    )
                    ErrorText(err)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { login() }, enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        else {
                            Icon(Icons.AutoMirrored.Filled.Login, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                            Text(t.s("Log in", "লগইন"), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Note(t.s("DueMitra is free for ${Config.BRAND} Premium members. No account yet? Register on the website and take Premium.",
                        "DueMitra শুধু ${Config.BRAND}-এর Premium মেম্বারদের জন্য, বিনা খরচে। অ্যাকাউন্ট নেই? ওয়েবসাইটে রেজিস্টার করে Premium নিন।"),
                        Icons.Filled.WorkspacePremium, Color(0xFF92400E), Color(0xFFFEF3C7))
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { openSite(c) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.Language, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(t.s("Open website — Register / Premium", "ওয়েবসাইট খুলুন — রেজিস্টার / Premium"))
                    }
                    TextButton(onClick = { openSite(c) }, modifier = Modifier.fillMaxWidth()) {
                        Text(t.s("Forgot password? Reset it on the website", "পাসওয়ার্ড ভুলে গেছেন? ওয়েবসাইট থেকে ঠিক করুন"), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Note(t.s("Bills, khata and customer numbers stay only on this phone. Never bank, card, Aadhaar or OTP.",
                        "বিল, খাতা আর গ্রাহকের নম্বর শুধু এই ফোনেই থাকে। ব্যাংক, কার্ড, আধার বা OTP কখনো চাওয়া হয় না।"))
                    Spacer(Modifier.height(10.dp))
                    Text("by ${Config.BRAND}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Shown when the member is logged in but Premium is not active / has expired. */
@Composable
fun PremiumScreen(name: String, phone: String, expiry: String, checking: Boolean, msg: String, onRecheck: () -> Unit, onLogout: () -> Unit) {
    val t = tx()
    val c = androidx.compose.ui.platform.LocalContext.current
    HeroBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(40.dp))
            LogoTile(70)
            Spacer(Modifier.height(18.dp))
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.WorkspacePremium, null, tint = Saffron, modifier = Modifier.size(52.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(t.s("Premium needed", "Premium দরকার"), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        (if (name.isNotBlank()) t.s("Hello $name. ", "নমস্কার $name। ") else "") +
                        (if (expiry.isNotBlank()) t.s("Your Premium ended on $expiry. ", "আপনার Premium-এর মেয়াদ $expiry তারিখে শেষ হয়েছে। ") else
                            t.s("Your account does not have Premium yet. ", "আপনার অ্যাকাউন্টে এখনো Premium নেই। ")) +
                        t.s("DueMitra works only for ${Config.BRAND} Premium members. Take or renew Premium on the website, then tap \"Check again\".",
                            "DueMitra শুধু ${Config.BRAND}-এর Premium মেম্বাররা চালাতে পারেন। ওয়েবসাইট থেকে Premium নিন বা রিনিউ করুন, তারপর \"আবার দেখুন\" চাপুন।"),
                        fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("📱 $phone", fontSize = 13.sp, color = Info, modifier = Modifier.padding(top = 8.dp))
                    ErrorText(msg)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { openSite(c, "/#plans") }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)) {
                        Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(t.s("Take Premium on website", "ওয়েবসাইটে Premium নিন"), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRecheck, enabled = !checking, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        if (checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else { Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(t.s("Check again", "আবার দেখুন")) }
                    }
                    TextButton(onClick = onLogout) { Text(t.s("Log in with another number", "অন্য নম্বরে লগইন"), color = Danger) }
                    Text(t.s("Your bills and khata are safe on this phone. They come back as soon as Premium is active.",
                        "আপনার বিল আর খাতা এই ফোনেই নিরাপদে আছে। Premium চালু হলেই সব আবার দেখা যাবে।"),
                        fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun OtpBoxes(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(6)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 0 until 6) {
                    val ch = value.getOrNull(i)?.toString() ?: ""
                    val active = i == value.length
                    Box(
                        Modifier.size(width = 46.dp, height = 56.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(if (active) 2.dp else 1.dp, if (active) Teal else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text(ch, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    )
}

/** PIN lock shown when "App lock" is on. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val t = tx()
    val prefs = Prefs(androidx.compose.ui.platform.LocalContext.current)
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    fun press(k: String) {
        err = false
        if (k == "<") { pin = pin.dropLast(1); return }
        if (pin.length >= 4) return
        pin += k
        if (pin.length == 4) {
            if (Fmt.sha256(pin) == prefs.pinHash) onUnlock() else { err = true; pin = "" }
        }
    }
    HeroBackground {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            LogoTile(64)
            Spacer(Modifier.height(16.dp))
            Text(t.s("Enter PIN", "PIN দিন"), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (i in 0 until 4) Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < pin.length) Mint else Color.White.copy(alpha = 0.3f)))
            }
            Text(if (err) t.s("Wrong PIN", "ভুল PIN") else " ", color = Color(0xFFFCA5A5), modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(18.dp))
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "<")
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { k ->
                        Box(
                            Modifier.size(70.dp).clip(CircleShape)
                                .background(if (k.isEmpty()) Color.Transparent else Color.White.copy(alpha = 0.12f))
                                .clickable(enabled = k.isNotEmpty()) { press(k) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (k == "<") Icon(Icons.AutoMirrored.Filled.Backspace, "delete", tint = Color.White)
                            else Text(k, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(t.s("Forgot PIN? Clear app data from phone Settings.", "PIN ভুলে গেলে ফোনের Settings থেকে অ্যাপের ডেটা মুছতে হবে।"),
                color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}
