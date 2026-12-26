package com.ketabjoo.app.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.indication
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * دکمه‌ی جستجو و دکمه‌ی تنظیمات پیشرفته در یک کنترل: یک قرصه‌ی «جستجو» که یک زبانه‌ی کوچک‌تر
 * (فیلترها) به انتهایش چسبیده است — مثل برچسبی که به دکمه الصاق شده.
 * در [compact] (داخل کادر جستجو) نوشته نیست و فقط آیکون‌ها دیده می‌شوند.
 * [filtersActive] روی زبانه یک نقطه می‌گذارد تا معلوم باشد فیلتری از پیش‌فرض عوض شده است.
 */
@Composable
fun SearchFilterButton(
    onSearch: () -> Unit,
    onFilters: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    filtersActive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tagInteractions = remember { MutableInteractionSource() }
    val ripple = LocalIndication.current
    // گوشه‌های بیرونی گرد و گوشه‌های داخلی (سمت زبانه) کم‌گرد؛ در راست‌به‌چپ زبانه سمت چپ دکمه است
    val outer = if (compact) 22.dp else 26.dp
    val mainShape = if (rtl) {
        RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = 9.dp, bottomEnd = 9.dp)
    } else {
        RoundedCornerShape(topEnd = outer, bottomEnd = outer, topStart = 9.dp, bottomStart = 9.dp)
    }
    val tagOuter = if (compact) 20.dp else 22.dp
    val tagShape = if (rtl) {
        RoundedCornerShape(topEnd = tagOuter, bottomEnd = tagOuter, topStart = 9.dp, bottomStart = 9.dp)
    } else {
        RoundedCornerShape(topStart = tagOuter, bottomStart = tagOuter, topEnd = 9.dp, bottomEnd = 9.dp)
    }

    Row(modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        // بخش اصلی: جستجو
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(mainShape)
                .background(scheme.primary)
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center
        ) {
            Row(
                Modifier.padding(horizontal = if (compact) 0.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(if (compact) 22.dp else 20.dp)
                )
                if (!compact) {
                    Spacer(Modifier.width(8.dp))
                    Text("جستجو", color = scheme.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        // زبانه‌ی تنظیمات پیشرفته: کمی کوتاه‌تر تا مثل برچسبِ چسبیده به دکمه دیده شود.
        // ناحیه‌ی لمس تمام ارتفاع را می‌گیرد، ولی موج لمس فقط داخل شکل زبانه می‌ماند
        Box(
            Modifier
                .fillMaxHeight()
                .clickable(
                    interactionSource = tagInteractions,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "تنظیمات پیشرفته",
                    onClick = onFilters
                )
                .semantics { contentDescription = "تنظیمات پیشرفته" },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .height(40.dp)
                    .clip(tagShape)
                    .background(scheme.secondaryContainer)
                    .indication(tagInteractions, ripple)
                    .padding(horizontal = if (compact) 10.dp else 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                if (filtersActive) {
                    // بالای وسط زبانه: در هر دو جهت چیدمان بیرون از گوشه‌ی گرد می‌ماند
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = 2.dp)
                            .size(8.dp)
                            .background(scheme.error, CircleShape)
                    )
                }
            }
        }
    }
}
