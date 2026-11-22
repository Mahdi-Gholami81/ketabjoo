package com.ketabjoo.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ketabjoo.app.BuildConfig
import com.ketabjoo.app.api.GithubUpdater
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** وضعیت کل اپ — یک کلاس ساده با stateهای Compose */
class AppState(private val scope: kotlinx.coroutines.CoroutineScope) {

    var searchMode by mutableStateOf(false)
    var query by mutableStateOf("")
    var loading by mutableStateOf(false)
    var errorMsg by mutableStateOf<String?>(null)
    var total by mutableStateOf(0)
    var rows by mutableStateOf<List<BookRow>>(emptyList())
    var page by mutableStateOf(1)
    var pageSize by mutableStateOf(10)
    var filters by mutableStateOf(Filters())
    var showFilters by mutableStateOf(false)
    var selected by mutableStateOf<BookRow?>(null)
    var libCounts by mutableStateOf<Map<Long, Int>>(emptyMap())
    var updateInfo by mutableStateOf<com.ketabjoo.app.api.GithubUpdater.UpdateInfo?>(null)

    // ---------- لیست‌های کشویی (با پیش‌فرض‌های سریع) ----------
    var orgTypes by mutableStateOf(listOf(DropdownItem("10000", "نهاد کتابخانه‌های عمومی کشور")))
    var ostans by mutableStateOf(listOf(DropdownItem("10031", "استان قم")))
    var cities by mutableStateOf(listOf(DropdownItem("11284", "قم")))
    var libs by mutableStateOf(listOf(DropdownItem("10101010", "همه کتابخانه ها")))
    var langs by mutableStateOf(listOf(DropdownItem("10101010", "همه زبان ها")))
    var mats by mutableStateOf(listOf(DropdownItem("10101010", "همه ماده ها")))
    var fields by mutableStateOf(listOf(DropdownItem("b200_a", "عنوان")))

    fun loadMeta() {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { SamanplApi.listLibTypes() }.onSuccess { if (it.isNotEmpty()) orgTypes = it }
                runCatching { SamanplApi.listLanguages() }.onSuccess { if (it.isNotEmpty()) langs = it }
                runCatching { SamanplApi.listMaterials() }.onSuccess { if (it.isNotEmpty()) mats = it }
                runCatching { SamanplApi.listOstans(filters.orgType) }.onSuccess { if (it.isNotEmpty()) ostans = it }
                runCatching { SamanplApi.listCities(filters.ostan) }.onSuccess { if (it.isNotEmpty()) cities = it }
                runCatching { SamanplApi.listLibs(filters.city) }.onSuccess { if (it.isNotEmpty()) libs = it }
                runCatching { SamanplApi.listFields(filters.mat) }.onSuccess { if (it.isNotEmpty()) fields = it }
            }
            // چک بروزرسانی با هر ورود به برنامه
            updateInfo = withContext(Dispatchers.IO) {
                runCatching { GithubUpdater.checkForUpdate(BuildConfig.VERSION_NAME) }.getOrNull()
            }
        }
    }

    // ---------- تغییر فیلترهای زنجیره‌ای ----------

    private fun pick(items: List<DropdownItem>, preferred: String): String =
        if (items.any { it.id == preferred }) preferred else (items.firstOrNull { it.id == "10101010" }?.id ?: items.firstOrNull()?.id ?: preferred)

    fun setOrgType(v: String) {
        filters = filters.copy(orgType = v)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val o = SamanplApi.listOstans(v)
                    if (o.isNotEmpty()) ostans = o
                }
                val ostan = pick(ostans, "10031")
                withContext(Dispatchers.Main) { filters = filters.copy(ostan = ostan) }
                runCatching {
                    val c = SamanplApi.listCities(ostan)
                    if (c.isNotEmpty()) cities = c
                }
                val city = pick(cities, "11284")
                withContext(Dispatchers.Main) { filters = filters.copy(city = city) }
                runCatching {
                    val l = SamanplApi.listLibs(city)
                    if (l.isNotEmpty()) libs = l
                }
                val lib = pick(libs, "10101010")
                withContext(Dispatchers.Main) { filters = filters.copy(lib = lib) }
            }
        }
    }

    fun setOstan(v: String) {
        filters = filters.copy(ostan = v)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val c = SamanplApi.listCities(v)
                    if (c.isNotEmpty()) cities = c
                }
                val city = pick(cities, "11284")
                withContext(Dispatchers.Main) { filters = filters.copy(city = city) }
                runCatching {
                    val l = SamanplApi.listLibs(city)
                    if (l.isNotEmpty()) libs = l
                }
                val lib = pick(libs, "10101010")
                withContext(Dispatchers.Main) { filters = filters.copy(lib = lib) }
            }
        }
    }

    fun setCity(v: String) {
        filters = filters.copy(city = v)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val l = SamanplApi.listLibs(v)
                    if (l.isNotEmpty()) libs = l
                }
                val lib = pick(libs, "10101010")
                withContext(Dispatchers.Main) { filters = filters.copy(lib = lib) }
            }
        }
    }

    fun setFilter(key: String, value: String) {
        when (key) {
            "lib" -> filters = filters.copy(lib = value)
            "lang" -> filters = filters.copy(lang = value)
            "mat" -> {
                filters = filters.copy(mat = value)
                // فیلدهای جستجو به نوع ماده وابسته‌اند
                scope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { SamanplApi.listFields(value) }.onSuccess { if (it.isNotEmpty()) fields = it }
                    }
                    val field = if (fields.any { it.id == "b200_a" }) "b200_a" else (fields.firstOrNull()?.id ?: "b200_a")
                    filters = filters.copy(field = field)
                }
            }
            "field" -> filters = filters.copy(field = value)
            "match" -> filters = filters.copy(match = value)
            "order" -> filters = filters.copy(order = value)
        }
    }

    // ---------- جستجو ----------

    fun runSearch(page: Int = 1) {
        val q = query.trim()
        if (q.isEmpty()) return
        scope.launch {
            loading = true
            errorMsg = null
            searchMode = true
            try {
                val f = filters.copy(query = q)
                val r = withContext(Dispatchers.IO) { SamanplApi.search(f, page, pageSize) }
                total = r.total
                rows = r.rows
                this@AppState.page = page
                selected = null
                // شمارش کتابخانه‌های نگهدارنده برای برچسب کارت‌ها (موازی)
                val counts = coroutineScope {
                    rows.map { row ->
                        async(Dispatchers.IO) {
                            val n = runCatching {
                                SamanplApi.librariesOf(row.recordNumber, f.ostan, f.city).size
                            }.getOrDefault(-1)
                            row.recordNumber to n
                        }
                    }.awaitAll()
                }.toMap()
                libCounts = counts
            } catch (e: Exception) {
                errorMsg = e.message ?: "خطای نامشخص"
                rows = emptyList()
                total = 0
            } finally {
                loading = false
            }
        }
    }

    fun goHome() {
        searchMode = false
        rows = emptyList()
        total = 0
        selected = null
        errorMsg = null
        page = 1
        libCounts = emptyMap()
    }

    fun openDetails(row: BookRow) {
        selected = row
    }

    fun closeDetails() {
        selected = null
    }
}
