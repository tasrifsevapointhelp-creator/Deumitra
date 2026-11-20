package com.tasrif.duemitra

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Talks to the Google Apps Script server that emails the 6-digit login code.
 * Only the shop owner's name and Gmail are sent. Nothing else ever leaves the phone.
 */
object AuthApi {
    data class Res(val ok: Boolean, val msg: String, val token: String = "", val name: String = "")

    val enabled: Boolean get() = Config.AUTH_URL.isNotBlank()

    suspend fun sendCode(name: String, email: String): Res =
        call(mapOf("action" to "send", "name" to name, "email" to email))

    suspend fun verify(email: String, code: String): Res =
        call(mapOf("action" to "verify", "email" to email, "code" to code))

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
            val j = JSONObject(body)
            Res(j.optBoolean("ok"), j.optString("msg"), j.optString("token"), j.optString("name"))
        } catch (e: Exception) {
            Res(false, "network")
        }
    }

    fun message(t: Tx, code: String): String = when (code) {
        "no_server" -> t.s("Login server is not connected yet. Use without login for now.", "লগইন সার্ভার এখনো যুক্ত হয়নি। আপাতত লগইন ছাড়া চালান।")
        "network" -> t.s("No internet or server not reachable. Try again.", "ইন্টারনেট নেই বা সার্ভারে পৌঁছানো যাচ্ছে না। আবার চেষ্টা করুন।")
        "bad_email" -> t.s("Enter a correct Gmail address", "সঠিক Gmail লিখুন")
        "bad_name" -> t.s("Enter your name", "আপনার নাম লিখুন")
        "too_many" -> t.s("Too many tries. Wait 1 hour and try again.", "অনেকবার চেষ্টা হয়েছে। ১ ঘণ্টা পরে আবার চেষ্টা করুন।")
        "quota" -> t.s("Server is busy today. Try tomorrow or use without login.", "আজ সার্ভার ব্যস্ত। কাল চেষ্টা করুন বা লগইন ছাড়া চালান।")
        "expired" -> t.s("Code expired. Send a new code.", "কোডের সময় শেষ। নতুন কোড পাঠান।")
        "wrong" -> t.s("Wrong code. Check and type again.", "কোড মেলেনি। দেখে আবার লিখুন।")
        "blocked" -> t.s("This account is blocked. Contact support.", "এই অ্যাকাউন্ট বন্ধ আছে। সাপোর্টে যোগাযোগ করুন।")
        else -> t.s("Something went wrong. Try again.", "কিছু একটা সমস্যা হয়েছে। আবার চেষ্টা করুন।")
    }
}
