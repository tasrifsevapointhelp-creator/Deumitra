package com.tasrif.duemitra

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/** Tiny translator: t.s("English", "বাংলা") */
class Tx(val bn: Boolean) {
    fun s(en: String, bangla: String): String = if (bn) bangla else en
    fun n(value: Any): String = Fmt.digits(value.toString(), bn)
}

object Fmt {
    const val DAY = 86_400_000L

    fun money(v: Double): String {
        val a = abs(v)
        val nf = NumberFormat.getInstance(Locale("en", "IN"))
        nf.minimumFractionDigits = 0
        nf.maximumFractionDigits = if (a % 1.0 == 0.0) 0 else 2
        return "₹" + nf.format(a)
    }

    fun digits(s: String, bn: Boolean): String =
        if (!bn) s else s.map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")

    fun date(ms: Long, bn: Boolean, short: Boolean = false): String {
        val loc = if (bn) Locale("bn", "IN") else Locale("en", "IN")
        return SimpleDateFormat(if (short) "d MMM" else "d MMM yyyy", loc).format(Date(ms))
    }

    fun monthYear(ms: Long, bn: Boolean): String {
        val loc = if (bn) Locale("bn", "IN") else Locale("en", "IN")
        return SimpleDateFormat("MMMM yyyy", loc).format(Date(ms))
    }

    fun monthShort(ms: Long, bn: Boolean): String {
        val loc = if (bn) Locale("bn", "IN") else Locale("en", "IN")
        return SimpleDateFormat("MMM", loc).format(Date(ms))
    }

    fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun atHour(ms: Long, hour: Int): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun addDays(ms: Long, days: Int): Long =
        Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.DAY_OF_YEAR, days) }.timeInMillis

    fun addMonths(ms: Long, months: Int): Long =
        Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.MONTH, months) }.timeInMillis

    fun daysLeft(due: Long): Int =
        ((startOfDay(due) - startOfDay(System.currentTimeMillis())).toDouble() / DAY).roundToInt()

    fun dueText(t: Tx, d: Int): String = when {
        d < 0 -> t.s("${-d} days late", "${t.n(-d)} দিন দেরি")
        d == 0 -> t.s("Due today", "আজই শেষ দিন")
        d == 1 -> t.s("Due tomorrow", "কাল শেষ দিন")
        else -> t.s("$d days left", "${t.n(d)} দিন বাকি")
    }

    fun parseAmount(s: String): Double? = s.replace(",", "").trim().toDoubleOrNull()

    fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** Receipt / memo photos are copied into the app's private folder. */
object Photos {
    fun copy(context: Context, uri: Uri): String {
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val file = File(dir, UUID.randomUUID().toString() + ".jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file.absolutePath
    }

    fun load(path: String, maxSize: Int): ImageBitmap? {
        if (path.isBlank() || !File(path).exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (opts.outWidth / sample > maxSize * 2 || opts.outHeight / sample > maxSize * 2) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        return bmp?.asImageBitmap()
    }

    fun delete(path: String) {
        if (path.isNotBlank()) runCatching { File(path).delete() }
    }
}

/** Indian mobile number: keep last 10 digits. */
fun cleanPhone(s: String): String {
    val d = s.filter { it.isDigit() }
    return if (d.length > 10) d.takeLast(10) else d
}

fun maskPhone(p: String): String = if (p.length == 10) p.take(2) + "XXXXXX" + p.takeLast(2) else p
