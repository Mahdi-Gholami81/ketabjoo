package com.ketabjoo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * دکمه‌ی جستجو و تنظیمات پیشرفته در یک شکل: یک قرصه که بخش بزرگش «جستجو» است و در انتهای چپ
 * (پایانِ دکمه در راست‌به‌چپ) آیکون تنظیمات پشت یک خط نازک نشسته — دو ناحیه‌ی لمس که مثل
 * یک دکمه دیده می‌شوند.
 * [filtersActive] روی آیکون یک نقطه می‌گذارد تا معلوم باشد فیلتری از پیش‌فرض عوض شده است.
 */
@Composable
fun SearchFilterButton(
    onSearch: () -> Unit,
    onFilters: () -> Unit,
    modifier: Modifier = Modifier,
    filtersActive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.primary),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // بخش اصلی: جستجو
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("جستجو", color = scheme.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        // خط نازکِ جداکننده‌ی دو ناحیه
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = 13.dp)
                .width(1.dp)
                .background(scheme.onPrimary.copy(alpha = 0.28f))
        )

        // زبانه‌ی تنظیمات پیشرفته: هم‌ارتفاع و هم‌رنگِ دکمه، فقط یک آیکون
        Box(
            Modifier
                .fillMaxHeight()
                .width(56.dp)
                .clickable(onClickLabel = "تنظیمات پیشرفته", role = Role.Button, onClick = onFilters)
                .semantics { contentDescription = "تنظیمات پیشرفته" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Tune,
                contentDescription = null,
                tint = scheme.onPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
            if (filtersActive) {
                // بالای آیکون: فیلتری از پیش‌فرض عوض شده است
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 4.dp)
                        .size(9.dp)
                        .background(scheme.error, CircleShape)
                        .border(1.5.dp, scheme.primary, CircleShape)
                )
            }
        }
    }
}
