package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(state: AppState) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxWidth()) {
        // ورود به کتاب‌های نشان‌شده
        SavedBooksButton(
            count = state.bookmarks.size,
            onClick = { state.openSaved() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(64.dp))
            Text(
                "کتاب‌جو",
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "جستجوی کتاب در کتابخانه‌های عمومی شهر قم",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(28.dp))
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("نام کتاب را بنویسید… مثل: بینوایان") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { state.runSearch(1) })
            )
            Spacer(Modifier.height(16.dp))
            Row {
                Button(
                    onClick = { state.runSearch(1) },
                    modifier = Modifier.width(120.dp).height(46.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("جستجو", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { state.showFilters = true },
                    modifier = Modifier.height(46.dp)
                ) {
                    Text("تنظیمات پیشرفته", color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "داده‌ها از سامانه‌ی کتابخانه‌های عمومی کشور (samanpl.ir)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // نشان مینیمال بروزرسانی — گوشه‌ی پایین صفحه‌ی خانه
        state.updateInfo?.let { info ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
                    .clickable {
                        ctx.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(info.releaseUrl)
                            )
                        )
                    }
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "نسخه‌ی جدید (${faNum(info.latestVersion)}) — دریافت",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

/** آیکون نشان با شمار کتاب‌های ذخیره‌شده */
@Composable
private fun SavedBooksButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BadgedBox(
        badge = { if (count > 0) Badge { Text(faNum(count)) } },
        modifier = modifier
    ) {
        IconButton(onClick = onClick) {
            Icon(
                Icons.Filled.Bookmarks,
                contentDescription = if (count > 0) "ذخیره‌شده‌ها، ${faNum(count)} کتاب" else "ذخیره‌شده‌ها",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
