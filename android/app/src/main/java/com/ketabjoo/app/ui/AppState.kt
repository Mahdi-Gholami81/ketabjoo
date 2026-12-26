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
import com.ketabjoo.app.api.IpLocator
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.data.IpPlace
import com.ketabjoo.app.data.LocalStore
import com.ketabjoo.app.data.LocationMode
import com.ketabjoo.app.data.LocationPlan
import com.ketabjoo.app.data.LocationState
import com.ketabjoo.app.data.findProvince
import com.ketabjoo.app.data.initialLocationState
import com.ketabjoo.app.data.mergeRows
import com.ketabjoo.app.data.noMorePages
import com.ketabjoo.app.data.pickId
import com.ketabjoo.app.data.planLocation
import com.ketabjoo.app.data.provinceFromIp
import com.ketabjoo.app.data.pushRecent
import com.ketabjoo.app.data.showsRecentHistory
import com.ketabjoo.app.data.suggestQueries
import com.ketabjoo.app.data.toggleBookmark as toggleInList
import com.ketabjoo.app.model.ALL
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

/** چند ردیف در هر صفحه‌ی نتایج؛ صفحه‌های بعدی با رسیدن به انتهای فهرست می‌آیند */
const val PAGE_SIZE = 20

/** پیام خطای پاسخ غیر JSON در [SamanplApi] */
private const val INVALID_RESPONSE = "پاسخ نامعتبر از سامانه"

