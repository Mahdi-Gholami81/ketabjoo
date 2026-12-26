package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.model.BookRow

/** کارت یک کتاب در فهرست نتایج و ذخیره‌شده‌ها */
@Composable
fun BookCard(state: AppState, row: BookRow, modifier: Modifier = Modifier) {
    // شمار کتابخانه‌ها فقط برای کارت‌هایی پرسیده می‌شود که روی صفحه‌اند (LazyColumn فقط همان‌ها را می‌سازد)
    LaunchedEffect(row.recordNumber, state.scopeKey) { state.ensureLibCount(row) }
    val saved = state.isSaved(row)
    // در مکان فعلی نیست؟ کارت پیشنهاد می‌دهد در شهرهای دیگر بگردیم (در کل کشور که باشیم جای دیگری نمی‌ماند)
    val elsewhere: (() -> Unit)? = if (state.filters.wholeCountry) null else ({ state.openDetails(row) })

    Card(
        onClick = { state.openDetails(row) },
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            CoverBox(
                title = row.title,
                recordNumber = row.recordNumber,
                modifier = Modifier.width(64.dp),
                height = 92.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    row.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.creators.isNotEmpty()) {
                    Text(
                        row.creators,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (row.publisher.isNotEmpty()) {
                    Text(
                        row.publisher,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                LibCountChip(
                    count = state.libCounts[row.recordNumber],
                    elsewhere = elsewhere,
                    onRetry = { state.retryLibCount(row) }
                )
            }
            // نشانِ کتاب؛ کلیکش به کارت (باز کردن جزئیات) نمی‌رسد
            IconToggleButton(checked = saved, onCheckedChange = { state.toggleBookmark(row) }) {
                Icon(
                    imageVector = if (saved) Icons.Filled.Bookmark else Icons.Outlined.Bookmark,
                    contentDescription = if (saved) "برداشتن نشان" else "ذخیره‌ی کتاب",
                    tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * برچسب «موجود در N کتابخانه» — خطای شبکه «نامشخص» نشان داده می‌شود، نه «موجود نیست».
 * وقتی کتاب در مکان فعلی نیست و [elsewhere] تهی نیست، برچسب دکمه می‌شود: جستجو در شهرهای دیگر.
 */
@Composable
private fun LibCountChip(count: LibCount?, elsewhere: (() -> Unit)?, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val text: String
    val container: Color
    val content: Color
    var onClick: (() -> Unit)? = null
    when {
        count == null || count.loading -> {
            text = "در حال دریافت کتابخانه‌ها…"
            container = scheme.surfaceVariant
            content = scheme.onSurfaceVariant
        }
        count.failed -> {
            text = "کتابخانه‌ها: نامشخص — تلاش دوباره"
            container = scheme.error.copy(alpha = 0.12f)
            content = scheme.error
            onClick = onRetry
        }
        count.value == 0 && elsewhere != null -> {
            text = "در این مکان نیست — جستجو در شهرهای دیگر"
            container = scheme.secondary.copy(alpha = 0.14f)
            content = scheme.secondary
            onClick = elsewhere
        }
        count.value == 0 -> {
            text = "در کتابخانه‌های کشور موجود نیست"
            container = scheme.surfaceVariant
            content = scheme.onSurfaceVariant
        }
        else -> {
            text = "موجود در ${faNum(count.value ?: 0)} کتابخانه"
            container = scheme.secondary.copy(alpha = 0.14f)
            content = scheme.secondary
        }
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
        modifier = Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = content
        )
    }
}
