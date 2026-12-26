package com.ketabjoo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * کتاب‌های نشان‌شده — جدیدترین اول.
 * شمار کتابخانه‌های هر کتاب برای مکان جستجوی فعلی است؛ اگر در آن مکان نبود، روی کارت پیشنهاد
 * جستجو در شهرهای دیگر می‌آید و با باز کردن کتاب همین‌جا از همه‌ی کشور پرس‌وجو می‌شود.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(state: AppState) {
    val listState = rememberLazyListState()
    val header = rememberHideOnScroll(listState)

    Column(
        Modifier
            .fillMaxSize()
            .nestedScroll(header.connection)
    ) {
        // نوار عنوان با اسکرول به پایین جمع می‌شود تا کتاب‌ها جا داشته باشند
        AnimatedVisibility(
            visible = !header.hidden,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text("ذخیره‌شده‌ها", fontWeight = FontWeight.Bold)
                        Text(
                            "${faNum(state.bookmarks.size)} کتاب",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { state.goHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }

        if (state.bookmarks.isEmpty()) {
            SavedEmpty()
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.bookmarks, key = { it.book.recordNumber }) { bookmark ->
                    BookCard(state, bookmark.book, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun SavedEmpty() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(Icons.Outlined.Bookmark, container = MaterialTheme.colorScheme.surfaceVariant, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Text("هنوز کتابی ذخیره نکرده‌اید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "در نتایج جستجو، روی آیکون نشانِ هر کتاب بزنید تا این‌جا ذخیره شود.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
