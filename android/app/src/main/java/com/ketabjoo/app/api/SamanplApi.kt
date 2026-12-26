package com.ketabjoo.app.api

import android.util.Log
import com.ketabjoo.app.model.BookDetails
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.CopyInfo
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.LibraryRef
import com.ketabjoo.app.model.PlaceScan
import com.ketabjoo.app.model.SearchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * لایه‌ی دسترسی به سامانه‌ی samanpl.ir — دقیقاً همان جریانی که در README مستند شده:
 * 1) POST /ProfessionalSearch/Index           (ثبت مشخصات جستجو + کوکی نشست)
 * 2) POST /ProfessionalSearch/ProSearchGrid   (نتایج صفحه‌بندی‌شده)
 * 3) POST /LSearch/LSearch/Libs_Show/         (کتابخانه‌های نگهدارنده)
 * 4) POST /LSearch/LSearch/GetSectionsLib/    (نسخه‌های هر کتابخانه)
 * 5) POST /Search/FSearch/GetBookDetailsN/    (مشخصات کامل)
 *
 * همه‌ی تابع‌ها suspend هستند: با لغو کوروتین، درخواست HTTP هم قطع می‌شود.
 * مشخصات کتاب، لیست کتابخانه‌ها، نسخه‌ها و لیست‌های کشویی در حافظه کش می‌شوند و
 * درخواست‌های هم‌زمان برای یک کلید به یک درخواست تبدیل می‌شوند.
 */
object SamanplApi {

    private const val TAG = "Ketabjoo"
    private const val BASE = "https://www.samanpl.ir"
    private const val IMG = "https://image.samanpl.ir"

    /** داده‌هایی که ممکن است عوض شوند (موجودیت و وضعیت نسخه‌ها) این مدت در حافظه می‌مانند */
    private const val VOLATILE_TTL_MS = 3 * 60_000L

