package com.ketabjoo.app.data

import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import org.json.JSONObject
import java.text.Normalizer

/**
 * تشخیص مکان از اینترنت: تبدیل نام استانی که سرویس‌های تشخیص IP برمی‌گردانند به استانِ فهرست سامانه،
 * و قانون «خودکار / دستی». به اندروید وابسته نیست و در تست واحد پوشش داده می‌شود.
 */

/** منبع مکان جستجو: خودکار (در هر شروع از اینترنت تشخیص می‌یابد) یا دستی (کاربر خودش انتخاب کرده) */
enum class LocationMode { Auto, Manual }

/** مکان ذخیره‌شده: حالت و استانی که کاربر تأیید کرده است */
data class LocationState(
    val mode: LocationMode = LocationMode.Auto,
    /** شناسه‌ی استانی که کاربر با «همین است» تأیید کرده؛ تهی = هنوز تأیید نکرده */
    val confirmed: String? = null,
)

/** جایی که از روی IP به دست آمد: کد کشور دو حرفی، نام استان و نام شهر (معمولاً انگلیسی) */
data class IpPlace(val country: String?, val region: String?, val city: String?)

/** آن‌چه بعد از یک تشخیص باید اتفاق بیفتد */
sealed class LocationPlan {
    /** هیچ تغییری لازم نیست و کارت پرسش نشان داده نمی‌شود */
    object Keep : LocationPlan()

    /** استان [ostan] اعمال شود (شهر و کتابخانه «همه») و کارت پرسش بیاید */
    data class Apply(val ostan: String) : LocationPlan()

    /** استان همین می‌ماند ولی هنوز تأیید نشده: فقط کارت پرسش بیاید */
    object Ask : LocationPlan()
}

/*
 * نام‌های استانی که سرویس‌های تشخیص مکان برمی‌گردانند → نام همان استان به فارسی، بدون «استان»
 * و با املای فهرست سامانه. همه‌ی استان‌ها هستند؛ هیچ‌کدام بر دیگری مقدم نیست.
 */