/** گام‌های زنجیره‌ی لیست‌های وابسته: نوع کتابخانه → استان → شهر → کتابخانه */
private enum class Cascade { Ostans, Cities, Libs }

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

    /** شماره‌ی آخرین صفحه‌ای که به انتهای فهرست چسبیده؛ صفر یعنی هنوز هیچ نتیجه‌ای نیست */
    var page by mutableStateOf(0)
    var endReached by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var loadMoreFailed by mutableStateOf(false)

    /** فیلترهای اعمال‌شده — مکان جستجو و دامنه‌ی کتابخانه‌های هر کتاب همان‌هایی است که با آن‌ها ساخته شده */
    var filters by mutableStateOf(Filters())
        private set

    /** پیش‌نویس فیلترها در شیت؛ فقط با «اعمال» جای [filters] را می‌گیرد */
    var draft by mutableStateOf(Filters())
        private set
    var showFilters by mutableStateOf(false)
    var showAbout by mutableStateOf(false)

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

    /** نسخه‌ی جدیدتر از نسخه‌ی نصب‌شده — نشان «دریافت» روی صفحه‌ی خانه */
    var updateInfo by mutableStateOf<GithubUpdater.Release?>(null)

    // ---------- مکان جستجو: خودکار (از اینترنت) یا دستی ----------

    /** حالت مکان و استانی که کاربر تأیید کرده است */
    var location = LocationState()
        private set

    /** نام استانِ تشخیص‌داده‌شده‌ای که کاربر هنوز تأیید نکرده؛ غیر تهی یعنی کارت پرسش روی خانه دیده شود */
    var locationPrompt by mutableStateOf<String?>(null)
        private set

    /** با «پیش‌فرض» در شیت روشن می‌شود: اگر تا «اعمال» چیزی عوض نشود، مکان به حالت خودکار برمی‌گردد */
    private var resetToAuto = false

    /** کاربر در این اجرا خودش فیلترها را عوض کرده؛ تشخیص خودکار دیگر چیزی را جابه‌جا نمی‌کند */
    private var filtersEdited = false

    /** نتیجه‌ی بررسی دستی بروزرسانی در شیت «درباره» */
    var updateCheck by mutableStateOf<GithubUpdater.UpdateCheck?>(null)

    val snackbar = SnackbarHostState()

    /** کتاب‌های نشان‌شده، جدیدترین اول */
    var bookmarks by mutableStateOf<List<Bookmark>>(emptyList())
        private set

    /** شماره‌های سند کتاب‌های نشان‌شده — برای پرسش سریعِ «این کتاب ذخیره شده؟» */
    val savedIds: Set<Long> by derivedStateOf { bookmarks.map { it.book.recordNumber }.toSet() }

    /** جستجوهای اخیر، جدیدترین اول (حداکثر ۲۰) */
    var recentSearches by mutableStateOf<List<String>>(emptyList())
        private set

    // ---------- لیست‌های کشویی ----------
    // تا رسیدن لیست واقعی، هر کدام فقط «همه» را دارد تا جستجو با هر مقداری ممکن بماند
    var orgTypes by mutableStateOf(listOf(DropdownItem("10000", "نهاد کتابخانه‌های عمومی کشور")))
    var ostans by mutableStateOf(listOf(DropdownItem(ALL, "همه استان ها")))
    var cities by mutableStateOf(listOf(DropdownItem(ALL, "همه شهرها")))
    var libs by mutableStateOf(listOf(DropdownItem(ALL, "همه کتابخانه ها")))
    var langs by mutableStateOf(listOf(DropdownItem(ALL, "همه زبان ها")))
    var mats by mutableStateOf(listOf(DropdownItem(ALL, "همه ماده ها")))
    var fields by mutableStateOf(listOf(DropdownItem("b200_a", "عنوان")))

    /** لیست‌هایی که همین حالا در حال دریافت‌اند («ostans»، «cities»، «libs»، «fields») */
    val metaLoading = mutableStateMapOf<String, Boolean>()

    private var searchJob: Job? = null
    private var moreJob: Job? = null
    private var cascadeJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                SavedData(store.loadBookmarks(), store.loadRecentSearches(), store.loadFilters(), store.loadLocation())
            }
            bookmarks = saved.bookmarks
            recentSearches = saved.recent
            val initial = saved.filters ?: Filters()
            filters = initial
            draft = initial
            // کاربری که از نسخه‌ی قبل با مکانِ خودش آمده، دستی است؛ بقیه از اینترنت تشخیص می‌خورند
            location = saved.location ?: initialLocationState(saved.filters)
            coroutineScope {
                // تشخیص مکان هم‌زمان با لیست‌ها می‌رود؛ تصمیم وقتی گرفته می‌شود که هر دو آمده باشند
                val probe = async { if (location.mode == LocationMode.Auto) IpLocator.probe() else null }
                loadMeta(initial)
                if (location.mode == LocationMode.Auto) applyDetection(probe.await())
            }
        }
        checkUpdate()
    }

    private class SavedData(
        val bookmarks: List<Bookmark>,
        val recent: List<String>,
        val filters: Filters?,
        val location: LocationState?
    )

    /** لیست خالی را مثل «دریافت نشد» می‌گیرد تا فیلترهای ذخیره‌شده سر جایشان بمانند */
    private suspend fun <T> fetchOrDefault(block: suspend () -> List<T>): List<T>? =
        runSuspendCatching { block() }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** لیست‌های پایه و زنجیره‌ی وابسته را می‌خواند؛ مقدار ذخیره‌شده فقط اگر در لیست واقعی موجود باشد می‌ماند */
    private suspend fun loadMeta(initial: Filters) {
        coroutineScope {
            val libTypes = async { fetchOrDefault { SamanplApi.listLibTypes() } }
            val languages = async { fetchOrDefault { SamanplApi.listLanguages() } }
            val materials = async { fetchOrDefault { SamanplApi.listMaterials() } }
            val fieldList = async { fetchOrDefault { SamanplApi.listFields(initial.mat) } }

            runCascade(Cascade.Ostans)

            libTypes.await()?.let { orgTypes = it }
            languages.await()?.let { langs = it }
            materials.await()?.let { mats = it }
            if (draft.mat == initial.mat) {   // وگرنه کاربر ماده را در شیت عوض کرده و لیست خودش می‌آید
                fieldList.await()?.let { fields = it }
                draft = draft.copy(field = pickId(fields, draft.field))
            }
        }
        // اگر کاربر در این بین فیلتری عوض نکرده باشد، مقدار تاییدشده همان فیلتر اعمال‌شده است
        if (filters == initial && !showFilters) filters = draft
    }

    /** با هر ورود به برنامه یک بار خودکار بررسی می‌شود؛ [manual] نتیجه را در شیت «درباره» نشان می‌دهد */
    fun checkUpdate(manual: Boolean = false) {
        if (manual) updateCheck = GithubUpdater.UpdateCheck.Checking
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { GithubUpdater.check() }.getOrNull() }
            when (result) {
                is GithubUpdater.UpdateCheck.Available -> updateInfo = result.latest
                is GithubUpdater.UpdateCheck.UpToDate -> updateInfo = null
                else -> Unit
            }
            if (manual) updateCheck = result ?: GithubUpdater.UpdateCheck.Failed
        }
    }

    // ---------- فیلترها: پیش‌نویس در شیت، اعمال با دکمه ----------

    fun openFilters() {
        draft = filters
        syncMeta()
        showFilters = true
    }

    /** بستن شیت بدون اعمال: پیش‌نویس دور ریخته می‌شود و لیست‌ها دوباره برای فیلترهای اعمال‌شده چیده می‌شوند */
    fun dismissFilters() {
        showFilters = false
        resetToAuto = false
        if (draft != filters) {
            draft = filters
            syncMeta()
        }
    }

    /** «همین است» روی کارت پرسش: استان تشخیص‌داده‌شده تأیید می‌شود و کارت برای همین استان دیگر نمی‌آید */
    fun confirmLocation() {
        location = location.copy(confirmed = filters.ostan)
        store.saveLocation(location)
        locationPrompt = null
    }

    /**
     * نتیجه‌ی تشخیص مکان از اینترنت را روی فیلترها می‌نشاند — فقط در حالت خودکار، و فقط وقتی کاربر هنوز
     * خودش فیلتری عوض نکرده و روی خانه است (وسط نتایج، دامنه‌ی جستجو زیر پای کاربر عوض نمی‌شود).
     */
    private fun applyDetection(place: IpPlace?) {
        if (showFilters || filtersEdited || screen != Screen.Home) return
        val detected = place?.let { provinceFromIp(it) }?.let { findProvince(it, ostans)?.id }
        when (val plan = planLocation(location, detected, filters)) {
            is LocationPlan.Apply -> {
                filters = filters.copy(ostan = plan.ostan, city = ALL, lib = ALL)
                draft = filters
                store.saveFilters(filters)
                cascadeJob?.cancel()
                reload(Cascade.Cities)   // فهرست شهرها و کتابخانه‌ها برای استان تازه
                locationPrompt = ostans.firstOrNull { it.id == plan.ostan }?.name
            }
            LocationPlan.Ask -> locationPrompt = ostans.firstOrNull { it.id == filters.ostan }?.name
            LocationPlan.Keep -> return
        }
        // حالت «خودکار» همان لحظه ذخیره می‌شود: شروع بعدی باید بداند این استان را کاربر برنگزیده است
        // (وگرنه فیلتر ذخیره‌شده به‌عنوان انتخاب دستی خوانده می‌شد و تشخیص برای همیشه خاموش می‌شد)
        store.saveLocation(location)
    }

    /**
     * «اعمال»: پیش‌نویس فیلتر اعمال‌شده می‌شود، ذخیره می‌شود و جستجوی فعلی (اگر هست) با آن تکرار می‌شود.
     * مکانی که کاربر خودش برگزیده از این پس دستی است؛ «پیش‌فرض» آن را به حالت خودکار برمی‌گرداند.
     */
    fun applyFilters() {
        showFilters = false
        filtersEdited = true
        val placeChanged = draft.ostan != filters.ostan || draft.city != filters.city || draft.lib != filters.lib
        when {
            resetToAuto && draft == Filters() -> {
                // «پیش‌فرض»: کل کشور، و در شروع بعدی مکان دوباره از اینترنت تشخیص می‌یابد
                location = LocationState()
                locationPrompt = null
            }
            placeChanged -> {
                // کاربر خودش مکان را برگزیده: دیگر هیچ‌وقت خودکار عوض نمی‌شود
                location = LocationState(LocationMode.Manual)
                locationPrompt = null
            }
        }
        resetToAuto = false
        // حالت مکان همیشه همراه فیلترها می‌ماند؛ شروع بعدی از روی همین می‌فهمد مکان خودکار است یا دستی
        store.saveLocation(location)
        if (draft != filters) {
            filters = draft
            store.saveFilters(filters)
        }
        val q = query.trim().ifBlank { lastQuery.trim() }
        if (q.isNotBlank()) runSearch(q)
    }

    fun resetDraft() {
        draft = Filters()
        resetToAuto = true
        syncMeta()
    }

    /** تغییر یکی از فیلترهای پیش‌نویس؛ لیست‌های وابسته‌ی بعدی برای مقدار تازه خوانده می‌شوند */
    fun setDraft(key: String, value: String) {
        resetToAuto = false   // بعد از «پیش‌فرض» هر انتخابی، انتخابِ خودِ کاربر است
        cascadeJob?.cancel()
        when (key) {
            "orgType" -> { draft = draft.copy(orgType = value); reload(Cascade.Ostans) }
            "ostan" -> { draft = draft.copy(ostan = value); reload(Cascade.Cities) }
            "city" -> { draft = draft.copy(city = value); reload(Cascade.Libs) }
            "mat" -> {
                draft = draft.copy(mat = value)
                // فیلدهای جستجو به نوع ماده وابسته‌اند
                cascadeJob = viewModelScope.launch {
                    fields = loadMetaList("fields") { SamanplApi.listFields(value) }
                    draft = draft.copy(field = pickId(fields, draft.field))
                }
            }
            "lib" -> draft = draft.copy(lib = value)
            "lang" -> draft = draft.copy(lang = value)
            "field" -> draft = draft.copy(field = value)
            "match" -> draft = draft.copy(match = value)
            "order" -> draft = draft.copy(order = value)
        }
    }

    private fun reload(from: Cascade) {
        cascadeJob = viewModelScope.launch { runCascade(from) }
    }

    /** لیست‌ها را دوباره با پیش‌نویس فعلی هماهنگ می‌کند (وقتی باز یا بسته شدن شیت مقدارها را عوض کرد) */
    private fun syncMeta() {
        cascadeJob?.cancel()
        cascadeJob = viewModelScope.launch {
            runCascade(Cascade.Ostans)
            fields = loadMetaList("fields") { SamanplApi.listFields(draft.mat) }
        }
    }

    /** لیست فعلی هر کلید — در شیت فیلترها همان لیست نشان داده می‌شود */
    private fun currentList(key: String): List<DropdownItem> = when (key) {
        "ostans" -> ostans
        "cities" -> cities
        "libs" -> libs
        else -> fields
    }

    /** لیستی وابسته را می‌خواند؛ تا رسیدن جواب در [metaLoading] است و در خطا لیست قبلی می‌ماند */
    private suspend fun loadMetaList(key: String, fetch: suspend () -> List<DropdownItem>): List<DropdownItem> {
        metaLoading[key] = true
        val list = try {
            fetchOrDefault { fetch() }
        } finally {
            metaLoading.remove(key)
        }
        return list ?: currentList(key)
    }

    /**
     * زنجیره‌ی استان → شهر → کتابخانه را از [from] به پایین برای پیش‌نویس فعلی می‌خواند.
     * در هر گام مقدار انتخاب‌شده می‌ماند اگر در لیست تازه باشد؛ وگرنه به «همه» می‌افتد —
     * پس عوض کردن استان، شهر را به مقدار از پیش تعیین‌شده برنمی‌گرداند.
     */
    private suspend fun runCascade(from: Cascade) {
        if (from <= Cascade.Ostans) {
            ostans = loadMetaList("ostans") { SamanplApi.listOstans(draft.orgType) }
            draft = draft.copy(ostan = pickId(ostans, draft.ostan))
        }
        if (from <= Cascade.Cities) {
            cities = loadMetaList("cities") { SamanplApi.listCities(draft.ostan) }
            draft = draft.copy(city = pickId(cities, draft.city))
        }
        if (from <= Cascade.Libs) {
            libs = loadMetaList("libs") { SamanplApi.listLibs(draft.city) }
            draft = draft.copy(lib = pickId(libs, draft.lib))
        }
    }

    // ---------- جستجو (صفحه‌ی اول) و صفحه‌های بعدی (اسکرول بی‌پایان) ----------

    private fun cancelSearches() {
        searchJob?.cancel()
        moreJob?.cancel()
    }

    private fun resetPaging() {
        rows = emptyList()
        total = 0
        page = 0
        endReached = false
        loadingMore = false
        loadMoreFailed = false
    }

    /** جستجوی جدید با عبارت [q] و فیلترهای اعمال‌شده */
    private fun runSearch(q: String) {
        val f = filters.copy(query = q)
        cancelSearches()   // جستجوی قبلی دیگر به کار نمی‌آید
        resetPaging()
        lastQuery = q
        screen = Screen.Results
        searchJob = viewModelScope.launch {
            loading = true
            errorMsg = null
            selected = null
            try {
                val r = SamanplApi.search(f, 1, PAGE_SIZE)
                val first = mergeRows(emptyList(), r.rows)
                rows = first
                total = r.total
                page = 1
                endReached = noMorePages(first, first.size, r.total)
                recordSearch(q)   // فقط جستجوی موفق، نه صفحه‌های بعدی
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMsg = messageOf(e)   // حالت خطا با «تلاش دوباره»
            } finally {
                // اگر همین جستجو لغو شده باشد، جستجوی جدیدی که جای آن را گرفته هنوز در حال کار است
                if (isActive) loading = false
            }
        }
    }

    /** جستجو با عبارت فعلی کادر (کلید جستجوی کیبورد یا دکمه) */
    fun submitSearch() {
        val q = query.trim()
        if (q.isNotEmpty()) runSearch(q)
    }

    /**
     * صفحه‌ی بعد را می‌گیرد و به انتهای فهرست می‌چسباند.
     * وقتی صفحه‌ای نمانده، درخواست دیگری در جریان است یا صفحه‌ی قبلی ناموفق بوده کاری نمی‌کند.
     */
    fun loadMore() {
        if (screen != Screen.Results || loading || loadingMore || endReached || loadMoreFailed || lastQuery.isBlank()) return
        val f = filters.copy(query = lastQuery)
        val next = page + 1
        moreJob = viewModelScope.launch {
            loadingMore = true
            try {
                val r = SamanplApi.search(f, next, PAGE_SIZE)
                val merged = mergeRows(rows, r.rows)
                endReached = noMorePages(merged, merged.size - rows.size, total)
                rows = merged
                page = next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // نتیجه‌های فعلی می‌مانند و پایین فهرست «تلاش دوباره» می‌آید
                loadMoreFailed = true
            } finally {
                if (isActive) loadingMore = false
            }
        }
    }

    /** «تلاش دوباره»: اگر هنوز هیچ نتیجه‌ای نیست جستجو از اول تکرار می‌شود، وگرنه فقط صفحه‌ای که نیامده */
    fun retry() {
        if (rows.isEmpty()) {
            val q = lastQuery.ifBlank { query.trim() }
            if (q.isNotBlank()) runSearch(q)
        } else {
            loadMoreFailed = false
            loadMore()
        }
    }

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

    /**
     * شمار کتابخانه‌های دارای [row] را در مکان جستجوی فعلی می‌گیرد، فقط اگر هنوز برای همین مکان گرفته نشده باشد.
     * از کارت‌هایی صدا زده می‌شود که روی صفحه هستند، پس درخواست‌ها به‌اندازه‌ی کارت‌های دیده‌شده است.
     */
    fun ensureLibCount(row: BookRow) {
        val rec = row.recordNumber
        val scope = scopeKey
        val current = libCounts[rec]
        if (current != null && current.scope == scope && (current.loading || current.value != null || current.failed)) return
        libCounts[rec] = LibCount(scope = scope, loading = true)
        viewModelScope.launch {
            val result = runSuspendCatching { SamanplApi.librariesOf(rec, filters.ostan, filters.city).size }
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

    /** مکان جستجوی اعمال‌شده: «استان/شهر» */
    val scopeKey: String get() = "${filters.ostan}/${filters.city}"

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

    // ---------- جابه‌جایی بین صفحه‌ها ----------

    fun openSaved() {
        cancelSearches()
        loading = false
        loadingMore = false
        selected = null
        screen = Screen.Saved
    }

    fun goHome() {
        cancelSearches()
        screen = Screen.Home
        resetPaging()
        loading = false
        selected = null
        errorMsg = null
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
