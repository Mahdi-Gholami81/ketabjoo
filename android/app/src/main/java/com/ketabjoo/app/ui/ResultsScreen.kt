package com.ketabjoo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ResultsScreen(state: AppState) {
    val box = rememberSearchBox(state)
    val showingSuggestions = box.suggestions.isNotEmpty()

    Column(Modifier.fillMaxSize()) {
        // نوار بالای فشرده: لوگو + جعبه‌ی جستجو (دکمه‌ی فیلتر داخل خود کادر)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { state.goHome() },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = "بازگشت به خانه",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(4.dp))
            SearchField(
                box,
                Modifier.weight(1f),
                leading = {
                    IconButton(onClick = {
                        box.dismiss()
                        state.showFilters = true
                    }) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = "تنظیمات پیشرفته",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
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
            ResultsTitle(state)
            // حین عوض شدن صفحه، نتیجه‌ی فعلی می‌ماند و فقط این نوار نشان می‌دهد
            if (state.loading && state.rows.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            when {
                state.loading && state.rows.isEmpty() -> LoadingList()
                state.rows.isEmpty() && state.errorMsg != null -> ErrorState(state)
                state.rows.isEmpty() -> EmptyState()
                else -> ResultsList(state)
            }
        }
    }
}

@Composable
private fun ResultsTitle(state: AppState) {
    Text(
        "${faNum(state.total)} نتیجه برای «${state.lastQuery}»",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ResultsList(state: AppState) {
    val pages = pageCount(state.total, state.pageSize)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.rows, key = { it.recordNumber }) { row ->
                BookCard(state, row)
            }
        }
        // با یک صفحه، پیجر فقط جا می‌گیرد
        if (pages > 1) PagerRow(state, pages)
    }
}

private fun pageCount(total: Int, pageSize: Int): Int =
    if (pageSize > 0) (total + pageSize - 1) / pageSize else 1

/** قبلی/بعدی و «صفحه‌ی فعلی از کل» — تا وقتی صفحه‌ی بعدی می‌آید قفل است */
@Composable
private fun PagerRow(state: AppState, pages: Int) {
    Surface(tonalElevation = 2.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // در راست‌به‌چپ «قبلی» به سمت راست و «بعدی» به سمت چپ اشاره می‌کند
            FilledTonalIconButton(
                onClick = { state.runSearch(state.page - 1) },
                enabled = state.page > 1 && !state.loading
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "صفحه‌ی قبلی")
            }
            Text(
                "صفحه‌ی ${faNum(state.page)} از ${faNum(pages)}",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FilledTonalIconButton(
                onClick = { state.runSearch(state.page + 1) },
                enabled = state.page < pages && !state.loading
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "صفحه‌ی بعدی")
            }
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
        Button(onClick = { state.runSearch(state.page) }) { Text("تلاش دوباره") }
    }
}
