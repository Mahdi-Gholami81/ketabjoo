package com.ketabjoo.app.api

import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.CopyInfo
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import com.ketabjoo.app.model.LibraryRef
import com.ketabjoo.app.model.SearchResult
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * لایه‌ی دسترسی به سامانه‌ی samanpl.ir — دقیقاً همان جریانی که در README مستند شده:
 * 1) POST /ProfessionalSearch/Index           (ثبت مشخصات جستجو + کوکی نشست)
 * 2) POST /ProfessionalSearch/ProSearchGrid   (نتایج صفحه‌بندی‌شده)
 * 3) POST /LSearch/LSearch/Libs_Show/         (کتابخانه‌های نگهدارنده)
 * 4) POST /LSearch/LSearch/GetSectionsLib/    (نسخه‌های هر کتابخانه)
 * 5) POST /Search/FSearch/GetBookDetailsN/    (مشخصات کامل)
 */
object SamanplApi {

    private const val BASE = "https://www.samanpl.ir"
    private const val IMG = "https://image.samanpl.ir"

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

    private fun postForm(path: String, body: FormBody): Response {
        val req = Request.Builder().url(BASE + path).post(body).build()
        return client.newCall(req).execute()
    }

    private fun postJson(url: String, body: okhttp3.RequestBody): JSONObject? =
        client.newCall(Request.Builder().url(url).post(body).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val text = (resp.body?.string() ?: "").trim().removePrefix("\uFEFF")
            if (text.isEmpty()) null else JSONObject(text)
        }

    private fun postArray(url: String, body: okhttp3.RequestBody): JSONArray =
        client.newCall(Request.Builder().url(url).post(body).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val text = (resp.body?.string() ?: "").trim().removePrefix("\uFEFF")
            if (text.isEmpty()) JSONArray() else JSONArray(text)
        }

    private fun getArray(path: String): JSONArray =
        client.newCall(Request.Builder().url(BASE + path).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} on $path")
            JSONArray((resp.body?.string() ?: "").trim().removePrefix("\uFEFF"))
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
            barcode = o.text("Barcode"),
            regNo = o.text("ShomareSabt"),
            ctrlNo = o.text("ShomareKaterD"),
            volume = o.text("ShomareJeldNoskhe"),
            copyNo = o.text("ShomareNoskhe"),
            rade = rade,
            statusLabel = label,
            statusKind = kind
        )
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

    fun search(f: Filters, page: Int, pageSize: Int): SearchResult {
        postForm("/ProfessionalSearch/Index", criteriaBody(f)).use { }
        val start = (page - 1) * pageSize
        fun fetch(): SearchResult {
            val obj = postJson("$BASE/ProfessionalSearch/ProSearchGrid", gridBody(start, pageSize))
                ?: return SearchResult(0, emptyList())
            val rows = gridRows(obj.optJSONArray("data") ?: JSONArray())
            return SearchResult(obj.optInt("recordsFiltered", rows.size), rows)
        }
        var result = fetch()
        // نشست سامانه گاهی با یک تأخیر کوتاه جا می‌افتد
        if (result.total == 0 && page == 1) {
            Thread.sleep(900)
            result = fetch()
        }
        return result
    }

    fun librariesOf(recordNumber: Long, ostan: String, city: String): List<LibraryRef> {
        val url = "$BASE/LSearch/LSearch/Libs_Show/?recordnumber=$recordNumber" +
                "&OrgIdOstan=$ostan&OrgIdShahr=$city"
        val arr = postArray(url, emptyBody)
        val out = ArrayList<LibraryRef>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("BarcodeLetter") == "-1") continue
            out.add(LibraryRef(o.optString("OrgId"), o.optString("OrgName")))
        }
        return out
    }

    fun copiesOf(recordNumber: Long, orgId: String): List<CopyInfo> {
        val url = "$BASE/LSearch/LSearch/GetSectionsLib/?recordNumber=$recordNumber&OrgId=$orgId"
        val arr = postArray(url, emptyBody)
        val out = ArrayList<CopyInfo>(arr.length())
        for (i in 0 until arr.length()) out.add(copyOf(arr.getJSONObject(i)))
        return out
    }

    fun detailsOf(recordNumber: Long, matId: Int, orgType: String): List<Pair<String, String>> {
        val url = "$BASE/Search/FSearch/GetBookDetailsN/?recordNumber=$recordNumber" +
                "&matId=$matId&OrgIDType=$orgType"
        val arr = postArray(url, emptyBody)
        return if (arr.length() == 0) emptyList() else detailsRows(arr.getJSONObject(0))
    }

    // ---------- لیست‌های کشویی ----------

    private fun itemsOf(a: JSONArray, idKey: String, nameKey: String): List<DropdownItem> {
        val out = ArrayList<DropdownItem>(a.length())
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(DropdownItem(o.optString(idKey), o.optString(nameKey)))
        }
        return out
    }

    fun listLibTypes(): List<DropdownItem> =
        itemsOf(getArray("/RapidSearch/Search/GetLibOrgsType"), "OrgId", "OrgName")

    fun listOstans(typeId: String): List<DropdownItem> =
        itemsOf(getArray("/LSearch/LSearch/GetLibOrgsOstan?parentId=$typeId"), "OrgId", "OrgName")

    fun listCities(ostanId: String): List<DropdownItem> =
        itemsOf(getArray("/LSearch/LSearch/GetLibOrgsShahr?parentId=$ostanId"), "OrgId", "OrgName")

    fun listLibs(cityId: String): List<DropdownItem> =
        itemsOf(getArray("/LSearch/LSearch/GetLibs?parentId=$cityId"), "OrgId", "OrgName")

    fun listLanguages(): List<DropdownItem> =
        itemsOf(getArray("/Search/MyLibrarySearch/GetLanguage"), "LanguageNumber", "LanguageNameFarsi")

    fun listMaterials(): List<DropdownItem> =
        itemsOf(getArray("/Search/MyLibrarySearch/GetMaterials"), "ID", "Name")

    fun listFields(matId: String): List<DropdownItem> =
        itemsOf(getArray("/Search/ProfessionalSearch/GetCascadeField?MatId=$matId"), "SubfieldCode", "SearchLable")

    // ---------- عکس جلد ----------

    fun coverUrl(recordNumber: Long): String? {
        if (recordNumber <= 0) return null
        return "$IMG/CatalogImage/${recordNumber / 10000}/$recordNumber.jpg"
    }
}
