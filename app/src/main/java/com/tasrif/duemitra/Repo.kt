package com.tasrif.duemitra

import android.content.Context

/** Every change goes through here so reminders and the widget stay in sync. */
object Repo {
    private fun db(c: Context) = AppDb.get(c)

    // ---------- Bills ----------

    suspend fun saveBill(c: Context, b: Bill): Long {
        val dao = db(c).bills()
        val id = if (b.id == 0L) dao.insert(b) else { dao.update(b); b.id }
        dao.get(id)?.let { Scheduler.scheduleBill(c, it) }
        Widget.refresh(c)
        return id
    }

    /** Returns what was deleted so it can be restored with [restoreBill]. */
    suspend fun deleteBill(c: Context, b: Bill): Pair<Bill, List<Payment>> {
        val dao = db(c).bills()
        val pays = dao.paymentsOf(b.id)
        Scheduler.cancelBill(c, b.id)
        dao.deletePaymentsOf(b.id)
        dao.delete(b)
        Widget.refresh(c)
        return b to pays
    }

    suspend fun restoreBill(c: Context, b: Bill, pays: List<Payment>) {
        val dao = db(c).bills()
        dao.insert(b)
        pays.forEach { dao.insertPayment(it) }
        Scheduler.scheduleBill(c, b)
        Widget.refresh(c)
    }

    /** Record a payment. Repeating bills move to the next due date; one-time bills become "paid". */
    suspend fun markPaid(c: Context, b: Bill, amount: Double, method: String, photo: String) {
        val dao = db(c).bills()
        dao.insertPayment(Payment(billId = b.id, amount = amount, method = method, paidAt = System.currentTimeMillis(), photo = photo))
        var nb = b
        if (b.type == "loan" && b.emiTotal > 0) nb = nb.copy(emiDone = minOf(b.emiDone + 1, b.emiTotal))
        val loanFinished = nb.type == "loan" && nb.emiTotal > 0 && nb.emiDone >= nb.emiTotal
        val months = repeatOf(nb.repeat).months
        nb = if (months > 0 && !loanFinished) nb.copy(dueDate = Fmt.addMonths(nb.dueDate, months))
        else nb.copy(isPaid = true)
        dao.update(nb)
        Scheduler.cancelBill(c, b.id)
        Scheduler.scheduleBill(c, nb)
        Widget.refresh(c)
    }

    // ---------- Khata ----------

    private suspend fun refreshPerson(c: Context, personId: Long) {
        val k = db(c).khata()
        val p = k.person(personId) ?: return
        Scheduler.schedulePerson(c, p, balanceOf(p.id, k.entriesOf(p.id)))
        Widget.refresh(c)
    }

    suspend fun savePerson(c: Context, p: Person): Long {
        val k = db(c).khata()
        val id = if (p.id == 0L) k.insertPerson(p) else { k.updatePerson(p); p.id }
        refreshPerson(c, id)
        return id
    }

    suspend fun deletePerson(c: Context, p: Person): Pair<Person, List<KEntry>> {
        val k = db(c).khata()
        val list = k.entriesOf(p.id)
        Scheduler.cancelPerson(c, p.id)
        k.deleteEntriesOf(p.id)
        k.deletePerson(p)
        Widget.refresh(c)
        return p to list
    }

    suspend fun restorePerson(c: Context, p: Person, list: List<KEntry>) {
        val k = db(c).khata()
        k.insertPerson(p)
        list.forEach { k.insertEntry(it) }
        refreshPerson(c, p.id)
    }

    suspend fun saveEntry(c: Context, e: KEntry) {
        val k = db(c).khata()
        if (e.id == 0L) k.insertEntry(e) else k.updateEntry(e)
        refreshPerson(c, e.personId)
    }

    suspend fun deleteEntry(c: Context, e: KEntry) {
        db(c).khata().deleteEntry(e)
        refreshPerson(c, e.personId)
    }

    suspend fun restoreEntry(c: Context, e: KEntry) {
        db(c).khata().insertEntry(e)
        refreshPerson(c, e.personId)
    }
}
