@file:OptIn(ExperimentalMaterial3Api::class)

package com.tasrif.duemitra.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasrif.duemitra.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun tx(): Tx = LocalTx.current

data class Status(val label: String, val fg: Color, val bg: Color)

fun billStatus(b: Bill, t: Tx): Status {
    if (b.isPaid) return Status(t.s("Paid", "পরিশোধিত"), Success, Color(0xFFD1FAE5))
    val d = Fmt.daysLeft(b.dueDate)
    return when {
        d < 0 -> Status(t.s("Overdue", "সময় পেরিয়েছে"), Danger, Color(0xFFFEE2E2))
        d <= 3 -> Status(t.s("Due soon", "শীঘ্রই"), Warn, Color(0xFFFEF3C7))
        else -> Status(t.s("Upcoming", "আসছে"), Info, Color(0xFFDBEAFE))
    }
}

fun billDueText(b: Bill, t: Tx): String =
    if (b.isPaid) t.s("Done", "সম্পন্ন") else Fmt.dueText(t, Fmt.daysLeft(b.dueDate))

@Composable
fun TypeIcon(type: String, size: Dp = 42.dp) {
    val bt = billType(type)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3.4f)).background(bt.color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) { Icon(bt.icon, contentDescription = null, tint = bt.color, modifier = Modifier.size(size * 0.55f)) }
}

/** Bill icon — a credit card shows its bank (name + colour), everything else the normal type icon */
@Composable
fun BillIcon(b: Bill, size: Dp = 42.dp) {
    val bk = bankOf(b)
    if (bk == null) { TypeIcon(b.type, size); return }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3.4f)).background(bk.color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            bk.short.take(5).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            fontSize = (size.value * (if (bk.short.length <= 3) 0.30f else if (bk.short.length <= 5) 0.22f else 0.18f)).sp
        )
    }
}

@Composable
fun Avatar(name: String, id: Long, size: Dp = 42.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(AVATAR_COLORS[(id % AVATAR_COLORS.size).toInt()]),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase(), color = Color.White,
            fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.42f).sp
        )
    }
}

@Composable
fun Pill(text: String, fg: Color, bg: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, icons: Map<String, ImageVector> = emptyMap()) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options, key = { it.first }) { (key, label) ->
            val ic = icons[key]
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                label = { Text(label, maxLines = 1) },
                leadingIcon = if (ic != null) ({ Icon(ic, null, Modifier.size(16.dp)) }) else null,
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp, track: Color = MaterialTheme.colorScheme.surfaceVariant) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
fun Note(text: String, icon: ImageVector = Icons.Filled.VerifiedUser, fg: Color = Color(0xFF065F46), bg: Color = Color(0xFFECFDF5)) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = fg, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
fun DCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = border) {
            Column(Modifier.padding(14.dp), content = content)
        }
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border) {
            Column(Modifier.padding(14.dp), content = content)
        }
    }
}

@Composable
fun BigButton(text: String, icon: ImageVector?, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun BillRow(b: Bill, onClick: () -> Unit) {
    val t = tx()
    val s = billStatus(b, t)
    DCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BillIcon(b)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val bt = billType(b.type)
                val cl = cardLabel(b)
                Text(
                    (if (cl.isNotEmpty()) "$cl · " else "${t.s(bt.en, bt.bn)} · ") + "${t.s(grpOf(b.grp).en, grpOf(b.grp).bn)} · ${Fmt.date(b.dueDate, t.bn, true)}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.money(b.amount), fontWeight = FontWeight.Bold)
                Text(billDueText(b, t), fontSize = 11.sp, color = s.fg)
            }
        }
    }
}

@Composable
fun PersonRow(p: Person, bal: Double, lastDate: Long?, onClick: () -> Unit) {
    val t = tx()
    val col = when { bal > 0 -> Success; bal < 0 -> Danger; else -> MaterialTheme.colorScheme.onSurfaceVariant }
    DCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name, p.id)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = buildString {
                    if (lastDate != null) append(t.s("Last: ", "শেষ লেনদেন: ") + Fmt.date(lastDate, t.bn, true))
                    if (p.returnDate > 0 && bal != 0.0) append(" · " + Fmt.dueText(t, Fmt.daysLeft(p.returnDate)))
                }
                if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.money(bal), fontWeight = FontWeight.Bold, color = col)
                Text(
                    when { bal > 0 -> t.s("To get", "পাবো"); bal < 0 -> t.s("To give", "দেবো"); else -> t.s("Settled", "মিটে গেছে") },
                    fontSize = 11.sp, color = col
                )
            }
        }
    }
}

@Composable
fun Thumb(path: String, size: Dp) {
    var bmp by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) { bmp = withContext(Dispatchers.IO) { Photos.load(path, 300) } }
    bmp?.let {
        Image(it, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun pickDate(context: Context, initial: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { timeInMillis = if (initial > 0) initial else System.currentTimeMillis() }
    DatePickerDialog(context, { _, y, m, d ->
        val c = Calendar.getInstance()
        c.set(y, m, d, 9, 0, 0)
        c.set(Calendar.MILLISECOND, 0)
        onPicked(c.timeInMillis)
    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

@Composable
fun SheetTitle(title: String, sub: String? = null, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (sub != null) Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "close") }
    }
}

@Composable
fun ErrorText(msg: String) {
    if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
}