private val provinceAliases: List<Pair<String, String>> = listOf(
    "east azerbaijan" to "آذربایجان شرقی", "east azarbaijan" to "آذربایجان شرقی",
    "eastern azerbaijan" to "آذربایجان شرقی", "azarbayjan e sharqi" to "آذربایجان شرقی",
    "azarbayjan sharqi" to "آذربایجان شرقی", "azerbaijan sharqi" to "آذربایجان شرقی",
    "west azerbaijan" to "آذربایجان غربی", "west azarbaijan" to "آذربایجان غربی",
    "western azerbaijan" to "آذربایجان غربی", "azarbayjan e gharbi" to "آذربایجان غربی",
    "azarbayjan gharbi" to "آذربایجان غربی", "azerbaijan gharbi" to "آذربایجان غربی",
    "ardabil" to "اردبیل", "ardebil" to "اردبیل",
    "isfahan" to "اصفهان", "esfahan" to "اصفهان", "sepahan" to "اصفهان", "isphahan" to "اصفهان",
    "alborz" to "البرز", "alburz" to "البرز",
    "ilam" to "ایلام", "eilam" to "ایلام",
    "bushehr" to "بوشهر", "booshehr" to "بوشهر", "bushire" to "بوشهر", "bouchehr" to "بوشهر",
    "tehran" to "تهران", "teheran" to "تهران",
    "chahar mahall and bakhtiari" to "چهارمحال و بختیاری", "chaharmahal and bakhtiari" to "چهارمحال و بختیاری",
    "chahar mahaal and bakhtiari" to "چهارمحال و بختیاری", "chaharmahal va bakhtiari" to "چهارمحال و بختیاری",
    "chahar mahall va bakhtiari" to "چهارمحال و بختیاری", "chahar mahal va bakhtiari" to "چهارمحال و بختیاری",
    "chahar mahal and bakhtiari" to "چهارمحال و بختیاری", "chaharmahal va bakhtiyari" to "چهارمحال و بختیاری",
    "chaharmahal and bakhtiyari" to "چهارمحال و بختیاری", "chaharmahal bakhtiari" to "چهارمحال و بختیاری",
    "chahar mahall bakhtiari" to "چهارمحال و بختیاری", "charmahal and bakhtiari" to "چهارمحال و بختیاری",
    "south khorasan" to "خراسان جنوبی", "southern khorasan" to "خراسان جنوبی",
    "khorasan e jonubi" to "خراسان جنوبی", "khorasan jonubi" to "خراسان جنوبی",
    "khorasan e janubi" to "خراسان جنوبی", "khorasan janubi" to "خراسان جنوبی",
    "razavi khorasan" to "خراسان رضوی", "khorasan e razavi" to "خراسان رضوی", "khorasan razavi" to "خراسان رضوی",
    "khorasan" to "خراسان رضوی", "khorassan" to "خراسان رضوی", "razavi khorassan" to "خراسان رضوی",
    "khorassan e razavi" to "خراسان رضوی",
    "north khorasan" to "خراسان شمالی", "northern khorasan" to "خراسان شمالی",
    "khorasan e shomali" to "خراسان شمالی", "khorasan shomali" to "خراسان شمالی",
    "khorasan e shamali" to "خراسان شمالی", "north khorassan" to "خراسان شمالی",
    "khorassan e shomali" to "خراسان شمالی",
    "khuzestan" to "خوزستان", "khoozestan" to "خوزستان", "khuzistan" to "خوزستان", "khozestan" to "خوزستان",
    "zanjan" to "زنجان", "zenjan" to "زنجان",
    "semnan" to "سمنان",
    "sistan and baluchestan" to "سیستان و بلوچستان", "sistan and baluchistan" to "سیستان و بلوچستان",
    "sistan va baluchestan" to "سیستان و بلوچستان", "sistan va baluchistan" to "سیستان و بلوچستان",
    "sistan baluchestan" to "سیستان و بلوچستان", "sistan and baloochestan" to "سیستان و بلوچستان",
    "fars" to "فارس", "pars" to "فارس",
    "qazvin" to "قزوین", "ghazvin" to "قزوین", "qazwin" to "قزوین", "ghazwin" to "قزوین", "kasvin" to "قزوین",
    "qom" to "قم", "ghom" to "قم", "qum" to "قم",
    "kurdistan" to "کردستان", "kordestan" to "کردستان", "kurdestan" to "کردستان",
    "kerman" to "کرمان", "kirman" to "کرمان",
    "kermanshah" to "کرمانشاه", "kermanshahan" to "کرمانشاه", "kermashan" to "کرمانشاه", "kirmanshah" to "کرمانشاه",
    "kohgiluyeh and boyer ahmad" to "کهگیلویه و بویراحمد", "kohgiluyeh and boyerahmad" to "کهگیلویه و بویراحمد",
    "kohgiluyeh va boyerahmad" to "کهگیلویه و بویراحمد", "kohgiluyeh va bowyer ahmad" to "کهگیلویه و بویراحمد",
    "kohgiluyeh and buyer ahmad" to "کهگیلویه و بویراحمد", "kohgiluyeh boyerahmad" to "کهگیلویه و بویراحمد",
    "kohgiluyeh and bouyer ahmad" to "کهگیلویه و بویراحمد",
    "golestan" to "گلستان",
    "gilan" to "گیلان", "guilan" to "گیلان",
    "lorestan" to "لرستان", "loristan" to "لرستان", "luristan" to "لرستان",
    "mazandaran" to "مازندران", "mazanderan" to "مازندران", "tabarestan" to "مازندران",
    "markazi" to "مرکزی", "central" to "مرکزی",
    "hormozgan" to "هرمزگان",
    "hamadan" to "همدان", "hamedan" to "همدان",
    "yazd" to "یزد",
)

private val MULTI_SPACE = Regex("\\s+")

/** املای انگلیسی یکسان‌سازی‌شده → نام فارسی */
private val aliasIndex: Map<String, String> = provinceAliases.associate { normalizePlace(it.first) to it.second }

/** نام فارسی یکسان‌سازی‌شده → نام فارسی (برای وقتی سرویس خودش نام فارسی می‌دهد) */
private val persianIndex: Map<String, String> =
    provinceAliases.map { it.second }.distinct().associate { normalizePlace(it) to it }

/**
 * یکسان‌سازی نام مکان برای تطبیق: حروف کوچک، بی‌نشانه (ā → a)، ی/ک عربی، بدون خط تیره و گیومه،
 * با فاصله‌های تکی. «province» و «ostan» و پیشوند «استان» هم حذف می‌شوند.
 */
