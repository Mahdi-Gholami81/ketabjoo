package com.ketabjoo.app.data

import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** زنجیره‌ی فیلترها: مقدار انتخاب‌شده می‌ماند، مقدار نامعتبر به «همه» می‌افتد */
class FiltersTest {

    private val all = DropdownItem(ALL, "همه استان ها")
    private val tehran = DropdownItem("10002", "استان تهران")
    private val qom = DropdownItem("10031", "استان قم")
    private val provinces = listOf(all, tehran, qom)

    @Test
    fun pickId_keepsTheChosenValue_whenItExists() {
        // این همان باگ قدیمی است: استان که عوض می‌شد، مقدار به پیش‌فرض برمی‌گشت
        assertEquals("10002", pickId(provinces, "10002"))
        assertEquals("10031", pickId(provinces, "10031"))
    }

    @Test
    fun pickId_fallsBackToAll_whenTheValueIsNotInTheList() {
        // شهر تهرانی در فهرست شهرهای استان دیگری نیست → «همه»، نه شهر پیش‌فرض
        assertEquals(ALL, pickId(listOf(DropdownItem(ALL, "همه شهرها"), DropdownItem("11499", "جعفرآباد")), "11002"))
        assertEquals(ALL, pickId(provinces, null))
        assertEquals(ALL, pickId(provinces, ""))
    }

    @Test
    fun pickId_usesTheFirstItem_whenThereIsNoAll() {
        val fields = listOf(DropdownItem("b200_a", "عنوان"), DropdownItem("b700_a", " موضوع "))
        assertEquals("b200_a", pickId(fields, "zzz"))
    }

    @Test
    fun pickId_keepsAnEmptyListHarmless() {
        assertEquals("x", pickId(emptyList(), "x"))
        assertEquals(ALL, pickId(emptyList(), null))
    }

    @Test
    fun scopeLabel_namesThePlace_orTheWholeCountry() {
        val cities = listOf(DropdownItem(ALL, "همه شهرها"), DropdownItem("11002", "تهران"))
        assertEquals("همه‌ی کتابخانه‌های عمومی کشور", scopeLabel(Filters(), provinces, cities))
        assertEquals("استان تهران", scopeLabel(Filters(ostan = "10002"), provinces, cities))
        assertEquals("استان تهران، شهر تهران", scopeLabel(Filters(ostan = "10002", city = "11002"), provinces, cities))
        // لیست‌ها هنوز نیامده‌اند: برچسب نباید بی‌معنا شود
        assertEquals("کل کشور", scopeLabel(Filters(ostan = "10002", city = "11002"), emptyList(), emptyList()))
    }

    @Test
    fun customFilters_isFalseForDefaults_andIgnoresTheQuery() {
        assertFalse(hasCustomFilters(Filters()))
        assertFalse(hasCustomFilters(Filters(query = "بینوایان")))
        assertTrue(hasCustomFilters(Filters(ostan = "10002")))
        assertTrue(hasCustomFilters(Filters(match = "not like")))
    }

    @Test
    fun mergeRows_appendsOnlyNewRecords() {
        val a = BookRow(1, 1, "الف", "", "", "")
        val b = BookRow(2, 1, "ب", "", "", "")
        val c = BookRow(3, 1, "ج", "", "", "")

        assertEquals(listOf(a, b, c), mergeRows(listOf(a, b), listOf(b, c)))
        assertEquals(listOf(a), mergeRows(listOf(a), emptyList()))
    }

    @Test
    fun noMorePages_knowsWhenTheListIsComplete() {
        val rows = List(20) { BookRow(it.toLong(), 1, "", "", "", "") }
        // صفحه‌ای که هیچ ردیف تازه‌ای نداشت یعنی ته فهرستیم
        assertTrue(noMorePages(rows, added = 0, total = 1000))
        assertTrue(noMorePages(rows, added = 20, total = 18))
        assertFalse(noMorePages(rows, added = 20, total = 75))
    }

    @Test
    fun filters_roundTripThroughJson_withoutTheQuery() {
        val f = Filters(ostan = "10002", city = "11002", lang = "17", match = "not like", order = "Pyear_d", query = "کتاب")

        val back = filtersFromJson(f.toJson().toString())

        assertEquals(f.copy(query = ""), back)
    }

    @Test
    fun filtersJson_isTolerant() {
        assertNull(filtersFromJson(null))
        assertNull(filtersFromJson(""))
        assertNull(filtersFromJson("{not json"))
        // کلید گمده مقدار پیش‌فرض می‌دهد و رشته‌ی خالی هم به پیش‌فرض برمی‌گردد
        assertEquals(Filters(), filtersFromJson(JSONObject().toString()))
        assertEquals(Filters(), filtersFromJson("""{"ostan":"","city":null}"""))
    }
}
