package com.ketabjoo.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.api.GithubUpdater

@Composable
fun HomeScreen(state: AppState) {
    val box = rememberSearchBox(state)
    val context = LocalContext.current
    val showingSuggestions = box.suggestions.isNotEmpty()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val suggestionsMaxHeight = maxHeight * 0.42f
        // ورود به کتاب‌های نشان‌شده
        SavedBooksButton(
            count = state.bookmarks.size,
            onClick = {
                box.dismiss()
                state.openSaved()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Brand(visible = !box.focused)
            SearchField(box, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            if (showingSuggestions) {
                // پنل پیشنهادها جای دکمه‌ها را می‌گیرد تا با کیبوردِ باز زیرش پنهان نشود
                SearchSuggestions(
                    box,
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = suggestionsMaxHeight)
                        .verticalScroll(rememberScrollState())
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { box.submit() },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("جستجو", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            box.dismiss()
                            state.showFilters = true
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تنظیمات پیشرفته", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (!box.focused) {
                Text(
                    "داده‌ها از سامانه‌ی کتابخانه‌های عمومی کشور (samanpl.ir)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        // نشان مینیمال بروزرسانی — گوشه‌ی پایین صفحه‌ی خانه
        state.updateInfo?.let { info ->
            UpdatePill(
                info = info,
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl))
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
}

/** لوگو و عنوان؛ با فوکوس گرفتن کادر جستجو جمع می‌شود تا برای پیشنهادها جا باز شود */
@Composable
private fun ColumnScope.Brand(visible: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(listOf(scheme.primary, scheme.secondary))
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 20.dp)
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(gradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "کتاب‌جو",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.headlineLarge.copy(brush = gradient)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "جستجوی کتاب در کتابخانه‌های عمومی شهر قم",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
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

@Composable
private fun UpdatePill(info: GithubUpdater.UpdateInfo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = modifier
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
