package com.tasrif.duemitra

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.PrimaryKey

// ---------------- Database tables ----------------

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val name: String,
    val amount: Double,
    val minDue: Double = 0.0,
    val dueDate: Long,
    val repeat: String = "m",
    val grp: String = "me",
    val remind: String = "7,3,1,0",
    val note: String = "",
    val isPaid: Boolean = false,
    val emiTotal: Int = 0,
    val emiDone: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun remindDays(): List<Int> = remind.split(",").mapNotNull { it.trim().toIntOrNull() }
}

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val amount: Double,
    val method: String,
    val paidAt: Long,
    val photo: String = ""
)

@Entity(tableName = "people")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val returnDate: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/** kind: "g" = I gave (they owe me), "r" = I received */
@Entity(tableName = "entries")
data class KEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val kind: String,
    val amount: Double,
    val note: String = "",
    val date: Long,
    val photo: String = ""
)

fun balanceOf(personId: Long, entries: List<KEntry>): Double =
    entries.filter { it.personId == personId }.sumOf { if (it.kind == "g") it.amount else -it.amount }

// ---------------- Fixed lists ----------------

data class BillType(val key: String, val icon: ImageVector, val en: String, val bn: String, val color: Color)

val BILL_TYPES = listOf(
    BillType("cc", Icons.Filled.CreditCard, "Credit card", "ক্রেডিট কার্ড", Color(0xFF7C3AED)),
    BillType("dc", Icons.Filled.AccountBalanceWallet, "Debit card fee", "ডেবিট কার্ড চার্জ", Color(0xFF0891B2)),
    BillType("el", Icons.Filled.Bolt, "Electricity", "বিদ্যুৎ বিল", Color(0xFFD97706)),
    BillType("mob", Icons.Filled.PhoneAndroid, "Mobile", "মোবাইল রিচার্জ", Color(0xFF2563EB)),
    BillType("dth", Icons.Filled.Tv, "DTH / Cable", "DTH / কেবল", Color(0xFFDB2777)),
    BillType("net", Icons.Filled.Wifi, "WiFi / Internet", "WiFi / ইন্টারনেট", Color(0xFF0D9488)),
    BillType("gas", Icons.Filled.LocalFireDepartment, "LPG gas", "গ্যাস সিলিন্ডার", Color(0xFFEA580C)),
    BillType("wat", Icons.Filled.WaterDrop, "Water / Municipal", "জল / পৌরকর", Color(0xFF0284C7)),
    BillType("loan", Icons.Filled.AccountBalance, "Loan EMI", "লোন EMI", Color(0xFFB91C1C)),
    BillType("rent", Icons.Filled.Home, "Rent", "ভাড়া", Color(0xFF4F46E5)),
    BillType("ins", Icons.Filled.HealthAndSafety, "Insurance", "বিমা", Color(0xFF059669)),
    BillType("lic", Icons.Filled.Umbrella, "LIC premium", "LIC প্রিমিয়াম", Color(0xFFCA8A04)),
    BillType("sip", Icons.Filled.Savings, "SIP / RD", "SIP / RD / সঞ্চয়", Color(0xFF16A34A)),
    BillType("edu", Icons.Filled.School, "School fees", "স্কুল / টিউশন ফি", Color(0xFF9333EA)),
    BillType("ott", Icons.Filled.PlayCircle, "Subscriptions", "সাবস্ক্রিপশন", Color(0xFFE11D48)),
    BillType("tax", Icons.Filled.Gavel, "Tax", "ট্যাক্স / কর", Color(0xFF475569)),
    BillType("veh", Icons.Filled.DirectionsCar, "Vehicle", "গাড়ি (PUC / FASTag)", Color(0xFF0F766E)),
    BillType("oth", Icons.Filled.MoreHoriz, "Other", "অন্যান্য", Color(0xFF64748B))
)

fun billType(key: String): BillType = BILL_TYPES.firstOrNull { it.key == key } ?: BILL_TYPES.last()

data class Rep(val key: String, val months: Int, val en: String, val bn: String)

val REPEATS = listOf(
    Rep("n", 0, "Once", "একবার"),
    Rep("m", 1, "Monthly", "প্রতি মাসে"),
    Rep("b", 2, "Every 2 months", "২ মাস পরপর"),
    Rep("q", 3, "Quarterly", "৩ মাস পরপর"),
    Rep("h", 6, "Half-yearly", "৬ মাস পরপর"),
    Rep("y", 12, "Yearly", "প্রতি বছর")
)

fun repeatOf(key: String): Rep = REPEATS.firstOrNull { it.key == key } ?: REPEATS[0]

data class Grp(val key: String, val en: String, val bn: String, val icon: ImageVector)

val GROUPS = listOf(
    Grp("me", "Me", "নিজের", Icons.Filled.Person),
    Grp("fam", "Family", "পরিবার", Icons.Filled.Groups),
    Grp("shop", "Shop", "দোকান", Icons.Filled.Storefront)
)

fun grpOf(key: String): Grp = GROUPS.firstOrNull { it.key == key } ?: GROUPS[0]

val METHODS = listOf(
    Triple("upi", "UPI", "UPI"),
    Triple("card", "Card", "কার্ড"),
    Triple("net", "Net banking", "নেট ব্যাংকিং"),
    Triple("cash", "Cash", "ক্যাশ"),
    Triple("other", "Other", "অন্যান্য")
)

val REMIND_OPTIONS = listOf(7, 3, 1, 0)

val AVATAR_COLORS = listOf(
    Color(0xFF0D9488), Color(0xFF7C3AED), Color(0xFFD97706), Color(0xFF2563EB),
    Color(0xFFDB2777), Color(0xFF059669), Color(0xFF4F46E5), Color(0xFFB91C1C)
)
