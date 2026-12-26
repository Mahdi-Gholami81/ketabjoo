package com.ketabjoo.app.model

/** شناسه‌ی «همه» در لیست‌های کشویی سامانه (همه‌ی استان‌ها، شهرها، کتابخانه‌ها، زبان‌ها و …) */
const val ALL = "10101010"

/** فیلترهای جستجو — پیش‌فرض: همه‌ی کتابخانه‌های عمومی کشور */
data class Filters(
    val orgType: String = "10000",   // نهاد کتابخانه‌های عمومی کشور
    val ostan: String = ALL,
    val city: String = ALL,
    val lib: String = ALL,
    val lang: String = ALL,
    val mat: String = ALL,
    val order: String = "onvan_a",   // عنوان — صعودی
    val field: String = "b200_a",    // عنوان
    val match: String = "like",      // شامل باشد
    val query: String = ""
) {
    /** دامنه‌ی جستجو کل کشور است، نه یک استان یا شهر */
    val wholeCountry: Boolean get() = ostan == ALL
}

data class BookRow(
    val recordNumber: Long,
    val materialId: Int,
    val title: String,
    val creators: String,
    val publisher: String,
    val translators: String
)

data class SearchResult(val total: Int, val rows: List<BookRow>)

/** کتاب نشان‌شده — همان ردیف نتیجه به‌اضافه‌ی زمان ذخیره؛ فهرست همیشه جدیدترین‌ها اول است */
data class Bookmark(val book: BookRow, val savedAt: Long)

data class LibraryRef(val orgId: String, val name: String)

/** مشخصات کامل کتاب: همه‌ی ردیف‌ها + چند چیپ کوتاه برای هدر */
data class BookDetails(val rows: List<Pair<String, String>>, val chips: List<String>)

/**
 * یک نسخه‌ی کتاب در یک کتابخانه. statusKind یکی از «ok» (قابل امانت)، «ref» (فاقد اجازه‌ی امانت)
 * و «gone» (مفقود یا وجین‌شده) است — همان رنگ‌بندی راهنمای خودِ سامانه.
 */
data class CopyInfo(
    val section: String,
    val shelf: String,
    val barcode: String,
    val regNo: String,
    val ctrlNo: String,
    val volume: String,
    val copyNo: String,
    val rade: String,
    val reservable: Boolean,
    val statusLabel: String,
    val statusKind: String
)

data class DropdownItem(val id: String, val name: String)

/**
 * نتیجه‌ی بررسی یک مکان (یک استان یا یک شهر) در جستجوی سراسری:
 * [libs] فهرست کتابخانه‌های دارای کتاب است و null یعنی درخواست آن مکان ناموفق بوده است.
 */
data class PlaceScan(val place: DropdownItem, val libs: List<LibraryRef>?) {
    val failed: Boolean get() = libs == null
    val count: Int get() = libs?.size ?: 0
}
