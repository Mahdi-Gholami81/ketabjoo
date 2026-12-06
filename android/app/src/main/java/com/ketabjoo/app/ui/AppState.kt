package com.ketabjoo.app.ui

import android.app.Application
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ketabjoo.app.BuildConfig
import com.ketabjoo.app.api.GithubUpdater
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.data.LocalStore
import com.ketabjoo.app.data.pushRecent
import com.ketabjoo.app.data.showsRecentHistory
import com.ketabjoo.app.data.suggestQueries
import com.ketabjoo.app.data.toggleBookmark as toggleInList
import com.ketabjoo.app.model.Bookmark
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import com.ketabjoo.app.model.LibraryRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** صفحه‌های اصلی اپ */
enum class Screen { Home, Results, Saved }

/** شمار کتابخانه‌های دارای یک کتاب روی کارتش؛ [scope] یعنی این شمار برای کدام استان/شهر گرفته شده */
data class LibCount(
    val scope: String,
    val value: Int? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

/** پیش‌فرض‌های فیلتر: کتابخانه‌های عمومی شهر قم */
private val DEFAULTS = Filters()

/** پیام خطای پاسخ غیر JSON در [SamanplApi] */
private const val INVALID_RESPONSE = "پاسخ نامعتبر از سامانه"

/**
 * وضعیت کل اپ — یک ViewModel با stateهای Compose.
 * ViewModel است تا با چرخش گوشی وضعیت (نتایج، فیلترها، کتاب بازشده) از بین نرود.
 */
class AppState(app: Application) : AndroidViewModel(app) {

    private val store = LocalStore.of(app)

    var screen by mutableStateOf(Screen.Home)
    var query by mutableStateOf("")

    /** عبارتی که نتایج فعلی برای آن گرفته شده‌اند؛ جعبه‌ی جستجو ممکن است بعدش عوض شده باشد */
    var lastQuery by mutableStateOf("")
    var loading by mutableStateOf(false)
    var errorMsg by mutableStateOf<String?>(null)
    var total by mutableStateOf(0)
    var rows by mutableStateOf<List<BookRow>>(emptyList())
    var page by mutableStateOf(1)
    var pageSize by mutableStateOf(10)
    var filters by mutableStateOf(Filters())
    var showFilters by mutableStateOf(false)

    /** کتاب بازشده در شیت جزئیات؛ با بسته‌شدنش شیت کتابخانه هم بسته می‌شود */
    private var openBook by mutableStateOf<BookRow?>(null)
    var selected: BookRow?
        get() = openBook
        set(value) {
            openBook = value
            selectedLib = null
        }

    /** کتابخانه‌ای که شیت نسخه‌ها (سطح دوم جزئیات) برایش باز است */
    var selectedLib by mutableStateOf<LibraryRef?>(null)

    /** به‌ازای هر شماره‌ی سند؛ با mutableStateMap تا تغییر شمار یک کارت فقط همان کارت را بازترسیم کند */
    val libCounts = mutableStateMapOf<Long, LibCount>()
    var updateInfo by mutableStateOf<GithubUpdater.UpdateInfo?>(null)
    val snackbar = SnackbarHostState()

    /** کتاب‌های نشان‌شده، جدیدترین اول */
    var bookmarks by mutableStateOf<List<Bookmark>>(emptyList())
        private set

    /** شماره‌های سند کتاب‌های نشان‌شده — برای پرسش سریعِ «این کتاب ذخیره شده؟» */
    val savedIds: Set<Long> by derivedStateOf { bookmarks.map { it.book.recordNumber }.toSet() }

    /** جستجوهای اخیر، جدیدترین اول (حداکثر ۲۰) */
    var recentSearches by mutableStateOf<List<String>>(emptyList())
        private set

    private var searchJob: Job? = null
    private var cascadeJob: Job? = null

    // ---------- لیست‌های کشویی (با پیش‌فرض‌های سریع) ----------
    var orgTypes by mutableStateOf(listOf(DropdownItem("10000", "نهاد کتابخانه‌های عمومی کشور")))
    var ostans by mutableStateOf(listOf(DropdownItem("10031", "استان قم")))
    var cities by mutableStateOf(listOf(DropdownItem("11284", "قم")))
    var libs by mutableStateOf(listOf(DropdownItem("10101010", "همه کتابخانه ها")))
    var langs by mutableStateOf(listOf(DropdownItem("10101010", "همه زبان ها")))
    var mats by mutableStateOf(listOf(DropdownItem("10101010", "همه ماده ها")))
    var fields by mutableStateOf(listOf(DropdownItem("b200_a", "عنوان")))

    init {
        loadLocalData()
        loadMeta()
        checkUpdate()
    }

    private fun loadLocalData() {
        viewModelScope.launch {
            val (saved, recent) = withContext(Dispatchers.IO) {
                store.loadBookmarks() to store.loadRecentSearches()
            }
            bookmarks = saved
            recentSearches = recent
        }
    }

    /** لیست خالی را مثل «دریافت نشد» می‌گیرد تا پیش‌فرض‌های سریع سر جایشان بمانند */
    private suspend fun <T> fetchOrDefault(block: suspend () -> List<T>): List<T>? =
        runSuspendCatching { block() }.getOrNull()?.takeIf { it.isNotEmpty() }

    private fun loadMeta() {
        viewModelScope.launch {
            val f = filters
            coroutineScope {
                val libTypes = async { fetchOrDefault { SamanplApi.listLibTypes() } }
                val languages = async { fetchOrDefault { SamanplApi.listLanguages() } }
                val materials = async { fetchOrDefault { SamanplApi.listMaterials() } }
                val fieldList = async { fetchOrDefault { SamanplApi.listFields(f.mat) } }

                // زنجیره‌ی استان → شهر → کتابخانه: هر گام پس از انتخاب گام قبل
                fetchOrDefault { SamanplApi.listOstans(f.orgType) }?.let { ostans = it }
                val ostan = pick(ostans, DEFAULTS.ostan)
                fetchOrDefault { SamanplApi.listCities(ostan) }?.let { cities = it }
                val city = pick(cities, DEFAULTS.city)
                fetchOrDefault { SamanplApi.listLibs(city) }?.let { libs = it }
                if (filters == f) {   // اگر کاربر در این بین فیلتری عوض نکرده باشد
                    filters = f.copy(ostan = ostan, city = city, lib = pick(libs, DEFAULTS.lib))
                }

                libTypes.await()?.let { orgTypes = it }
                languages.await()?.let { langs = it }
                materials.await()?.let { mats = it }
                fieldList.await()?.let { fields = it }
                if (filters.field == f.field) filters = filters.copy(field = pick(fields, DEFAULTS.field))
            }
        }
    }

    /** چک بروزرسانی با هر ورود به برنامه (یک بار برای هر عمر ViewModel) */
    private fun checkUpdate() {
        viewModelScope.launch {
            updateInfo = withContext(Dispatchers.IO) {
                runCatching { GithubUpdater.checkForUpdate(BuildConfig.VERSION_NAME) }.getOrNull()
            }
        }
    }

    // ---------- تغییر فیلترهای زنجیره‌ای ----------

    private fun pick(items: List<DropdownItem>, preferred: String): String =
        if (items.any { it.id == preferred }) preferred
        else (items.firstOrNull { it.id == DEFAULTS.lib }?.id ?: items.firstOrNull()?.id ?: preferred)

    /** زنجیره‌ی لیست‌های وابسته را بعد از تغییر نوع کتابخانه/استان/شهر از نو می‌خواند */
    private fun reloadCascade() {
        cascadeJob?.cancel()
        cascadeJob = viewModelScope.launch {
            val f = filters
            fetchOrDefault { SamanplApi.listOstans(f.orgType) }?.let { ostans = it }
            val ostan = pick(ostans, DEFAULTS.ostan)
            filters = filters.copy(ostan = ostan)

            fetchOrDefault { SamanplApi.listCities(ostan) }?.let { cities = it }
            val city = pick(cities, DEFAULTS.city)
            filters = filters.copy(city = city)

            fetchOrDefault { SamanplApi.listLibs(city) }?.let { libs = it }
            filters = filters.copy(lib = pick(libs, DEFAULTS.lib))
        }
    }

    fun setOrgType(v: String) {
        filters = filters.copy(orgType = v)
        reloadCascade()
    }

    fun setOstan(v: String) {
        filters = filters.copy(ostan = v)
        reloadCascade()
    }

    fun setCity(v: String) {
        filters = filters.copy(city = v)
        reloadCascade()
    }

    fun setFilter(key: String, value: String) {
        when (key) {
            "lib" -> filters = filters.copy(lib = value)
            "lang" -> filters = filters.copy(lang = value)
            "mat" -> {
                filters = filters.copy(mat = value)
                // فیلدهای جستجو به نوع ماده وابسته‌اند
                cascadeJob?.cancel()
                cascadeJob = viewModelScope.launch {
                    fetchOrDefault { SamanplApi.listFields(value) }?.let { fields = it }
                    filters = filters.copy(field = pick(fields, DEFAULTS.field))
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
        val f = filters.copy(query = q)
        searchJob?.cancel()   // جستجوی قبلی دیگر به کار نمی‌آید
        searchJob = viewModelScope.launch {
            loading = true
            errorMsg = null
            screen = Screen.Results
            selected = null
            if (page == 1) {   // جستجوی جدید: اسکلتون به‌جای نتیجه‌ی قبلی
                rows = emptyList()
                total = 0
            }
            try {
                val r = SamanplApi.search(f, page, pageSize)
                rows = r.rows
                total = r.total
                lastQuery = q
                this@AppState.page = page
                if (page == 1) recordSearch(q)   // فقط جستجوی موفق، نه عوض کردن صفحه
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (rows.isEmpty()) {   // صفحه‌ی اول: حالت خطا با «تلاش دوباره»
                    errorMsg = messageOf(e)
                    total = 0
                } else {                // عوض کردن صفحه: نتیجه‌ی فعلی می‌ماند و فقط خبر می‌دهیم
                    val failedPage = page
                    notifyUser("صفحه‌ی ${faNum(failedPage)} بارگذاری نشد", "تلاش دوباره") { runSearch(failedPage) }
                }
            } finally {
                // اگر همین جستجو لغو شده باشد، جستجوی جدیدی که جای آن را گرفته هنوز در حال کار است
                if (isActive) loading = false
            }
        }
    }

    /** جستجو با عبارت فعلی کادر (کلید جستجوی کیبورد یا دکمه) */
    fun submitSearch() = runSearch(1)

    // ---------- جستجوهای اخیر ----------

    /** پیشنهادهای زیر کادر جستجو: ۵ جستجوی اخیر، و وقتی متن تازه‌ای تایپ شده جستجوهایی که با آن شروع می‌شوند */
    fun suggestions(): List<String> =
        suggestQueries(recentSearches, if (showsRecentHistory(query, lastQuery)) "" else query)

    private fun recordSearch(query: String) {
        recentSearches = pushRecent(recentSearches, query)
        store.saveRecentSearches(recentSearches)
    }

    fun removeRecent(query: String) {
        recentSearches = recentSearches - query
        store.saveRecentSearches(recentSearches)
    }

    fun clearRecent() {
        recentSearches = emptyList()
        store.saveRecentSearches(emptyList())
    }

    private fun messageOf(e: Throwable): String = when {
        e.message == INVALID_RESPONSE -> "پاسخ سامانه نامعتبر بود؛ دوباره تلاش کنید"
        e is UnknownHostException -> "اتصال اینترنت یافت نشد"
        e is SocketTimeoutException -> "پاسخی از سامانه نگرفتیم"
        else -> e.message ?: "خطای نامشخص"
    }

    // ---------- شمار کتابخانه‌های هر کارت ----------

    private val countScope: String get() = "${filters.ostan}/${filters.city}"

    /**
     * شمار کتابخانه‌های دارای [row] را می‌گیرد، فقط اگر هنوز برای همین استان/شهر گرفته نشده باشد.
     * از کارت‌هایی صدا زده می‌شود که روی صفحه هستند، پس درخواست‌ها به‌اندازه‌ی کارت‌های دیده‌شده است.
     */
    fun ensureLibCount(row: BookRow) {
        val rec = row.recordNumber
        val f = filters
        val scope = "${f.ostan}/${f.city}"
        val current = libCounts[rec]
        if (current != null && current.scope == scope && (current.loading || current.value != null || current.failed)) return
        libCounts[rec] = LibCount(scope = scope, loading = true)
        viewModelScope.launch {
            val result = runSuspendCatching { SamanplApi.librariesOf(rec, f.ostan, f.city).size }
            libCounts[rec] = result.fold(
                onSuccess = { LibCount(scope = scope, value = it) },
                onFailure = { LibCount(scope = scope, failed = true) }
            )
        }
    }

    fun retryLibCount(row: BookRow) {
        libCounts.remove(row.recordNumber)
        ensureLibCount(row)
    }

    // ---------- کتاب‌های نشان‌شده ----------

    fun isSaved(row: BookRow): Boolean = row.recordNumber in savedIds

    fun toggleBookmark(row: BookRow) {
        val removed = bookmarks.firstOrNull { it.book.recordNumber == row.recordNumber }
        bookmarks = toggleInList(bookmarks, row, System.currentTimeMillis())
        store.saveBookmarks(bookmarks)
        // وقتی شیت باز است اسنک‌بار زیرش پنهان می‌شود؛ همان‌جا خودِ دکمه‌ی ذخیره بازخورد می‌دهد
        if (selected != null) return
        if (removed != null) {
            notifyUser("«${row.title}» از ذخیره‌شده‌ها برداشته شد", "واگردانی") { restore(removed) }
        } else {
            notifyUser("«${row.title}» ذخیره شد")
        }
    }

    /** برمی‌گرداندن یک نشانِ تازه‌برداشته‌شده با همان جای قبلی‌اش در فهرست */
    private fun restore(bookmark: Bookmark) {
        if (bookmark.book.recordNumber in savedIds) return
        bookmarks = (bookmarks + bookmark).sortedByDescending { it.savedAt }
        store.saveBookmarks(bookmarks)
    }

    /** پیام کوتاه پایین صفحه؛ پیام قبلی را جایگزین می‌کند تا صف نشود */
    private fun notifyUser(message: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        snackbar.currentSnackbarData?.dismiss()
        viewModelScope.launch {
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) action?.invoke()
        }
    }

    fun openSaved() {
        searchJob?.cancel()
        selected = null
        screen = Screen.Saved
    }

    fun goHome() {
        searchJob?.cancel()
        screen = Screen.Home
        rows = emptyList()
        total = 0
        selected = null
        errorMsg = null
        page = 1
        lastQuery = ""
        query = ""   // خانه: کادر خالی است و لمسش تاریخچه را نشان می‌دهد (آخرین جستجو اولِ همان فهرست است)
    }

    fun openDetails(row: BookRow) {
        selected = row
    }

    /** شیت نسخه‌های [lib] برای کتاب بازشده؛ روی شیت کتاب باز می‌شود */
    fun openLibrary(lib: LibraryRef) {
        selectedLib = lib
    }

    fun closeLibrary() {
        selectedLib = null
    }

    fun closeDetails() {
        selected = null
    }
}
