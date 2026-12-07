package com.tasrif.duemitra

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Backup file (.json) with all bills + khata. Saved where the user chooses (phone / Drive). */
object Backup {
    suspend fun export(c: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val db = AppDb.get(c)
            val root = JSONObject().put("app", "DueMitra").put("version", 1).put("at", System.currentTimeMillis())
            root.put("bills", JSONArray().apply {
                db.bills().list().forEach { b ->
                    put(JSONObject().put("id", b.id).put("type", b.type).put("name", b.name).put("amount", b.amount)
                        .put("minDue", b.minDue).put("dueDate", b.dueDate).put("repeat", b.repeat).put("grp", b.grp)
                        .put("remind", b.remind).put("note", b.note).put("isPaid", b.isPaid)
                        .put("emiTotal", b.emiTotal).put("emiDone", b.emiDone).put("createdAt", b.createdAt)
                        .put("bank", b.bank).put("last4", b.last4))
                }
            })
            root.put("payments", JSONArray().apply {
                db.bills().paymentList().forEach { p ->
                    put(JSONObject().put("id", p.id).put("billId", p.billId).put("amount", p.amount)
                        .put("method", p.method).put("paidAt", p.paidAt))
                }
            })
            root.put("people", JSONArray().apply {
                db.khata().peopleList().forEach { p ->
                    put(JSONObject().put("id", p.id).put("name", p.name).put("phone", p.phone)
                        .put("returnDate", p.returnDate).put("createdAt", p.createdAt))
                }
            })
            root.put("entries", JSONArray().apply {
                db.khata().entryList().forEach { e ->
                    put(JSONObject().put("id", e.id).put("personId", e.personId).put("kind", e.kind)
                        .put("amount", e.amount).put("note", e.note).put("date", e.date))
                }
            })
            c.contentResolver.openOutputStream(uri, "wt")?.use { it.write(root.toString(1).toByteArray()) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Replaces everything on this phone with the backup. */
    suspend fun import(c: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val text = c.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@withContext false
            val root = JSONObject(text)
            if (root.optString("app") != "DueMitra") return@withContext false
            val db = AppDb.get(c)
            db.bills().list().forEach { Scheduler.cancelBill(c, it.id) }
            db.khata().peopleList().forEach { Scheduler.cancelPerson(c, it.id) }
            db.bills().clearPayments(); db.bills().clearBills()
            db.khata().clearEntries(); db.khata().clearPeople()
            val bills = root.optJSONArray("bills") ?: JSONArray()
            for (i in 0 until bills.length()) {
                val o = bills.getJSONObject(i)
                db.bills().insert(Bill(o.getLong("id"), o.getString("type"), o.getString("name"), o.getDouble("amount"),
                    o.optDouble("minDue", 0.0), o.getLong("dueDate"), o.optString("repeat", "m"), o.optString("grp", "me"),
                    o.optString("remind", "7,3,1,0"), o.optString("note", ""), o.optBoolean("isPaid", false),
                    o.optInt("emiTotal", 0), o.optInt("emiDone", 0), o.optLong("createdAt", System.currentTimeMillis()),
                    o.optString("bank", ""), o.optString("last4", "")))
            }
            val pays = root.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until pays.length()) {
                val o = pays.getJSONObject(i)
                db.bills().insertPayment(Payment(o.getLong("id"), o.getLong("billId"), o.getDouble("amount"),
                    o.optString("method", "other"), o.getLong("paidAt"), ""))
            }
            val people = root.optJSONArray("people") ?: JSONArray()
            for (i in 0 until people.length()) {
                val o = people.getJSONObject(i)
                db.khata().insertPerson(Person(o.getLong("id"), o.getString("name"), o.optString("phone", ""),
                    o.optLong("returnDate", 0L), o.optLong("createdAt", System.currentTimeMillis())))
            }
            val entries = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until entries.length()) {
                val o = entries.getJSONObject(i)
                db.khata().insertEntry(KEntry(o.getLong("id"), o.getLong("personId"), o.getString("kind"),
                    o.getDouble("amount"), o.optString("note", ""), o.getLong("date"), ""))
            }
            Scheduler.rescheduleAll(c)
            Widget.refresh(c)
            true
        } catch (e: Exception) {
            false
        }
    }
}

/** Simple A4 PDF reports (bills summary, khata statement). */
object Pdf {
    data class Line(val left: String, val right: String = "", val bold: Boolean = false, val color: Int = Color.BLACK)

    suspend fun write(c: Context, uri: Uri, title: String, subtitle: String, lines: List<Line>): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val doc = PdfDocument()
                val w = 595; val h = 842; val margin = 40f
                val titleP = Paint().apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = 0xFF0B3D6B.toInt(); isAntiAlias = true }
                val subP = Paint().apply { textSize = 11f; color = Color.DKGRAY; isAntiAlias = true }
                val normal = Paint().apply { textSize = 12f; isAntiAlias = true }
                val bold = Paint().apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.7f }
                var pageNo = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
                var canvas = page.canvas
                var y = 60f
                canvas.drawText(title, margin, y, titleP); y += 18f
                canvas.drawText(subtitle, margin, y, subP); y += 14f
                canvas.drawLine(margin, y, w - margin, y, rule); y += 22f
                for (ln in lines) {
                    if (y > h - 60) {
                        doc.finishPage(page)
                        pageNo++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
                        canvas = page.canvas
                        y = 60f
                    }
                    val p = if (ln.bold) bold else normal
                    p.color = ln.color
                    canvas.drawText(ln.left, margin, y, p)
                    if (ln.right.isNotEmpty()) canvas.drawText(ln.right, w - margin - p.measureText(ln.right), y, p)
                    y += if (ln.bold) 22f else 18f
                }
                y = h - 30f
                canvas.drawText("DueMitra · by ${Config.BRAND}", margin, y, subP)
                doc.finishPage(page)
                c.contentResolver.openOutputStream(uri, "wt")?.use { doc.writeTo(it) }
                doc.close()
                true
            } catch (e: Exception) {
                false
            }
        }
}
