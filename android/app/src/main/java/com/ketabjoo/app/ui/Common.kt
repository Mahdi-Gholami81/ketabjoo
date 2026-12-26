package com.ketabjoo.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import android.content.Intent
import android.net.Uri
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
    return Color(        (r + m).coerceIn(0f, 1f),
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
    // رنگ جلد از عنوان کتاب می‌آید؛ hashCode می‌تواند منفی باشد
    val hue = remember(title) { ((title.hashCode() % 360) + 360) % 360 }
    val brush = remember(hue) {
        Brush.linearGradient(
            listOf(hslColor(hue.toFloat(), 0.62f, 0.46f), hslColor(((hue + 46) % 360).toFloat(), 0.58f, 0.30f))
        )
    }
    val letter = remember(title) {
        if (title.isEmpty()) "" else String(Character.toChars(title.codePointAt(0)))
    }

    Box(
        modifier
            .height(height)
            .background(brush, shape = RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (url != null && !failed) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { failed = true }
            )
        } else if (letter.isEmpty()) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
        } else {
            Text(
                text = letter,
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

/** آیکون داخل یک دایره‌ی رنگی — برای حالت‌های خالی/خطا (ایموجی روی هر گوشی شکل دیگری دارد) */
@Composable
fun IconBadge(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier
            .background(container, CircleShape)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector, contentDescription = null, tint = tint, modifier = Modifier.size(34.dp))
    }
}

/** جای‌نگه‌دار براق (اسکلتون) هنگام بارگذاری؛ اندازه را modifier مشخص می‌کند */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(8.dp)) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "shimmer"
    )
    val w = size.width.toFloat().coerceAtLeast(1f)
    val h = size.height.toFloat().coerceAtLeast(1f)
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    Box(
        modifier
            .onSizeChanged { size = it }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(w * (2f * progress - 1f), 0f),
                    end = Offset(w * 2f * progress, h),
                )
            )
    )
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

/* ---------- هدری که با اسکرول جمع می‌شود ---------- */

/** حرکتی کمتر از این نادیده گرفته می‌شود تا لرزش انگشت هدر را ولم نکند */
private const val SCROLL_SLOP = 6f

/**
 * هدر صفحه با اسکرول به پایین جمع می‌شود و با اسکرول به بالا (یا رسیدن به ابتدای فهرست) برمی‌گردد،
 * تا کادر جستجو جلوی دیدن کتاب‌ها را نگیرد. [connection] را با `Modifier.nestedScroll` به همان چیزی بدهید
 * که اسکرول می‌شود. در انتهای فهرست هدر جمع نمی‌شود: چیزی برای دیدن نیست که زیرش پنهان بماند.
 */
class HideOnScrollState internal constructor(private val listState: LazyListState) {
    var hidden by mutableStateOf(false)
        private set

    fun show() { hidden = false }

    internal val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            when {
                dy < -SCROLL_SLOP && listState.canScrollForward -> hidden = true
                dy > SCROLL_SLOP -> hidden = false
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberHideOnScroll(listState: LazyListState): HideOnScrollState {
    val holder = remember(listState) { HideOnScrollState(listState) }
    // ابتدای فهرست: هدر همیشه پیدا باشد، حتی اگر کاربر با پرتاب به آنجا رسیده باشد
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
            .collect { atTop -> if (atTop) holder.show() }
    }
    return holder
}

/** باز کردن یک نشانی در مرورگر */
fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