    private val cookieJar = object : CookieJar {
        private val store = LinkedHashMap<String, Cookie>()
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(store) { for (c in cookies) store[c.name] = c }
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(store) { store.values.toList() }
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                    )
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Accept", "application/json, text/javascript, */*; q=0.01")
                    .header("Referer", "$BASE/search/professionalsearch/Index")
                    .build()
            )
        }
        .build()

    private val emptyBody = "{}".toRequestBody(null)

    // ---------- کش و درخواست‌های مشترک ----------

    private class Entry(val value: Any, val at: Long)

    private val cache = HashMap<String, Entry>()
    private val inFlight = ConcurrentHashMap<String, Deferred<Any>>()

    /** درخواست‌های مشترک به چرخه‌ی عمر صدا‌زننده وابسته نیستند؛ خطا به کسی که منتظرش است می‌رسد */
    private val sharedScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO +
            CoroutineExceptionHandler { _, e -> Log.d(TAG, "shared request failed", e) }
    )

    /**
     * نتیجه را در حافظه نگه می‌دارد و درخواست‌های هم‌زمان برای یک کلید را یکی می‌کند.
     * [ttl] برحسب میلی‌ثانیه است؛ null یعنی تا پایان نشست معتبر.
     */
    private suspend fun <T : Any> memo(key: String, ttl: Long?, fetch: suspend () -> T): T {
        synchronized(cache) {
            cache[key]?.let {
                if (ttl == null || System.currentTimeMillis() - it.at < ttl) {
                    @Suppress("UNCHECKED_CAST")
                    return it.value as T
                }
            }
        }
        val deferred = inFlight.computeIfAbsent(key) {
            sharedScope.async {
                val value = fetch()
                synchronized(cache) { cache[key] = Entry(value, System.currentTimeMillis()) }
                value
            }
        }
        deferred.invokeOnCompletion { inFlight.remove(key, deferred) }
        @Suppress("UNCHECKED_CAST")
        return deferred.await() as T
    }

    /** OkHttp را کانسل‌پذیر می‌کند: اگر کوروتین لغو شود، درخواست هم قطع می‌شود */
    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response)
            }
        })
        cont.invokeOnCancellation { cancel() }
    }

    private suspend fun Response.bodyText(): String = withContext(Dispatchers.IO) {
        use { (body?.string() ?: "").trim().removePrefix("\uFEFF") }
    }

    private suspend fun postText(url: String, body: RequestBody): String {
        val resp = client.newCall(Request.Builder().url(url).post(body).build()).await()
        try {
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.bodyText()
        } catch (e: CancellationException) {
            resp.close()
            throw e
        }
    }

    private suspend fun getText(url: String): String {
        val resp = client.newCall(Request.Builder().url(url).get().build()).await()
        try {
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.bodyText()
        } catch (e: CancellationException) {
            resp.close()
            throw e
        }
    }

    /** پاسخ غیر از JSON (مثل صفحه‌ی خطای سامانه) با پیام روشن گزارش می‌شود */
    private inline fun <T> parse(block: () -> T): T = try {
        block()
    } catch (e: JSONException) {
        throw IOException("پاسخ نامعتبر از سامانه", e)
    }

    private suspend fun jsonArray(text: String): JSONArray = withContext(Dispatchers.IO) {
        if (text.isEmpty()) JSONArray() else parse { JSONArray(text) }
    }

    // ---------- بدنه‌ی فرم جستجو ----------

    private fun criteriaBody(f: Filters): FormBody {
        val b = FormBody.Builder()
        b.add("OrgIDType", f.orgType)
        b.add("OrgIdOstan", f.ostan)
        b.add("OrgIdShahr", f.city)
        b.add("OrgId", f.lib)
        b.add("Language", f.lang)
        b.add("MaterialNew", f.mat)
        b.add("Order", f.order)
        b.add("popen1", " "); b.add("Field1", f.field); b.add("types1", f.match)
        b.add("QS1", f.query); b.add("pclose1", " "); b.add("andor1", "and")
        for (i in 2..10) {
            b.add("popen$i", " "); b.add("Field$i", "b200_a"); b.add("types$i", "like")
            b.add("QS$i", ""); b.add("pclose$i", " "); b.add("andor$i", "and")
        }
        b.add("noCon", ""); b.add("hRecordNumber", ""); b.add("hNoskheId", "")
        b.add("hOrgId", ""); b.add("hUserType", ""); b.add("linkNoskheha", "")
        return b.build()
    }

    private fun gridBody(start: Int, length: Int): FormBody {
        val b = FormBody.Builder()
        b.add("draw", "1")
        val cols = listOf(
            "MaterialID" to false, "RowNumber" to true, "RecordNumber" to true,
            "Titles" to true, "Creators" to true, "publishercname" to true,
            "buttontitle" to false, "buttonlist" to false
        )
        cols.forEachIndexed { i, (name, orderable) ->
            b.add("columns[$i][data]", name)
            b.add("columns[$i][name]", "")
            b.add("columns[$i][searchable]", "true")
            b.add("columns[$i][orderable]", if (orderable) "true" else "false")
            b.add("columns[$i][search][value]", "")
            b.add("columns[$i][search][regex]", "false")
        }
        b.add("order[0][column]", "0")
        b.add("order[0][dir]", "asc")
        b.add("start", start.toString())
        b.add("length", length.toString())
        b.add("search[value]", "")
        b.add("search[regex]", "false")
        return b.build()
    }

    // ---------- تجزیه‌ی پاسخ‌ها (خالص و بدون شبکه؛ در تست واحد پوشش داده می‌شود) ----------

    private val MULTI_SPACE = Regex("\\s+")

    /** JSONObject.optString برای مقدار null متن «null» برمی‌گرداند؛ این تابع JSON null را خالی می‌گیرد */
    private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

    /**
     * ردیف‌های شبکه‌ی نتایج. وقتی چیزی پیدا نمی‌شود، سامانه به‌جای آرایه‌ی خالی
     * یک ردیف نشانه با onvanAsli=NoData برمی‌گرداند.
     */
    internal fun gridRows(data: JSONArray): List<BookRow> {
        if (data.length() == 1 && data.getJSONObject(0).optString("onvanAsli") == "NoData") return emptyList()
        val rows = ArrayList<BookRow>(data.length())
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            rows.add(
                BookRow(
                    recordNumber = o.optLong("RecordNumber", 0),
                    materialId = o.optInt("MaterialID", 0),
                    title = o.text("Titles").trim(),
                    creators = o.text("Creators").trim().removePrefix("اثر ").trim(),
                    publisher = o.text("publishercname").trim(),
                    translators = o.text("translators").trim()
                )
            )
        }
        return rows
    }

    /** رنگ وضعیت دقیقاً مثل راهنمای خود سامانه: ok = سبز (قابل امانت)، ref = صورتی، gone = آبی (مفقود یا وجین‌شده) */
    private val GONE_COPY_CODES = setOf(2, 8, 19, 20, 21, 22, 23)

    internal fun copyOf(o: JSONObject): CopyInfo {
        val (label, kind) = when {
            o.optInt("VaziatNoskhe", -1) in GONE_COPY_CODES -> "مفقود یا وجین‌شده" to "gone"
            o.optBoolean("EjazeAmanat", false) -> "موجود و امانت‌پذیر" to "ok"
            else -> "فاقد اجازه‌ی امانت" to "ref"
        }
        val rade = listOfNotNull(
            o.text("RadeAsliD").trim().ifEmpty { null },
            o.text("RadeFareiD").trim().ifEmpty { null }
        ).joinToString("/")
        return CopyInfo(
            section = o.text("SectionName"),
            shelf = o.text("ShelfNumber"),
            barcode = o.text("Barcode"),
            regNo = o.text("ShomareSabt"),
            ctrlNo = o.text("ShomareKaterD"),
            volume = o.text("ShomareJeldNoskhe"),
            copyNo = o.text("ShomareNoskhe"),
            rade = rade,
            reservable = o.optBoolean("EjazeReserv", false),
            statusLabel = label,
            statusKind = kind
        )
    }

    /** چند چیپ کوتاه برای هدر جزئیات: نوع ماده، ناشر، سال نشر و اولین شابک */
    internal fun detailsChips(o: JSONObject): List<String> {
        val chips = mutableListOf<String>()
        listOf("matName", "Nasher", "saleNashr").forEach { key ->
            o.text(key).trim().takeIf { it.isNotEmpty() }?.let(chips::add)
        }
        o.text("shabak").trim().split('،', ',').firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            chips.add("شابک $it")
        }
        return chips
    }

    internal fun detailsRows(o: JSONObject): List<Pair<String, String>> {
        fun clean(s: String) = s.trim().replace(MULTI_SPACE, " ")
        val rows = mutableListOf<Pair<String, String>>()
        fun put(label: String, v: String) {
            val t = clean(v)
            if (t.isNotEmpty()) rows.add(label to t)
        }
        put("پدیدآور", clean(o.text("Creators")).ifEmpty { o.text("Creator") })
        put("مترجم", o.text("Translator"))
        put("سردبیر", o.text("sardabir"))
        put(
            "مشخصات نشر",
            listOf(clean(o.text("MahalNashr")), clean(o.text("Nasher")), clean(o.text("saleNashr")))
                .filter { it.isNotEmpty() }.joinToString(": ")
        )
        put("مشخصات ظاهری", o.text("TedadSafhe"))
        put("موضوع", o.text("mozoe"))
        put("رده‌بندی کنگره", o.text("RadeAsliD"))
        put("شابک", o.text("shabak"))
        put("زبان", o.text("langName"))
        put("نوع ماده", o.text("matName"))
        put("عنوان اصلی لاتین", o.text("TitleE"))
        put("یادداشت", o.text("Yaddasht"))
        put("چکیده", o.text("Chekide"))
        put("مواد همراه", o.text("MavadHamrah"))
        return rows
    }

    // ---------- عملیات اصلی ----------

    /** نشست سامانه با یک درخواست هم‌زمان زیاد کند می‌شود؛ نسخه‌ها حداکثر ۳تا ۳تا پرسیده می‌شوند */
    private val copiesGate = Semaphore(3)

    suspend fun search(f: Filters, page: Int, pageSize: Int): SearchResult {
        // ۱) ثبت مشخصات جستجو (در نشست سامانه می‌ماند؛ بدنه‌ی پاسخ خالی است)
        postText("$BASE/ProfessionalSearch/Index", criteriaBody(f))

        // ۲) خواندن صفحه‌ی نتایج
        val start = (page - 1) * pageSize
        suspend fun fetch(): SearchResult {
            val text = postText("$BASE/ProfessionalSearch/ProSearchGrid", gridBody(start, pageSize))
            if (text.isEmpty()) return SearchResult(0, emptyList())
            return withContext(Dispatchers.IO) {
                val obj = parse { JSONObject(text) }
                val rows = gridRows(obj.optJSONArray("data") ?: JSONArray())
                SearchResult(obj.optInt("recordsFiltered", rows.size), rows)
            }
        }
        var result = fetch()
        // نشست سامانه گاهی با یک تأخیر کوتاه جا می‌افتد
        if (result.total == 0 && page == 1) {
            delay(900)
            result = fetch()
        }
        return result
    }

    suspend fun librariesOf(recordNumber: Long, ostan: String, city: String): List<LibraryRef> =
        memo("libs:$recordNumber:$ostan:$city", VOLATILE_TTL_MS) {
            val url = "$BASE/LSearch/LSearch/Libs_Show/?recordnumber=$recordNumber" +
                    "&OrgIdOstan=$ostan&OrgIdShahr=$city"
            val arr = jsonArray(postText(url, emptyBody))
            val out = ArrayList<LibraryRef>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.text("BarcodeLetter") == "-1") continue
                out.add(LibraryRef(o.text("OrgId"), o.text("OrgName")))
            }
            out
        }

    /** نشست سامانه با درخواست‌های هم‌زمان زیاد کند می‌شود؛ جستجوی سراسری هم حداکثر ۳تا ۳تا می‌پرسد */
    private const val SCAN_CONCURRENCY = 3

    /**
     * کتاب را در هر یک از [places] بررسی می‌کند، حداکثر ۳ درخواست هم‌زمان.
     * [within] تهی یعنی [places] استان‌اند (هر استان با همه‌ی شهرهایش)؛ وگرنه شهرهای استان [within] هستند.
     * درخواست ناموفق به‌جای خطا، مکانی با کتابخانه‌های null برمی‌گرداند تا بقیه‌ی جستجو کامل بماند.
     */
    suspend fun scanPlaces(
        recordNumber: Long,
        places: List<DropdownItem>,
        within: String? = null,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<PlaceScan> {
        val done = AtomicInteger()
        val results = mapConcurrent(places, SCAN_CONCURRENCY, onDone = { onProgress(done.incrementAndGet(), places.size) }) { place ->
            if (within == null) librariesOf(recordNumber, place.id, ALL) else librariesOf(recordNumber, within, place.id)
        }
        return results.mapIndexed { i, libs -> PlaceScan(places[i], libs) }
    }

    suspend fun copiesOf(recordNumber: Long, orgId: String): List<CopyInfo> =
        memo("copies:$recordNumber:$orgId", VOLATILE_TTL_MS) {
            val url = "$BASE/LSearch/LSearch/GetSectionsLib/?recordNumber=$recordNumber&OrgId=$orgId"
            val arr = copiesGate.withPermit { jsonArray(postText(url, emptyBody)) }
            val out = ArrayList<CopyInfo>(arr.length())
            for (i in 0 until arr.length()) out.add(copyOf(arr.getJSONObject(i)))
            out
        }

    suspend fun detailsOf(recordNumber: Long, matId: Int, orgType: String): BookDetails =
        memo("details:$recordNumber:$matId:$orgType", null) {
            val url = "$BASE/Search/FSearch/GetBookDetailsN/?recordNumber=$recordNumber" +
                    "&matId=$matId&OrgIDType=$orgType"
            val arr = jsonArray(postText(url, emptyBody))
            if (arr.length() == 0) BookDetails(emptyList(), emptyList())
            else arr.getJSONObject(0).let { BookDetails(detailsRows(it), detailsChips(it)) }
        }

    // ---------- لیست‌های کشویی (در طول نشست تغییر نمی‌کنند) ----------

    private fun itemsOf(a: JSONArray, idKey: String, nameKey: String): List<DropdownItem> {
        val out = ArrayList<DropdownItem>(a.length())
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(DropdownItem(o.text(idKey), o.text(nameKey)))
        }
        return out
    }

    private suspend fun list(key: String, path: String, idKey: String, nameKey: String): List<DropdownItem> =
        memo(key, null) { itemsOf(jsonArray(getText("$BASE$path")), idKey, nameKey) }

    suspend fun listLibTypes(): List<DropdownItem> = list("meta:libTypes", "/RapidSearch/Search/GetLibOrgsType", "OrgId", "OrgName")

    suspend fun listOstans(typeId: String): List<DropdownItem> =
        list("meta:ostans:$typeId", "/LSearch/LSearch/GetLibOrgsOstan?parentId=$typeId", "OrgId", "OrgName")

    suspend fun listCities(ostanId: String): List<DropdownItem> =
        list("meta:cities:$ostanId", "/LSearch/LSearch/GetLibOrgsShahr?parentId=$ostanId", "OrgId", "OrgName")

    suspend fun listLibs(cityId: String): List<DropdownItem> =
        list("meta:libs:$cityId", "/LSearch/LSearch/GetLibs?parentId=$cityId", "OrgId", "OrgName")

    suspend fun listLanguages(): List<DropdownItem> =
        list("meta:langs", "/Search/MyLibrarySearch/GetLanguage", "LanguageNumber", "LanguageNameFarsi")

    suspend fun listMaterials(): List<DropdownItem> =
        list("meta:mats", "/Search/MyLibrarySearch/GetMaterials", "ID", "Name")

    suspend fun listFields(matId: String): List<DropdownItem> =
        list("meta:fields:$matId", "/Search/ProfessionalSearch/GetCascadeField?MatId=$matId", "SubfieldCode", "SearchLable")

    // ---------- عکس جلد ----------

    fun coverUrl(recordNumber: Long): String? {
        if (recordNumber <= 0) return null
        return "$IMG/CatalogImage/${recordNumber / 10000}/$recordNumber.jpg"
    }
}