fun normalizePlace(name: String): String {
    val plain = Normalizer.normalize(name, Normalizer.Form.NFD)
    val sb = StringBuilder(plain.length)
    for (ch in plain) {
        when {
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit   // نشانه‌های حرکت و اعراب
            ch == '\u064A' -> sb.append('ی')                                     // ي عربی
            ch == '\u0643' -> sb.append('ک')                                     // ك عربی
            ch == '\u0622' || ch == '\u0625' || ch == '\u0623' -> sb.append('ا') // آ أ إ
            ch == '&' -> sb.append(" and ")
            ch.isLetterOrDigit() -> sb.append(ch.lowercaseChar())
            else -> sb.append(' ')                                               // خط تیره، گیومه، نیم‌فاصله
        }
    }
    return sb.toString()
        .replace(MULTI_SPACE, " ")
        .trim()
        .removeSuffix(" province").removeSuffix(" ostan")
        .removePrefix("province of ").removePrefix("ostan e ").removePrefix("ostan ")
        .removePrefix("استان ")
        .trim()
}

/**
 * نام استانی که از اینترنت آمده (انگلیسی یا فارسی) را به نام فارسیِ فهرست سامانه برمی‌گرداند؛
 * null یعنی شهر/استان شناخته‌شده‌ای نبود.
 */
fun provinceByName(name: String?): String? {
    val key = name?.let(::normalizePlace) ?: return null
    if (key.isEmpty()) return null
    return aliasIndex[key] ?: persianIndex[key]
}

/** استان [province] (نام فارسی) را در فهرست استان‌های سامانه پیدا می‌کند؛ null یعنی چنین استانی در فهرست نیست */
fun findProvince(province: String, ostans: List<DropdownItem>): DropdownItem? {
    val key = normalizePlace(province)
    return ostans.firstOrNull { normalizePlace(it.name) == key }
}

/**
 * استانِ تشخیص‌داده‌شده از روی IP، به نام فارسیِ فهرست سامانه.
 * بیرون از ایران یا بدون نام شناخته‌شده → null (چیزی عوض نمی‌شود).
 */
fun provinceFromIp(place: IpPlace): String? =
    if (!place.country.isNullOrBlank() && place.country.trim().uppercase() != "IR") null
    else provinceByName(place.region) ?: provinceByName(place.city)

/** پاسخ ipwho.is: {"success":true,"country_code":"IR","region":"Qom Province","city":"Qom"} */
fun parseIpWho(raw: String): IpPlace? = try {
    val o = JSONObject(raw)
    if (!o.optBoolean("success", false)) null
    else IpPlace(o.optString("country_code"), o.optString("region"), o.optString("city"))
} catch (_: Exception) {
    null
}

/** پاسخ ip-api.com: {"status":"success","countryCode":"IR","regionName":"Qom Province","city":"Qom"} */
fun parseIpApi(raw: String): IpPlace? = try {
    val o = JSONObject(raw)
    if (o.optString("status") != "success") null
    else IpPlace(o.optString("countryCode"), o.optString("regionName"), o.optString("city"))
} catch (_: Exception) {
    null
}

/**
 * تصمیم پس از تشخیص [detected] (شناسه‌ی استان در فهرست سامانه، یا null = چیزی تشخیص داده نشد)
 * برای فیلترهای فعلی [current]:
 * - دستی: هیچ‌وقت خودکار عوض نمی‌شود.
 * - استان دیگری تشخیص داده شد (سفر): همان لحظه اعمال می‌شود و کارت پرسش می‌آید.
 * - همان استان است ولی کاربر هنوز تأیید نکرده: فقط کارت پرسش می‌آید.
 */
fun planLocation(state: LocationState, detected: String?, current: Filters): LocationPlan = when {
    state.mode == LocationMode.Manual -> LocationPlan.Keep
    detected == null -> LocationPlan.Keep
    current.ostan != detected -> LocationPlan.Apply(detected)
    state.confirmed != detected -> LocationPlan.Ask
    else -> LocationPlan.Keep
}

/** حالت آغازین برای کاربری که از نسخه‌ی قبلی آمده: اگر خودش مکان دیگری گذاشته بود، دستی است */
fun initialLocationState(saved: Filters?): LocationState =
    if (saved != null && !saved.wholeCountry) LocationState(LocationMode.Manual) else LocationState()

/** مکان ذخیره‌شده را می‌خواند؛ ذخیره‌نشده یا خراب → null */
fun locationFromJson(raw: String?): LocationState? {
    if (raw.isNullOrBlank()) return null
    return try {
        val o = JSONObject(raw)
        LocationState(
            mode = if (o.optString("mode") == "Manual") LocationMode.Manual else LocationMode.Auto,
            confirmed = o.optString("confirmed").takeIf { it.isNotBlank() && it != "null" }
        )
    } catch (_: Exception) {
        null
    }
}

fun LocationState.toJson(): JSONObject = JSONObject()
    .put("mode", mode.name)
    .put("confirmed", confirmed ?: JSONObject.NULL)
