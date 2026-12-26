package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.BuildConfig
import com.ketabjoo.app.api.GithubUpdater

/**
 * «درباره‌ی کتاب‌جو»: نسخه‌ی نصب‌شده، بررسی بروزرسانی (آخرین نسخه را دارید یا نه) و لینک‌های پروژه.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(state: AppState) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = { state.showAbout = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            val scheme = MaterialTheme.colorScheme
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(64.dp, 32.dp, Brush.linearGradient(listOf(scheme.primary, scheme.secondary)))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("کتاب‌جو", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(
                        "نسخه‌ی ${faNum(BuildConfig.VERSION_NAME)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "جستجوی کتاب در کتابخانه‌های عمومی کشور. رایگان، بدون حساب کاربری؛ همه‌ی داده‌ها از همین سامانه می‌آید.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))
            UpdateSection(state) { openUrl(context, it) }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LinkRow(
                icon = { Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = "صفحه‌ی پروژه در GitHub",
                subtitle = "کد، مستندات و فایل نصبی"
            ) { openUrl(context, GithubUpdater.repoUrl) }
            LinkRow(
                icon = { Icon(Icons.Filled.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = "نسخه‌های منتشرشده",
                subtitle = "تاریخچه‌ی تغییرات و دانلود"
            ) { openUrl(context, GithubUpdater.releasesUrl) }
            LinkRow(
                icon = { Icon(Icons.Filled.Feedback, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = "گزارش مشکل یا پیشنهاد",
                subtitle = "مشکل‌ها و پیشنهادها را در GitHub بنویسید"
            ) { openUrl(context, GithubUpdater.issuesUrl) }

            Spacer(Modifier.height(10.dp))
            Text(
                "مکان جستجو در هر اجرا از روی اینترنت و با دو سرویس عمومی (\u2066ipwho.is\u2069 و \u2066ip-api.com\u2069) " +
                    "تشخیص داده می‌شود؛ از گوشی شما چیزی جز خودِ اتصال به آن‌ها نمی‌رود. اگر خودتان استان را انتخاب کنید، " +
                    "دیگر خودکار عوض نمی‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "داده‌ها از سامانه‌ی کتابخانه‌های عمومی کشور (samanpl.ir) دریافت می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** بخش بروزرسانی: وضعیت آخرین بررسی و دکمه‌ی بررسی/دریافت */
@Composable
private fun UpdateSection(state: AppState, open: (String) -> Unit) {
    val check = state.updateCheck
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (check) {
                        is GithubUpdater.UpdateCheck.UpToDate -> Icons.Filled.CheckCircle
                        is GithubUpdater.UpdateCheck.Available -> Icons.Filled.NewReleases
                        is GithubUpdater.UpdateCheck.Failed -> Icons.Filled.ErrorOutline
                        else -> Icons.Filled.SystemUpdate
                    },
                    contentDescription = null,
                    tint = when (check) {
                        is GithubUpdater.UpdateCheck.UpToDate -> MaterialTheme.colorScheme.secondary
                        is GithubUpdater.UpdateCheck.Available -> MaterialTheme.colorScheme.primary
                        is GithubUpdater.UpdateCheck.Failed -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("بروزرسانی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        updateStatusText(check),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            val latest = check as? GithubUpdater.UpdateCheck.Available
            if (latest != null) {
                Button(onClick = { open(latest.latest.url) }, modifier = Modifier.fillMaxWidth()) {
                    Text("دریافت نسخه‌ی ${faNum(latest.latest.version)}", fontWeight = FontWeight.Bold)
                }
            } else if (check is GithubUpdater.UpdateCheck.Checking) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                TextButton(onClick = { state.checkUpdate(manual = true) }) {
                    Text(if (check is GithubUpdater.UpdateCheck.Failed) "تلاش دوباره" else "بررسی بروزرسانی")
                }
            }
        }
    }
}

private fun updateStatusText(check: GithubUpdater.UpdateCheck?): String = when (check) {
    null -> "بررسی کنید که آخرین نسخه را دارید یا نه"
    GithubUpdater.UpdateCheck.Checking -> "در حال بررسی…"
    is GithubUpdater.UpdateCheck.UpToDate -> "شما آخرین نسخه‌ی برنامه را دارید"
    is GithubUpdater.UpdateCheck.Available -> "نسخه‌ی ${faNum(check.latest.version)} منتشر شده است"
    GithubUpdater.UpdateCheck.Failed -> "بررسی ممکن نشد؛ اینترنت را بررسی کنید"
}

@Composable
private fun LinkRow(icon: @Composable () -> Unit, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
