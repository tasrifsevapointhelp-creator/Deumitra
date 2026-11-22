package com.tasrif.duemitra

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Logs in with the Tasrif Seva Point website account (mobile + password).
 * The password itself never leaves the phone — only the same one-way hash the website sends.
 * Nothing about bills, khata or customers is ever sent.
 */
object AuthApi {
    data class Res(
        val ok: Boolean, val msg: String,
        val name: String = "", val plan: String = "", val expiry: String = "",
        val network: Boolean = false
    )

    val enabled: Boolean get() = Config.AUTH_URL.isNotBlank()

    /** Bangla digits -> English, keep only digits, keep last 10 (drops +91 / 0). */
    fun cleanPhone(s: String): String {
        val d = s.map { c -> val i = "০১২৩৪৫৬৭৮৯".indexOf(c); if (i >= 0) ('0' + i) else c }
            .filter { it.isDigit() }.joinToString("")
        return if (d.length > 10) d.takeLast(10) else d
    }

    /** Same hash as the website: sha256(phone:password:scc-v1) */
    fun hash(phone: String, pass: String): String = Fmt.sha256("$phone:$pass:scc-v1")

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Same rule as the website: plan is not Free and expiry date not passed. */
    fun isPremium(plan: String, expiry: String): Boolean =
        plan.isNotBlank() && !plan.equals("Free", true) && expiry.isNotBlank() && expiry >= today()

    suspend fun login(phone: String, hash: String): Res =
        call(mapOf("action" to "login", "phone" to phone, "hash" to hash))

    private suspend fun call(params: Map<String, String>): Res = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext Res(false, "no_server")
        try {
            val query = params.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
            var url = URL(Config.AUTH_URL + (if (Config.AUTH_URL.contains("?")) "&" else "?") + query)
            var body = ""
            // Apps Script answers with a redirect; follow it by hand (max 5 hops)
            for (i in 0 until 5) {
                val con = url.openConnection() as HttpURLConnection
                con.instanceFollowRedirects = false
                con.connectTimeout = 15_000
                con.readTimeout = 20_000
                val code = con.responseCode
                if (code in 300..399) {
                    val loc = con.getHeaderField("Location")
                    con.disconnect()
                    if (loc == null) break
                    url = URL(url, loc)
                    continue
                }
                val stream = if (code in 200..299) con.inputStream else con.errorStream
                body = stream?.bufferedReader()?.use { it.readText() } ?: ""
                con.disconnect()
                break
            }
            // tolerate a JSONP wrapper just in case: cb({...})
            val s = body.trim().let { b -> val a = b.indexOf('{'); val z = b.lastIndexOf('}'); if (a >= 0 && z > a) b.substring(a, z + 1) else b }
            val j = JSONObject(s)
            Res(j.optBoolean("ok"), j.optString("msg"), j.optString("name"), j.optString("plan"), j.optString("expiry"))
        } catch (e: Exception) {
            Res(false, "network", network = true)
        }
    }

    fun message(t: Tx, code: String): String = when (code) {
        "no_server" -> t.s("Login server is not connected.", "লগইন সার্ভার যুক্ত নেই।")
        "network" -> t.s("No internet or server not reachable. Try again.", "ইন্টারনেট নেই বা সার্ভারে পৌঁছানো যাচ্ছে না। আবার চেষ্টা করুন।")
        "bad_phone" -> t.s("Enter your 10-digit mobile number", "১০ সংখ্যার মোবাইল নম্বর লিখুন")
        "bad_pass" -> t.s("Enter your password", "পাসওয়ার্ড লিখুন")
        "" -> t.s("Wrong mobile number or password.", "মোবাইল নম্বর বা পাসওয়ার্ড মেলেনি।")
        else -> code   // server already sends a readable (Bangla) message
    }
}
