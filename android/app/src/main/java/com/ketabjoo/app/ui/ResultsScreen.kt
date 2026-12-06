package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.model.BookRow

@Composable
fun ResultsScreen(state: AppState) {
    Column(Modifier.fillMaxSize()) {
        // نوار بالای فشرده: لوگو + جعبه جستجو + فیلتر
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "کتاب‌جو",
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { state.goHome() }
                    .padding(horizontal = 6.dp)
            )
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                singleLine = true,
                shape = RoundedCornerShape(26.dp),
                placeholder = { Text("نام کتاب…", fontSize = 14.sp) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { state.runSearch(1) })
            )
            IconButtonCompact(icon = { Icon(Icons.Filled.Search, contentDescription = "جستجو") }) {
                state.runSearch(1)
            }
            IconButtonCompact(icon = { Icon(Icons.Filled.Menu, contentDescription = "فیلترها") }) {
                state.showFilters = true
            }
        }

        Text(
            buildString {
                append(faNum(state.total))
                append(" نتیجه برای «")
                append(state.lastQuery)
                append("»")
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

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

@Composable
private fun ResultsList(state: AppState) {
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
        PagerRow(state)
    }
}

@Composable
private fun BookCard(state: AppState, row: BookRow) {
    Card(
        onClick = { state.openDetails(row) },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp)) {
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
                val count = state.libCounts[row.recordNumber]
                val label = when {
                    count == null -> "در حال دریافت کتابخانه‌ها…"
                    count > 0 -> "موجود در ${faNum(count)} کتابخانه"
                    else -> "در کتابخانه‌ها موجود نیست"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (count != null && count > 0)
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (count != null && count > 0)
                            MaterialTheme.colorScheme.secondary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PagerRow(state: AppState) {
    val pages = if (state.pageSize > 0) (state.total + state.pageSize - 1) / state.pageSize else 1
    Surface(tonalElevation = 2.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { state.runSearch(1) },
                enabled = state.page > 1 && !state.loading,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) { Text("اول") }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = { state.runSearch(state.page - 1) },
                enabled = state.page > 1 && !state.loading,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) { Text("قبلی") }
            Text(
                "صفحه‌ی ${faNum(state.page)} از ${faNum(pages)}",
                modifier = Modifier.padding(horizontal = 12.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
            Button(
                onClick = { state.runSearch(state.page + 1) },
                enabled = state.page < pages && !state.loading,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) { Text("بعدی") }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = { state.runSearch(pages) },
                enabled = state.page < pages && !state.loading,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) { Text("آخر") }
        }
    }
}

@Composable
private fun LoadingList() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("در حال جستجو…", color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@Composable
private fun IconButtonCompact(icon: @Composable () -> Unit, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}
