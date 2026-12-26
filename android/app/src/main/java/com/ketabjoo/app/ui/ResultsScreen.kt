package com.ketabjoo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ketabjoo.app.data.scopeChipLabel
import kotlinx.coroutines.flow.filter

/**
 * نتایج جستجو: نوار بالا (لوگو و کادر جستجو) با اسکرول به پایین جمع می‌شود و با اسکرول به بالا برمی‌گردد.
 * صفحه‌های بعدی خودشان می‌آیند: وقتی به انتهای فهرست می‌رسیم صفحه‌ی بعد بارگذاری می‌شود.
 */
@Composable
fun ResultsScreen(state: AppState) {
    val box = rememberSearchBox(state)
    val showingSuggestions = box.suggestions.isNotEmpty()
    val listState = rememberLazyListState()
    val header = rememberHideOnScroll(listState)

    Column(
        Modifier
            .fillMaxSize()
            .nestedScroll(header.connection)
    ) {
        // با فوکوس گرفتن کادر (پیشنهادها) نوار همیشه پیدا است
        AnimatedVisibility(
            visible = !header.hidden || box.focused,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { box.dismiss(); state.goHome() },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "بازگشت به خانه",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(4.dp))
                // نوار بالا فقط عبارت جستجو را نشان می‌دهد؛ فیلترها از چیپ مکان کنار عنوان نتایج
                SearchField(box, Modifier.weight(1f))
            }
        }

        if (showingSuggestions) {
            // تا وقتی پیشنهادها باز هستند، جای لیست نتایج را می‌گیرند
            SearchSuggestions(
                box,
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        } else {
            when {
                state.loading && state.rows.isEmpty() -> LoadingList()
                state.rows.isEmpty() && state.errorMsg != null -> ErrorState(state)
                state.rows.isEmpty() && !state.loading -> EmptyState()
                else -> ResultsList(state, listState)
            }
        }
    }
}

/**
 * عنوان نتایج: شمار نتیجه و عبارت، و کنارش چیپ مکان جستجو — تنها راه فیلترها از این صفحه.
 * مکان فعلی (کل کشور، استان یا شهر) را می‌گوید و لمسش شیت فیلترها را باز می‌کند.
 */
@Composable
private fun ResultsTitle(state: AppState) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${faNum(state.total)} نتیجه برای «${state.lastQuery}»",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(10.dp))
        ScopeChip(
            label = scopeChipLabel(state.filters, state.ostans, state.cities),
            onClick = { state.openFilters() }
        )
    }
}

/** چیپ کوچک مکان با فلش: لمسش فیلترها را باز می‌کند */
@Composable
private fun ScopeChip(label: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = primary.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.28f))
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = primary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
        }
    }
}

/** چند کارت مانده به انتها صفحه‌ی بعد خواسته می‌شود تا کاربر هیچ‌وقت به ته فهرست نرسد */
private const val LOAD_AHEAD = 4

/** فهرست نتایج؛ عنوان با محتوا اسکرول می‌شود و نزدیک انتهایش صفحه‌ی بعد خودش می‌آید */
@Composable
private fun ResultsList(state: AppState, listState: LazyListState) {
    // آخرین آیتم دیده‌شده به انتهای فهرست که رسید، صفحه‌ی بعد خواسته می‌شود.
    // کلید صفحه است: بعد از هر صفحه‌ی تازه، دوباره از همین‌جا سنجیده می‌شود
    LaunchedEffect(listState, state.page) {
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to state.rows.size
        }.filter { (last, size) -> last >= size - LOAD_AHEAD }
            .collect { state.loadMore() }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "title", contentType = "title") { ResultsTitle(state) }
        items(state.rows, key = { it.recordNumber }, contentType = { "book" }) { row ->
            BookCard(state, row)
        }
        item(key = "footer", contentType = "footer") { ListFooter(state) }
    }
}

/** انتهای فهرست: وضعیت صفحه‌ی بعد (در حال آمدن، خطا، یا همه‌ی نتایج نمایش داده شد) */
@Composable
private fun ListFooter(state: AppState) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            state.loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "کتاب‌های بیشتر…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.loadMoreFailed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "کتاب‌های بیشتر بارگذاری نشد",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { state.retry() }) { Text("تلاش دوباره") }
            }
            state.endReached && state.rows.size > PAGE_SIZE -> Text(
                "همه‌ی ${faNum(state.total)} نتیجه نمایش داده شد",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            else -> Spacer(Modifier.height(1.dp))
        }
    }
}

/** جای‌نگه‌دارِ کارت‌ها تا جواب جستجو برسد */
@Composable
private fun LoadingList() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(6) { SkeletonCard() }
    }
}

@Composable
private fun SkeletonCard() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        ShimmerBox(
            Modifier
                .width(64.dp)
                .height(92.dp),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShimmerBox(Modifier.fillMaxWidth(0.8f).height(18.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(14.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.4f).height(14.dp))
            ShimmerBox(
                Modifier
                    .width(130.dp)
                    .height(22.dp),
                shape = RoundedCornerShape(999.dp)
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(Icons.Filled.SearchOff)
        Spacer(Modifier.height(10.dp))
        Text("نتیجه‌ای پیدا نشد", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "عبارت را کوتاه‌تر بنویسید یا فیلترها را بازتر کنید.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorState(state: AppState) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(
            Icons.Filled.CloudOff,
            container = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(10.dp))
        Text("ارتباط با سامانه ممکن نشد", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "جزئیات: ${state.errorMsg ?: ""}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(14.dp))
        Button(onClick = { state.retry() }) { Text("تلاش دوباره") }
    }
}
