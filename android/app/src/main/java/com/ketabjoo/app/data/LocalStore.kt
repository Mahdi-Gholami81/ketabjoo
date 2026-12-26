package com.ketabjoo.app.data

import android.content.Context
import com.ketabjoo.app.model.Bookmark
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.Filters
import org.json.JSONArray
import org.json.JSONObject

/**
 * ذخیره‌سازی محلی اپ (JSON داخل SharedPreferences): کتاب‌های نشان‌شده، جستجوهای اخیر، فیلترهای جستجو
 * و حالت مکان (خودکار یا دستی).
 * بخش منطق (توابع سطح فایل) به اندروید وابسته نیست و در تست واحد پوشش داده می‌شود.
 */

/** ذخیره‌سازی کلید/مقدار — در اپ SharedPreferences و در تست نسخه‌ی درون‌حافظه‌ای */
interface KeyValueStore {
    fun get(key: String): String?
    fun set(key: String, value: String?)
}

private class PrefsKeyValueStore(context: Context) : KeyValueStore {
    private val prefs = context.getSharedPreferences("ketabjoo", Context.MODE_PRIVATE)

    override fun get(key: String): String? = prefs.getString(key, null)
    override fun set(key: String, value: String?) = prefs.edit().putString(key, value).apply()
}

private val MULTI_SPACE = Regex("\\s+")

/**
 * یکسان‌سازی عبارت برای تطبیق: ی/ي و ک/ك عربی، انواع «ا»، ارقام فارسی/عربی،
 * نیم‌فاصله و نویسه‌های نامرئی، و فاصله‌های اضافی.
 */
fun normalizeQuery(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        when {
            ch == '\u064A' -> sb.append('ی')                       // ي عربی
            ch == '\u0643' -> sb.append('ک')                       // ك عربی
            ch == '\u0622' || ch == '\u0623' || ch == '\u0625' -> sb.append('ا')   // آ أ إ
            ch in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))          // ۰–۹
            ch in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))          // ٠–٩
            ch == '\u200C' || ch in '\u200D'..'\u200F' -> Unit                     // نیم‌فاصله و نویسه‌های جهت
            ch in '\u202A'..'\u202E' || ch in '\u2066'..'\u2069' -> Unit          // نویسه‌های چیدمان
            ch.isWhitespace() -> sb.append(' ')
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString().replace(MULTI_SPACE, " ").trim()
}

/** جستجوی جدید را به بالای تاریخچه می‌برد (تکراری جابه‌جا می‌شود، نه کپی) و سقف را نگه می‌دارد */
fun pushRecent(history: List<String>, query: String, limit: Int = 20): List<String> {
    val q = query.trim().replace(MULTI_SPACE, " ")
    if (q.isEmpty()) return history
    val key = normalizeQuery(q)
    return (listOf(q) + history.filterNot { normalizeQuery(it) == key }).take(limit)
}

/**
 * پیشنهادها از بین جستجوهای قبلی: جستجوهایی که دست‌کم یکی از کلماتشان با یکی از کلمات ورودی شروع می‌شود.
 * کلمه‌ی اول بدون فاصله هم سنجیده می‌شود تا «میش» با «می شود» تطبیق کند.
 */
fun suggestQueries(history: List<String>, input: String, limit: Int = 5): List<String> {
    val q = normalizeQuery(input)
    if (q.isEmpty()) return history.take(limit)
    val terms = q.split(' ').filter { it.isNotEmpty() }
    return history.filter { item ->
        val words = normalizeQuery(item).split(' ')
        terms.any { term -> words.any { it.startsWith(term) } || words.joinToString("").startsWith(term) }
    }.take(limit)
}

/**
 * آیا تاریخچه‌ی کامل نشان داده شود یا تطبیق‌ها؟ کادر که خالی است تاریخچه می‌آید؛ درست بعد از جستجو هم
 * همان متنی در کادر مانده که جستجو شده و لمس کادر باید کل تاریخچه را نشان بدهد، نه همان یک مورد.
 */
fun showsRecentHistory(input: String, lastQuery: String): Boolean {
    val q = input.trim()
    if (q.isEmpty()) return true
    return lastQuery.isNotBlank() && normalizeQuery(q) == normalizeQuery(lastQuery)
}

/** نشان یک کتاب را روشن/خاموش می‌کند؛ کتاب تازه‌نشان‌شده به اول فهرست می‌رود */
fun toggleBookmark(list: List<Bookmark>, book: BookRow, now: Long): List<Bookmark> =
    if (list.any { it.book.recordNumber == book.recordNumber }) {
        list.filterNot { it.book.recordNumber == book.recordNumber }
    } else {
        listOf(Bookmark(book, now)) + list
    }

class LocalStore(private val kv: KeyValueStore) {

    /** فهرست جدیدترین‌ها اول؛ ردیف‌های خراب نادیده گرفته می‌شوند تا کل فهرست از بین نرود */
    fun loadBookmarks(): List<Bookmark> {
        val raw = kv.get(KEY_BOOKMARKS) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { arr.getJSONObject(i).toBookmark() }.getOrNull()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBookmarks(items: List<Bookmark>) {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(
                JSONObject()
                    .put("rec", b.book.recordNumber)
                    .put("mat", b.book.materialId)
                    .put("title", b.book.title)
                    .put("creators", b.book.creators)
                    .put("publisher", b.book.publisher)
                    .put("translators", b.book.translators)
                    .put("at", b.savedAt)
            )
        }
        kv.set(KEY_BOOKMARKS, arr.toString())
    }

    /** جدیدترین جستجو اول */
    fun loadRecentSearches(): List<String> {
        val raw = kv.get(KEY_RECENT) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                (arr.opt(i) as? String)?.trim()?.takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecentSearches(items: List<String>) {
        kv.set(KEY_RECENT, JSONArray(items).toString())
    }

    /** آخرین فیلترهایی که کاربر اعمال کرده (مکان جستجو برای دفعات بعد هم می‌ماند)؛ تهی = هنوز ذخیره نشده */
    fun loadFilters(): Filters? = filtersFromJson(kv.get(KEY_FILTERS))

    fun saveFilters(filters: Filters) {
        kv.set(KEY_FILTERS, filters.toJson().toString())
    }

    /** حالت مکان (خودکار/دستی) و استانِ تأییدشده؛ تهی = هنوز ذخیره نشده */
    fun loadLocation(): LocationState? = locationFromJson(kv.get(KEY_LOCATION))

    fun saveLocation(location: LocationState) {
        kv.set(KEY_LOCATION, location.toJson().toString())
    }

    private fun JSONObject.toBookmark(): Bookmark? {
        val rec = optLong("rec", 0)
        if (rec <= 0) return null
        return Bookmark(
            book = BookRow(
                recordNumber = rec,
                materialId = optInt("mat", 0),
                title = optString("title"),
                creators = optString("creators"),
                publisher = optString("publisher"),
                translators = optString("translators")
            ),
            savedAt = optLong("at", 0)
        )
    }

    companion object {
        /* کلیدها نسخه‌دارند تا در صورت تغییر ساختار، داده‌ی قدیمی بی‌سروصدا نادیده گرفته شود */
        private const val KEY_BOOKMARKS = "bookmarks_v1"
        private const val KEY_RECENT = "recent_searches_v1"
        private const val KEY_FILTERS = "filters_v1"
        private const val KEY_LOCATION = "location_v1"

        fun of(context: Context): LocalStore = LocalStore(PrefsKeyValueStore(context))
    }
}
