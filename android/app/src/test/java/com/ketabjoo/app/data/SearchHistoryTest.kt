package com.ketabjoo.app.data

import com.ketabjoo.app.model.Bookmark
import com.ketabjoo.app.model.BookRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** منطق تاریخچه‌ی جستجو. متن‌های فارسی با کدpoint نوشته شده‌اند تا ی/ي و ک/ك عربی با فارسی قاطی نشود. */
class SearchHistoryTest {

    @Test
    fun normalize_foldsArabicYehKafAlefVariantsAndDigits() {
        // «بينوایان» با ي عربی باید با «بینوایان» با ی فارسی یکی شود
        assertEquals(LES_MISERABLES_FA, normalizeQuery("$LES_MISERABLES_AR"))
        // ي ك آ ۱ ٢ → ی ک ا 1 2
        assertEquals("\u06CC\u06A9\u0627" + "12", normalizeQuery("\u064A\u0643\u0622\u06F1\u0662"))
        assertEquals("\u0627\u06CC\u062A", normalizeQuery("\u0623\u06CC\u062A"))   // أ → ا
        assertEquals("\u0627\u06CC\u062A", normalizeQuery("\u0625\u06CC\u062A"))   // إ → ا
    }

    @Test
    fun normalize_dropsInvisibleCharactersAndExtraSpaces_andLowercasesLatin() {
        assertEquals(MI_SHAVAD, normalizeQuery("$MI_SHAVAD_ZWNJ \u200F"))   // نیم‌فاصله و RLM
        assertEquals("harry potter", normalizeQuery("  Harry   POTTER\u2066 "))
    }

    @Test
    fun pushRecent_putsNewQueryFirst_andKeepsLimit() {
        val history = listOf(LES_MISERABLES_FA, HARRY_POTTER, KETAB)

        val next = pushRecent(history, SHAHZADEH, limit = 3)

        assertEquals(listOf(SHAHZADEH, LES_MISERABLES_FA, HARRY_POTTER), next)
    }

    @Test
    fun pushRecent_movesRepeatedQueryToTop_withoutDuplicating() {
        val history = listOf(LES_MISERABLES_FA, HARRY_POTTER)

        // هم‌ارزِ عربیِ همان جستجو (ي به‌جای ی)
        val next = pushRecent(history, " $LES_MISERABLES_AR ")

        assertEquals(listOf(LES_MISERABLES_AR, HARRY_POTTER), next)
    }

    @Test
    fun pushRecent_ignoresBlankInput() {
        assertEquals(listOf(KETAB), pushRecent(listOf(KETAB), "   "))
    }

    @Test
    fun suggest_withEmptyInput_returnsLatestQueries() {
        val history = (1..8).map { "$KETAB $it" }

        assertEquals(history.take(5), suggestQueries(history, "  "))
    }

    @Test
    fun showsRecentHistory_whenBoxIsEmpty_orStillHoldsTheLastSearch() {
        assertTrue(showsRecentHistory("", LES_MISERABLES_FA))
        assertTrue(showsRecentHistory("  ", ""))

        // درست بعد از جستجو همان متن در کادر مانده (حتی با ي عربی): لمس کادر تاریخچه را نشان می‌دهد
        assertTrue(showsRecentHistory(" $LES_MISERABLES_AR ", LES_MISERABLES_FA))

        // متن تازه‌ای تایپ شده، حتی اگر با جستجوی قبلی شروع شود → تطبیق‌ها
        assertFalse(showsRecentHistory("$LES_MISERABLES_FA $VIKTOR", LES_MISERABLES_FA))
        assertFalse(showsRecentHistory(HARRY_POTTER, ""))
    }

    @Test
    fun suggest_matchesTheStartOfAnyWord_withLetterVariants() {
        val history = listOf(
            "$LES_MISERABLES_FA $VIKTOR $HUGO",
            SHAHZADEH_KOOCHOOLOO,
            HARRY_POTTER,
        )

        assertEquals(listOf("$LES_MISERABLES_FA $VIKTOR $HUGO"), suggestQueries(history, HUGO))
        // «ويکتور» عربی با «ویکتور» فارسی تطبیق می‌کند
        assertEquals(
            listOf("$LES_MISERABLES_FA $VIKTOR $HUGO"),
            suggestQueries(history, "$VIKTOR_AR")
        )
        assertEquals(listOf(SHAHZADEH_KOOCHOOLOO), suggestQueries(history, SHAHZADEH))
        assertEquals(listOf(HARRY_POTTER), suggestQueries(history, "\u067E\u0627\u062A"))   // «پات»
    }

    @Test
    fun suggest_joinsWordsSoHalfSpacedVerbsMatchSpaceSeparatedTyping() {
        val history = listOf("$MI_SHAVAD \u0627\u0648", KETAB)   // «می شود او»

        assertEquals(listOf("$MI_SHAVAD \u0627\u0648"), suggestQueries(history, "\u0645\u06CC\u0634"))   // «میش»
    }

    @Test
    fun suggest_respectsLimit_andReturnsNothingOnNoMatch() {
        val history = (1..8).map { "$KETAB $it" }

        assertEquals(5, suggestQueries(history, KETAB, limit = 5).size)
        assertTrue(suggestQueries(history, HUGO).isEmpty())
    }

    @Test
    fun toggleBookmark_addsInFront_thenRemoves() {
        val now = 1_700_000_000_000L
        val first = Bookmark(BookRow(1, 1, "یک", "", "", ""), now)
        val secondBook = BookRow(2, 1, "دو", "", "", "")

        val added = toggleBookmark(listOf(first), secondBook, now + 1)

        assertEquals(2, added.size)
        assertEquals(2L, added.first().book.recordNumber)
        assertEquals(now + 1, added.first().savedAt)

        // ردیفی با همان شماره‌ی سند (حتی با متن متفاوت) حذف می‌شود
        val removed = toggleBookmark(added, secondBook.copy(title = "عنوان عوض‌شده"), now + 2)

        assertEquals(listOf(first), removed)
    }

    private companion object {
        const val LES_MISERABLES_FA = "\u0628\u06CC\u0646\u0648\u0627\u06CC\u0627\u0646"   // بینوایان
        const val LES_MISERABLES_AR = "\u0628\u064A\u0646\u0648\u0627\u064A\u0627\u0646"   // بينوایان (عربی)
        const val VIKTOR = "\u0648\u06CC\u06A9\u062A\u0648\u0631"                        // ویکتور
        const val VIKTOR_AR = "\u0648\u064A\u0643\u062A\u0648\u0631"                     // ويکتور (عربی)
        const val HUGO = "\u0647\u0648\u06AF\u0648"                                        // هوگو
        const val HARRY_POTTER = "\u0647\u0631\u06CC \u067E\u0627\u062A\u0631"            // هری پاتر
        const val KETAB = "\u06A9\u062A\u0627\u0628"                                       // کتاب
        const val SHAHZADEH = "\u0634\u0627\u0632\u062F\u0647"                            // شازده
        const val SHAHZADEH_KOOCHOOLOO = "$SHAHZADEH \u06A9\u0648\u0686\u0648\u0644\u0648" // شازده کوچولو
        const val MI_SHAVAD_ZWNJ = "\u0645\u06CC\u200C\u0634\u0648\u062F"                // می‌شود
        const val MI_SHAVAD = "\u0645\u06CC\u0634\u0648\u062F"                            // میشود
    }
}
