package com.ketabjoo.app.data

import com.ketabjoo.app.model.Bookmark
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.Filters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ماندگاری نشان‌شده‌ها و تاریخچه — با JSON واقعی روی JVM */
class LocalStoreTest {

    private class MemoryKV : KeyValueStore {
        val map = HashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun set(key: String, value: String?) {
            if (value == null) map.remove(key) else map[key] = value
        }
    }

    private val kv = MemoryKV()
    private val store = LocalStore(kv)

    @Test
    fun bookmarks_roundTripKeepsOrderAndEveryField() {
        val older = Bookmark(BookRow(3018923L, 1, "بینوایان", "ویکتور هوگو", "تهران: امیرکبیر, 1349", "مستعان حسینقلی"), 1_000L)
        val newer = Bookmark(BookRow(7L, 3, "دیگر", "", "", ""), 2_000L)

        store.saveBookmarks(listOf(newer, older))
        val fresh = LocalStore(kv).loadBookmarks()

        assertEquals(listOf(newer, older), fresh)
    }

    @Test
    fun bookmarks_skipsBrokenEntriesInsteadOfLosingTheWholeList() {
        // ردیف دوم شیء نیست و سوم شماره‌ی سند ندارد؛ اول و چهارم سالم‌اند
        kv.set("bookmarks_v1", """[{"rec":5,"title":"اول"},"خراب",{"rec":0},{"rec":8,"mat":2,"title":"چهارم","at":9}]""")

        val loaded = store.loadBookmarks()

        assertEquals(listOf(5L, 8L), loaded.map { it.book.recordNumber })
        assertEquals(2, loaded[1].book.materialId)
        assertEquals(9L, loaded[1].savedAt)
        assertEquals("", loaded[1].book.creators)
    }

    @Test
    fun bookmarks_garbageOrMissingDataGivesEmptyList() {
        assertTrue(store.loadBookmarks().isEmpty())

        kv.set("bookmarks_v1", "{not json")

        assertTrue(store.loadBookmarks().isEmpty())
    }

    @Test
    fun recent_roundTrip_newestFirst() {
        val history = listOf("بینوایان", "شازده کوچولو", "harry potter")

        store.saveRecentSearches(history)

        assertEquals(history, LocalStore(kv).loadRecentSearches())
    }

    @Test
    fun recent_skipsNonStringAndBlankEntries() {
        kv.set("recent_searches_v1", """["  بینوایان ", "", 5, "کتاب"]""")

        assertEquals(listOf("بینوایان", "کتاب"), store.loadRecentSearches())
    }

    @Test
    fun location_isNotStoredUntilSomethingIsDecided_andRoundTripsAfterThat() {
        assertTrue(store.loadLocation() == null)

        store.saveLocation(LocationState(LocationMode.Manual))
        store.saveFilters(Filters(ostan = "10031"))

        assertEquals(LocationState(LocationMode.Manual), LocalStore(kv).loadLocation())
        assertEquals(Filters(ostan = "10031"), LocalStore(kv).loadFilters())
    }

    @Test
    fun filters_roundTrip() {
        store.saveFilters(Filters(ostan = "10031", city = "11284", order = "author_d"))

        assertEquals(Filters(ostan = "10031", city = "11284", order = "author_d"), LocalStore(kv).loadFilters())
    }
}
