package com.ketabjoo.app.ui

import com.ketabjoo.app.model.CopyInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** متن خلاصه‌ی نسخه‌های یک کتابخانه که زیر نامش در فهرست می‌آید */
class CopySummaryTest {

    private fun copy(kind: String) = CopyInfo("", "", "", "", "", "", "", "", false, "", kind)

    @Test
    fun summary_countsCopiesAndHighlightsBorrowableAndMissing() {
        val copies = listOf(copy("ok"), copy("ok"), copy("ref"), copy("gone"))

        assertEquals("۴ نسخه · ۲ قابل امانت · ۱ مفقود", copySummary(copies))
    }

    @Test
    fun summary_omitsZeroSections() {
        assertEquals("۳ نسخه", copySummary(List(3) { copy("ref") }))
        assertEquals("۲ نسخه · ۲ قابل امانت", copySummary(List(2) { copy("ok") }))
    }

    @Test
    fun summary_handlesEmptyList() {
        assertEquals("نسخه‌ای ثبت نشده", copySummary(emptyList()))
    }
}
