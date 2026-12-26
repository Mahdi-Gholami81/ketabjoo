package com.ketabjoo.app.data

import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import org.json.JSONObject

/**
 * منطق خالص فیلترهای جستجو: انتخاب معتبر در لیست‌های کشویی، برچسب مکان و پیوند صفحات نتایج.
 * به اندروید وابسته نیست و در تست واحد پوشش داده می‌شود.
 */

/**
 * مقدار انتخاب‌شده را نگه می‌دارد اگر در لیست باشد؛ وگرنه «همه» و بعد اولین مورد لیست.
 * برای زنجیره‌ی استان → شهر → کتابخانه: وقتی استان عوض می‌شود شهری که دیگر در لیست نیست
 * به «همه‌ی شهرها» می‌افتد، نه به مقدار از پیش تعیین‌شده.
 */
fun pickId(items: List<DropdownItem>, preferred: String?): String = when {
    preferred != null && items.any { it.id == preferred } -> preferred
    items.any { it.id == ALL } -> ALL
    else -> items.firstOrNull()?.id ?: preferred ?: ALL
}

/** برچسب کوتاه دامنه‌ی جستجو: کل کشور، یک استان، یا یک شهر */
fun scopeLabel(f: Filters, ostans: List<DropdownItem>, cities: List<DropdownItem>): String {
    fun nameOf(id: String, items: List<DropdownItem>) = items.firstOrNull { it.id == id }?.name
    if (f.wholeCountry) return "همه‌ی کتابخانه‌های عمومی کشور"
    val ostan = nameOf(f.ostan, ostans)
    val city = nameOf(f.city, cities)
    return when {
        ostan == null -> "کل کشور"
        f.city == ALL || city == null -> ostan
        else -> "$ostan، شهر $city"
    }
}

/** برچسب کوتاه مکان برای چیپ کنار عنوان نتایج: «کل کشور» یا همان برچسب استان/شهر */
fun scopeChipLabel(f: Filters, ostans: List<DropdownItem>, cities: List<DropdownItem>): String =
    if (f.wholeCountry) "کل کشور" else scopeLabel(f, ostans, cities)

/** آیا کاربر فیلتری را از پیش‌فرض عوض کرده است؟ (نقطه‌ی روی دکمه‌ی فیلترها) */
fun hasCustomFilters(f: Filters): Boolean = f.copy(query = "") != Filters()

/**
 * صفحه‌ی بعد را به انتهای فهرست می‌چسباند. رکوردی که از قبل هست دوباره اضافه نمی‌شود:
 * با اسکرول بی‌پایان ممکن است بین دو درخواست، رکوردی در سامانه جابه‌جا شود.
 */
fun mergeRows(existing: List<BookRow>, next: List<BookRow>): List<BookRow> {
    val known = existing.mapTo(HashSet()) { it.recordNumber }
    return existing + next.filter { known.add(it.recordNumber) }
}

/**
 * آیا بعد از الصاق [next] به [existing] دیگر صفحه‌ای نمانده است؟
 * [total] شمار کل نتایجی است که سامانه گزارش کرده است.
 */
fun noMorePages(merged: List<BookRow>, added: Int, total: Int): Boolean =
    added == 0 || (total > 0 && merged.size >= total)

/** فیلترهای جستجو در JSON — فقط بخشی که کاربر انتخاب می‌کند، بدون عبارت جستجو */
fun Filters.toJson(): JSONObject = JSONObject()
    .put("orgType", orgType).put("ostan", ostan).put("city", city).put("lib", lib)
    .put("lang", lang).put("mat", mat).put("order", order).put("field", field).put("match", match)

/** مقدار رشته‌ای یک کلید؛ کلید گمشه، null، رشته‌ی خالی یا نوع دیگر مقدار پیش‌فرض می‌دهد */
private fun JSONObject.value(key: String, default: String): String =
    (opt(key) as? String)?.takeIf { it.isNotBlank() } ?: default

/** فیلترهای ذخیره‌شده را می‌خواند؛ کلید گمشده یا خراب مقدار پیش‌فرض می‌دهد */
fun filtersFromJson(raw: String?): Filters? {
    if (raw.isNullOrBlank()) return null
    return try {
        val o = JSONObject(raw)
        Filters(
            orgType = o.value("orgType", "10000"),
            ostan = o.value("ostan", ALL),
            city = o.value("city", ALL),
            lib = o.value("lib", ALL),
            lang = o.value("lang", ALL),
            mat = o.value("mat", ALL),
            order = o.value("order", "onvan_a"),
            field = o.value("field", "b200_a"),
            match = o.value("match", "like"),
        )
    } catch (_: Exception) {
        null
    }
}
