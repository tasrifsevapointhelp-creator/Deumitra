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
import kotlinx.coroutines.delay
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

@Composable
fun LoginScreen(onLoggedIn: (String, String, String) -> Unit, onGuest: () -> Unit) {
    val t = tx()
    val scope = rememberCoroutineScope()
    val prefs = Prefs(androidx.compose.ui.platform.LocalContext.current)
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf(prefs.userName) }
    var email by rememberSaveable { mutableStateOf(prefs.userEmail) }
    var code by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var left by remember { mutableStateOf(0) }

    LaunchedEffect(left) { if (left > 0) { delay(1000); left-- } }

    fun send() {
        err = ""
        val n = name.trim(); val e = email.trim().lowercase()
        if (n.length < 2) { err = t.s("Enter your name or shop name", "আপনার নাম বা দোকানের নাম লিখুন"); return }
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(e)) { err = t.s("Enter a correct Gmail address", "সঠিক Gmail লিখুন, যেমন name@gmail.com"); return }
        loading = true
        scope.launch {
            val r = AuthApi.sendCode(n, e)
            loading = false
            if (r.ok) { email = e; code = ""; step = 1; left = 30 } else err = AuthApi.message(t, r.msg)
        }
    }

    fun verify() {
        if (code.length < 6) { err = t.s("Type all 6 digits", "৬টা সংখ্যাই লিখুন"); return }
        err = ""; loading = true
        scope.launch {
            val r = AuthApi.verify(email, code)
            loading = false
            if (r.ok && r.token.isNotBlank()) onLoggedIn(name.trim().ifBlank { r.name }, email, r.token)
            else { err = AuthApi.message(t, r.msg); code = "" }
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
                    if (step == 0) {
                        Text(t.s("Sign in", "লগইন করুন"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(t.s("Just your name and Gmail. No password.", "শুধু নাম আর Gmail। কোনো পাসওয়ার্ড লাগবে না।"),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = name, onValueChange = { name = it.take(60); err = "" },
                            label = { Text(t.s("Your name or shop name", "আপনার নাম বা দোকানের নাম")) },
                            leadingIcon = { Icon(Icons.Filled.Storefront, null) },
                            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = email, onValueChange = { email = it.trim().take(80); err = "" },
                            label = { Text("Gmail") }, placeholder = { Text("example@gmail.com") },
                            leadingIcon = { Icon(Icons.Filled.Email, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        ErrorText(err)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { send() }, enabled = !loading,
                            modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
                        ) {
                            if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            else {
                                Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                                Text(t.s("Send code to Gmail", "Gmail-এ কোড পাঠান"), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) {
                            Text(t.s("Use without login (only my own bills)", "লগইন ছাড়া চালান (শুধু নিজের বিল)"))
                            Icon(Icons.Filled.ChevronRight, null)
                        }
                        if (!AuthApi.enabled) {
                            Spacer(Modifier.height(4.dp))
                            Note(t.s("Login server is not connected yet. You can use everything without login for now.",
                                "লগইন সার্ভার এখনো যুক্ত হয়নি। আপাতত লগইন ছাড়াই সব চালানো যাবে।"),
                                Icons.Filled.Info, Color(0xFF92400E), Color(0xFFFEF3C7))
                        }
                        Spacer(Modifier.height(8.dp))
                        Note(t.s("We only take your name and Gmail. Never bank, card, Aadhaar or OTP of any bank.",
                            "শুধু নাম আর Gmail নেওয়া হয়। ব্যাংক, কার্ড, আধার বা কোনো ব্যাংকের OTP কখনো চাওয়া হয় না।"))
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 0; err = "" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
                            Text(t.s("Enter code", "কোড লিখুন"), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(t.s("We sent a 6-digit code to", "৬ সংখ্যার কোড পাঠানো হয়েছে"),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(email, color = Info, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(18.dp))
                        OtpBoxes(code) { v ->
                            code = v; err = ""
                            if (v.length == 6 && !loading) verify()
                        }
                        ErrorText(err)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { verify() }, enabled = !loading,
                            modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White)
                        ) {
                            if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            else Text(t.s("Verify & sign in", "যাচাই করে লগইন"), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (left > 0) {
                            Text(t.s("Resend code in ${left}s", "আবার কোড পাঠানো যাবে ${Fmt.digits(left.toString(), t.bn)} সেকেন্ড পরে"),
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        } else {
                            TextButton(onClick = { send() }, modifier = Modifier.fillMaxWidth()) { Text(t.s("Resend code", "আবার কোড পাঠান")) }
                        }
                        Text(t.s("Not in inbox? Check the Spam folder.", "Inbox-এ না পেলে Spam ফোল্ডার দেখুন।"),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("by ${Config.BRAND}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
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
