@file:OptIn(ExperimentalTextApi::class)

package com.ketabjoo.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.ketabjoo.app.R

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4FD8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEECFD),
    onPrimaryContainer = Color(0xFF2A1F8F),
    secondary = Color(0xFF14B8A6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9F3EC),
    onSecondaryContainer = Color(0xFF0B4A42),
    background = Color(0xFFF4F5FB),
    onBackground = Color(0xFF1D2233),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D2233),
    surfaceVariant = Color(0xFFE9EBF5),
    onSurfaceVariant = Color(0xFF5B6272),
    outlineVariant = Color(0xFFE4E7F0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8F83FF),
    onPrimary = Color(0xFF14122B),
    primaryContainer = Color(0xFF3B3480),
    onPrimaryContainer = Color(0xFFE4E0FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF0B221F),
    secondaryContainer = Color(0xFF134F47),
    onSecondaryContainer = Color(0xFFBDF2EA),
    background = Color(0xFF12141D),
    onBackground = Color(0xFFE9EBF3),
    surface = Color(0xFF1B1E2B),
    onSurface = Color(0xFFE9EBF3),
    surfaceVariant = Color(0xFF262A3D),
    onSurfaceVariant = Color(0xFF9AA1B4),
    outlineVariant = Color(0xFF2A2E3F)
)

/** فونت متغیر وزیرمتن: یک فایل برای همه‌ی وزن‌ها (پارسی روی همه‌ی گوشی‌ها یکدست دیده می‌شود) */
private val Vazirmatn = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black)
        .map { weight ->
            Font(
                resId = R.font.vazirmatn,
                weight = weight,
                variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
            )
        }
)

private val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Vazirmatn),
        displayMedium = base.displayMedium.copy(fontFamily = Vazirmatn),
        displaySmall = base.displaySmall.copy(fontFamily = Vazirmatn),
        headlineLarge = base.headlineLarge.copy(fontFamily = Vazirmatn),
        headlineMedium = base.headlineMedium.copy(fontFamily = Vazirmatn),
        headlineSmall = base.headlineSmall.copy(fontFamily = Vazirmatn),
        titleLarge = base.titleLarge.copy(fontFamily = Vazirmatn),
        titleMedium = base.titleMedium.copy(fontFamily = Vazirmatn),
        titleSmall = base.titleSmall.copy(fontFamily = Vazirmatn),
        bodyLarge = base.bodyLarge.copy(fontFamily = Vazirmatn),
        bodyMedium = base.bodyMedium.copy(fontFamily = Vazirmatn),
        bodySmall = base.bodySmall.copy(fontFamily = Vazirmatn),
        labelLarge = base.labelLarge.copy(fontFamily = Vazirmatn),
        labelMedium = base.labelMedium.copy(fontFamily = Vazirmatn),
        labelSmall = base.labelSmall.copy(fontFamily = Vazirmatn),
    )
}

/**
 * رنگ وضعیت نسخه‌ها — دقیقاً مثل راهنمای خودِ سامانه:
 * سبز = قابل امانت، صورتی = فاقد اجازه‌ی امانت، آبی = مفقود یا وجین‌شده.
 * برای حالت روشن و تاریک دو مجموعه هست تا نوشته‌ها روی زمینه‌ی تیره هم خوانا بمانند.
 */
@Immutable
data class CopyColors(
    val ok: Color, val onOk: Color, val okContainer: Color,
    val ref: Color, val onRef: Color, val refContainer: Color,
    val gone: Color, val onGone: Color, val goneContainer: Color,
) {
    /** [kind] یکی از «ok»، «ref» یا «gone» است */
    fun stripe(kind: String): Color = when (kind) {
        "ok" -> ok
        "gone" -> gone
        else -> ref
    }

    fun label(kind: String): Color = when (kind) {
        "ok" -> onOk
        "gone" -> onGone
        else -> onRef
    }

    fun container(kind: String): Color = when (kind) {
        "ok" -> okContainer
        "gone" -> goneContainer
        else -> refContainer
    }

    companion object {
        val Light = CopyColors(
            ok = Color(0xFF34C98E), onOk = Color(0xFF14803F), okContainer = Color(0xFFDBF5E5),
            ref = Color(0xFFF08AB5), onRef = Color(0xFFA13B62), refContainer = Color(0xFFFDE3EE),
            gone = Color(0xFF7FB8F0), onGone = Color(0xFF2B6AA3), goneContainer = Color(0xFFE0EDFA),
        )
        val Dark = CopyColors(
            ok = Color(0xFF34C98E), onOk = Color(0xFF6FD896), okContainer = Color(0xFF1C3226),
            ref = Color(0xFFF08AB5), onRef = Color(0xFFF294B8), refContainer = Color(0xFF3A2230),
            gone = Color(0xFF7FB8F0), onGone = Color(0xFF8EC2EE), goneContainer = Color(0xFF1D2C3D),
        )
    }
}

val LocalCopyColors = staticCompositionLocalOf { CopyColors.Light }

@Composable
fun KetabjooTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalCopyColors provides if (dark) CopyColors.Dark else CopyColors.Light) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            content = content
        )
    }
}

@Composable
fun copyColors(): CopyColors = LocalCopyColors.current
