package com.ketabjoo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ketabjoo.app.model.CopyInfo

/** متن کوتاه نسخه‌های یک کتابخانه برای ردیفش در فهرست کتابخانه‌ها */
internal fun copySummary(copies: List<CopyInfo>): String {
    if (copies.isEmpty()) return "نسخه‌ای ثبت نشده"
    val ok = copies.count { it.statusKind == "ok" }
    val gone = copies.count { it.statusKind == "gone" }
    return buildString {
        append(faNum(copies.size)).append(" نسخه")
        if (ok > 0) append(" · ").append(faNum(ok)).append(" قابل امانت")
        if (gone > 0) append(" · ").append(faNum(gone)).append(" مفقود")
    }
}

/** کاشی رنگی کتابخانه — رنگ از نامش می‌آید تا کتابخانه‌ها در فهرست از هم جدا دیده شوند */
@Composable
fun LibraryTile(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val hue = remember(name) { ((name.hashCode() % 360) + 360) % 360 }
    val dark = isSystemInDarkTheme()
    val container = remember(hue, dark) {
        Color.hsl(hue.toFloat(), if (dark) 0.35f else 0.60f, if (dark) 0.28f else 0.91f)
    }
    val content = remember(hue, dark) {
        Color.hsl(hue.toFloat(), if (dark) 0.60f else 0.55f, if (dark) 0.82f else 0.36f)
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.LocalLibrary,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/** برچسب کوچک بدون کلیک (نوع ماده، ناشر، شماره‌ی سند، …) */
@Composable
fun SmallTag(text: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** عنوان یک بخش در شیت */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 6.dp, bottom = 6.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
}

/** پیام وسط‌چین برای حالت خالی/خطا، با «تلاش دوباره»ی اختیاری */
@Composable
fun SectionMessage(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(
            icon,
            container = MaterialTheme.colorScheme.surfaceVariant,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (retryLabel != null && onRetry != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onRetry) { Text(retryLabel) }
        }
    }
}

/** برچسب رنگی وضعیت یک نسخه — رنگ‌ها همان راهنمای خودِ سامانه است */
@Composable
fun StatusPill(kind: String, label: String, modifier: Modifier = Modifier) {
    val colors = copyColors()
    Surface(shape = RoundedCornerShape(999.dp), color = colors.container(kind), modifier = modifier) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.label(kind)
        )
    }
}

/** کارت یک نسخه: نوار وضعیت در لبه، برچسب وضعیت، شماره‌ی نسخه/جلد و مشخصات پیدا کردنش */
@Composable
fun CopyCard(copy: CopyInfo, modifier: Modifier = Modifier) {
    val colors = copyColors()
    val kind = copy.statusKind
    val stripe = colors.stripe(kind)
    val title = buildString {
        if (copy.copyNo.isNotBlank()) append("نسخه‌ی ").append(faNum(copy.copyNo))
        if (copy.volume.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append("جلد ").append(faNum(copy.volume))
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, stripe.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = stripe.copy(alpha = 0.06f))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(stripe)
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(kind, copy.statusLabel)
                    if (title.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (copy.reservable && kind != "gone") {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                "قابل رزرو",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                CopyLine("بخش", copy.section)
                CopyLine("رده", copy.rade)
                CopyLine("شماره‌ی ثبت", copy.regNo)
                CopyLine("بارکد", copy.barcode)
            }
        }
    }
}

/** یک خط «برچسب: مقدار»؛ مقدار با نویسه‌های جهت‌دهی جدا می‌شود تا اعداد لاتین ترتیب فارسی را به هم نزنند */
@Composable
fun CopyLine(label: String, value: String, style: TextStyle = MaterialTheme.typography.bodySmall) {
    if (value.isBlank()) return
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                append("$label: ")
            }
            // Builder.append چیزی برنمی‌گرداند؛ پس جدا جدا صدا زده می‌شود
            append("\u2066")
            append(value)
            append("\u2069")
        },
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
