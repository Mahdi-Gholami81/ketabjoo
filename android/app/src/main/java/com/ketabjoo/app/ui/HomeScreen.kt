package com.ketabjoo.app.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.api.GithubUpdater
import com.ketabjoo.app.data.hasCustomFilters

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
                // جستجو و تنظیمات پیشرفته در یک دکمه؛ زیرش فقط وقتی چیزی برای پرسیدن هست، کارت مکان می‌آید
                SearchFilterButton(
                    onSearch = { box.submit() },
                    onFilters = {
                        box.dismiss()
                        state.openFilters()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    filtersActive = hasCustomFilters(state.filters)
                )
                state.locationPrompt?.let { province ->
                    Spacer(Modifier.height(12.dp))
                    LocationHint(
                        province = province,
                        onConfirm = { state.confirmLocation() },
                        onChange = {
                            box.dismiss()
                            state.openFilters()
                        }
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (!box.focused) HomeFooter(state, context)
        }

        // نشان مینیمال بروزرسانی — گوشه‌ی پایین صفحه‌ی خانه
        state.updateInfo?.let { info ->
            UpdatePill(
                info = info,
                onClick = { openUrl(context, info.url) },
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
            BrandMark(76.dp, 38.dp, gradient)
            Spacer(Modifier.height(14.dp))
            Text(
                "کتاب‌جو",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.headlineLarge.copy(brush = gradient)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "جستجوی کتاب در کتابخانه‌های عمومی کشور",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** نشان برنامه: مربع گرد با گرادیان و کتاب باز */
@Composable
fun BrandMark(size: Dp, iconSize: Dp, gradient: Brush) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.2f))
            .background(gradient),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * «به نظر می‌رسد در همین استان هستید» — کارت کوچک زیر دکمه‌ی جستجو، فقط تا وقتی کاربر جواب نداده.
 * جستجو همین حالا در کتابخانه‌های همین استان انجام می‌شود؛ با «همین است» کارت برای همیشه می‌رود و
 * با «استان دیگری» شیت فیلترها باز می‌شود (و از آن پس مکان دستی می‌ماند).
 */
@Composable
private fun LocationHint(province: String, onConfirm: () -> Unit, onChange: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, scheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = scheme.secondary,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "به نظر می‌رسد در $province هستید",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "جستجو فعلاً در کتابخانه‌های همین استان است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onChange) { Text("استان دیگری") }
                Button(onClick = onConfirm) { Text("همین است") }
            }
        }
    }
}

/** پایین صفحه‌ی خانه: «درباره» (نسخه و بروزرسانی) و لینک پروژه در گیت‌هاب */
@Composable
private fun HomeFooter(state: AppState, context: Context) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { state.showAbout = true }) {
            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text("درباره‌ی کتاب‌جو", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "·",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge
        )
        TextButton(onClick = { openUrl(context, GithubUpdater.repoUrl) }) {
            Text("GitHub", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(12.dp))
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
private fun UpdatePill(info: GithubUpdater.Release, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
                "نسخه‌ی جدید (${faNum(info.version)}) — دریافت",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
