package com.ketabjoo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ketabjoo.app.api.SamanplApi
import kotlinx.coroutines.CancellationException
import kotlin.math.abs

/** تبدیل ارقام لاتین به فارسی */
fun faNum(v: Any): String = v.toString().map { ch ->
    if (ch in '0'..'9') ('۰' + (ch - '0')) else ch
}.joinToString("")

private val MULTI_SPACE = Regex("\\s+")

fun cleanText(s: String?): String = (s ?: "").trim().replace(MULTI_SPACE, " ")

/** مثل runCatching، ولی لغو کوروتین را به‌جای خطا قورت نمی‌دهد */
inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}

private fun hslColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val hp = (((h % 360f) + 360f) % 360f) / 60f
    val x = c * (1f - abs(hp % 2f - 1f))
    var r = 0f; var g = 0f; var b = 0f
    when (hp.toInt()) {
        0 -> { r = c; g = x }
        1 -> { r = x; g = c }
        2 -> { g = c; b = x }
        3 -> { g = x; b = c }
        4 -> { r = x; b = c }
        else -> { r = c; b = x }
    }
    val m = l - c / 2f
    return Color(
        (r + m).coerceIn(0f, 1f),
        (g + m).coerceIn(0f, 1f),
        (b + m).coerceIn(0f, 1f)
    )
}

/**
 * جلد کتاب: اگر عکس واقعی موجود باشد (image.samanpl.ir) نمایش داده می‌شود؛
 * در غیر این صورت جلد گرافیکی با حرف اول عنوان.
 */
@Composable
fun CoverBox(
    title: String,
    recordNumber: Long,
    modifier: Modifier = Modifier,
    height: Dp = 122.dp
) {
    val url = SamanplApi.coverUrl(recordNumber)
    var failed by remember(recordNumber) { mutableStateOf(false) }
    val hue = remember(title) { abs(title.hashCode()) % 360 }
    val hue2 = (hue + 46) % 360

    Box(
        modifier
            .height(height)
            .background(
                brush = Brush.linearGradient(
                    listOf(hslColor(hue.toFloat(), 0.62f, 0.46f), hslColor(hue2.toFloat(), 0.58f, 0.30f))
                ),
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (url != null && !failed) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { _ -> failed = true }
            )
        } else {
            Text(
                text = if (title.isBlank()) "📖" else title.first().toString(),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 0.dp, end = 12.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
