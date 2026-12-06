package com.ketabjoo.app.model

/** فیلترهای جستجو — پیش‌فرض‌ها: کتابخانه‌های عمومی شهر قم */
data class Filters(
    val orgType: String = "10000",
    val ostan: String = "10031",
    val city: String = "11284",
    val lib: String = "10101010",
    val lang: String = "10101010",
    val mat: String = "10101010",
    val order: String = "onvan_a",
    val field: String = "b200_a",
    val match: String = "like",
    val query: String = ""
)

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
