package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.api.rankScans
import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import com.ketabjoo.app.model.LibraryRef
import com.ketabjoo.app.model.PlaceScan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** مراحل جستجوی یک کتاب در شهرهای دیگر */
enum class FinderPhase { Idle, Checking, NotFound, OnlyHere, Hint, Scanning, Ready, Failed }

/**
 * «جستجو در شهرهای دیگر» برای یک کتاب.
 * اول با یک درخواست از کل کشور می‌پرسد کتاب جای دیگری هست یا نه؛ بعد (با خواست کاربر) استان‌ها را
 * حداکثر ۳تا ۳تا بررسی می‌کند و هر استان که باز شود، شهرهایش را. مکان فعلی از جستجو کنار گذاشته
 * می‌شود چون کتابخانه‌هایش از قبل بالای همین شیت دیده شده‌اند.
 */
@Stable
class FinderController(
    private val scope: CoroutineScope,
    private val record: Long,
    private val current: Filters,
) {
    /** مکان فعلی خودش کل کشور است؛ پس جستجو فقط یک دسته‌بندی است، نه «جای دیگر» */
    val wholeCountry: Boolean get() = current.wholeCountry

    var phase by mutableStateOf(FinderPhase.Idle)
        private set

    /** شمار کتابخانه‌های بیرون از مکان فعلی که کتاب را دارند */
    var elsewhere by mutableStateOf(0)
        private set

    /** استان‌های دارای کتاب، پرکتابخانه‌ترین اول */
    var provinces by mutableStateOf<List<PlaceScan>>(emptyList())
        private set
    var failedProvinces by mutableStateOf(0)
        private set

    /** پیشرفت بررسی استان‌ها */
    var done by mutableStateOf(0)
        private set
    var total by mutableStateOf(0)
        private set

    /** استان بازشده و شهرهای آن؛ null یعنی در حال دریافت */
    var openProvince by mutableStateOf<String?>(null)
        private set
    var cities by mutableStateOf<List<PlaceScan>?>(null)
        private set
    var citiesFailed by mutableStateOf(false)
        private set
    var failedCities by mutableStateOf(0)
        private set

    private var job: Job? = null
    private var cityJob: Job? = null

    /** از مرحله‌ی بررسی استان‌ها شروع شده (نه از بررسی کل کشور)؛ «تلاش دوباره» از همان‌جا می‌رود */
    private var scanned = false

    /** شمار کل کتابخانه‌های پیداشده */
    val libraryCount: Int get() = provinces.sumOf { it.count }

    private suspend fun librariesOf(ostan: String, city: String) = SamanplApi.librariesOf(record, ostan, city)

    /** مرحله‌ی اول: یک درخواست به کل کشور — کتاب جای دیگری هست یا نه؟ */
    fun start() {
        if (phase == FinderPhase.Checking || phase == FinderPhase.Scanning) return
        reset()
        phase = FinderPhase.Checking
        job = scope.launch {
            try {
                val all = librariesOf(ALL, ALL)
                val here = if (wholeCountry) emptyList() else librariesOf(current.ostan, current.city)
                val hereIds = here.map { it.orgId }.toSet()
                elsewhere = all.count { it.orgId !in hereIds }
                phase = when {
                    all.isEmpty() -> FinderPhase.NotFound
                    elsewhere == 0 -> FinderPhase.OnlyHere
                    else -> FinderPhase.Hint
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                phase = FinderPhase.Failed
            }
        }
    }

    /** شروع از درگاه پنل: وقتی خودِ جستجو کل کشور است، بررسی کل کشور چیزی اضافه نمی‌گوید و مستقیم دسته‌بندی استان‌ها می‌آید */
    fun launch() {
        if (wholeCountry) scanProvinces() else start()
    }

    /** مرحله‌ی دوم: استان‌ها (به‌جز مکان فعلی) یکی‌یکی بررسی می‌شوند */
    fun scanProvinces() {
        if (phase == FinderPhase.Scanning) return
        scanned = true
        job?.cancel()
        cityJob?.cancel()
        openProvince = null
        cities = null
        done = 0
        total = 0
        phase = FinderPhase.Scanning
        job = scope.launch {
            try {
                val targets = SamanplApi.listOstans(current.orgType)
                    .filter { it.id != ALL && (wholeCountry || it.id != current.ostan) }
                total = targets.size
                val results = SamanplApi.scanPlaces(record, targets) { d, _ -> done = d }
                provinces = rankScans(results)
                failedProvinces = results.count { it.failed }
                // اگر هیچ استان جواب نداده باشد مشکل شبکه است، نه «پیدا نشد»
                phase = if (provinces.isEmpty() && failedProvinces == targets.size) FinderPhase.Failed else FinderPhase.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                phase = FinderPhase.Failed
            }
        }
    }

    /** استان را باز/جمع می‌کند؛ باز کردنش شهرهای آن استان را بررسی می‌کند */
    fun toggle(province: PlaceScan) {
        if (openProvince == province.place.id) {
            cityJob?.cancel()
            openProvince = null
            cities = null
            return
        }
        openProvince = province.place.id
        loadCities(province)
    }

    fun retryCities() {
        val open = provinces.firstOrNull { it.place.id == openProvince } ?: return
        loadCities(open)
    }

    /** «تلاش دوباره» از همان مرحله‌ای که خراب شده شروع می‌شود */
    fun retry() {
        if (scanned) scanProvinces() else start()
    }

    private fun loadCities(province: PlaceScan) {
        cityJob?.cancel()
        cities = null
        citiesFailed = false
        failedCities = 0
        cityJob = scope.launch {
            try {
                val targets = SamanplApi.listCities(province.place.id).filter { it.id != ALL }
                val results = SamanplApi.scanPlaces(record, targets, within = province.place.id)
                if (openProvince != province.place.id) return@launch
                cities = rankScans(results)
                failedCities = results.count { it.failed }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (openProvince == province.place.id) citiesFailed = true
            }
        }
    }

    /** بستن نمای شهرهای دیگر و برگشتن به کتابخانه‌های مکان فعلی */
    fun reset() {
        job?.cancel()
        cityJob?.cancel()
        phase = FinderPhase.Idle
        scanned = false
        elsewhere = 0
        provinces = emptyList()
        failedProvinces = 0
        done = 0
        total = 0
        openProvince = null
        cities = null
        citiesFailed = false
        failedCities = 0
    }
}

@Composable
fun rememberFinder(row: BookRow, filters: Filters): FinderController {
    val scope = rememberCoroutineScope()
    return remember(row.recordNumber, filters) { FinderController(scope, row.recordNumber, filters) }
}

/** دکمه‌ی ورود زیر نوار موجودی. در جستجوی کل کشور، به‌جای «شهرهای دیگر» دسته‌بندی استان‌ها است */
@Composable
fun FinderEntryButton(wholeCountry: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (wholeCountry) "نمایش کتابخانه‌ها بر اساس استان" else "جستجو در شهرهای دیگر",
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** نوار بالای نمای شهرهای دیگر: عنوان و دکمه‌ی بستن */
@Composable
fun FinderHeader(wholeCountry: Boolean, onClose: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (wholeCountry) "کتابخانه‌ها بر اساس استان" else "کتابخانه‌های شهرهای دیگر",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "بازگشت به کتابخانه‌های این مکان")
        }
    }
}

/**
 * محتوای نمای شهرهای دیگر داخل همان فهرست اسکرول‌شونده‌ی شیت کتاب.
 * از استان به شهر به کتابخانه می‌رسد؛ لمس کتابخانه شیت نسخه‌ها را باز می‌کند.
 */
fun LazyListScope.finderItems(finder: FinderController, onOpenLib: (LibraryRef) -> Unit) {
    when (finder.phase) {
        FinderPhase.Idle -> Unit
        FinderPhase.Checking -> item(key = "f-check") {
            FinderStatusRow("در حال بررسی کتابخانه‌های کل کشور…")
        }
        FinderPhase.NotFound -> item(key = "f-none") {
            SectionMessage(Icons.AutoMirrored.Filled.MenuBook, "این کتاب در هیچ کتابخانه‌ای از کشور ثبت نشده است")
        }
        FinderPhase.OnlyHere -> item(key = "f-only") {
            SectionMessage(Icons.Filled.CheckCircle, "این کتاب فقط در همین مکان انتخاب‌شده موجود است")
        }
        FinderPhase.Failed -> item(key = "f-failed") {
            SectionMessage(
                Icons.Filled.CloudOff,
                "جستجو در شهرهای دیگر ممکن نشد",
                retryLabel = "تلاش دوباره",
                onRetry = { finder.retry() }
            )
        }
        FinderPhase.Hint -> item(key = "f-hint") {
            FinderCard(
                text = if (finder.wholeCountry) "این کتاب در ${faNum(finder.elsewhere)} کتابخانه از سراسر کشور موجود است"
                else "در مکان فعلی موجود نیست، اما در ${faNum(finder.elsewhere)} کتابخانه‌ی دیگر کشور ثبت شده است",
                buttonLabel = if (finder.wholeCountry) "نمایش استان‌ها" else "جستجو در شهرهای دیگر",
                onClick = { finder.scanProvinces() }
            )
        }
        FinderPhase.Scanning -> item(key = "f-scan") {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(
                    if (finder.total == 0) "در حال دریافت فهرست استان‌ها…"
                    else "در حال بررسی استان‌ها… ${faNum(finder.done)} از ${faNum(finder.total)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                LinearProgressIndicator(
                    progress = { if (finder.total == 0) 0f else finder.done.toFloat() / finder.total },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        FinderPhase.Ready -> {
            if (finder.provinces.isEmpty()) {
                item(key = "f-empty") { SectionMessage(Icons.Filled.SearchOff, "در استان دیگری پیدا نشد") }
            } else {
                item(key = "f-summary") {
                    Text(
                        "${faNum(finder.provinces.size)} استان، ${faNum(finder.libraryCount)} کتابخانه — لمس هر استان، شهرهایش را نشان می‌دهد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
            if (finder.failedProvinces > 0) {
                item(key = "f-retry") {
                    TextButton(
                        onClick = { finder.scanProvinces() },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("${faNum(finder.failedProvinces)} استان بررسی نشد — تلاش دوباره")
                    }
                }
            }
            finder.provinces.forEach { province ->
                item(key = "p:${province.place.id}", contentType = "province") {
                    ProvinceRow(
                        province = province,
                        expanded = finder.openProvince == province.place.id,
                        onToggle = { finder.toggle(province) }
                    )
                }
                if (finder.openProvince == province.place.id) cityItems(finder, province, onOpenLib)
            }
        }
    }
}

/** شهرهای استان بازشده: هر شهر با کتابخانه‌هایش؛ اگر شهرها در سامانه تفکیک نشده باشند، فهرست خود استان */
private fun LazyListScope.cityItems(finder: FinderController, province: PlaceScan, onOpenLib: (LibraryRef) -> Unit) {
    val id = province.place.id
    val cities = finder.cities
    when {
        finder.citiesFailed -> item(key = "c-failed:$id") {
            SectionMessage(
                Icons.Filled.CloudOff,
                "دریافت شهرهای این استان ممکن نشد",
                retryLabel = "تلاش دوباره",
                onRetry = { finder.retryCities() }
            )
        }
        cities == null -> item(key = "c-loading:$id") { FinderStatusRow("در حال بررسی شهرهای استان…") }
        else -> {
            if (finder.failedCities > 0) {
                item(key = "c-partial:$id") {
                    TextButton(
                        onClick = { finder.retryCities() },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("${faNum(finder.failedCities)} شهر بررسی نشد — تلاش دوباره")
                    }
                }
            }
            // شهری که کتاب را دارد پیدا نشد (یا شهرها تفکیک نشده‌اند): همان کتابخانه‌های استان نشان داده می‌شوند
            val groups = cities.ifEmpty { listOf(PlaceScan(DropdownItem("", ""), province.libs)) }
            groups.forEach { city ->
                if (city.place.id.isNotEmpty()) {
                    item(key = "c:${city.place.id}", contentType = "city") { CityHeader(city) }
                }
                items(city.libs.orEmpty(), key = { "l:${city.place.id}:${it.orgId}" }, contentType = { "lib" }) { lib ->
                    LibraryRow(
                        lib = lib,
                        copies = null,
                        loading = false,
                        onOpen = { onOpenLib(lib) },
                        onVisible = {}
                    )
                }
            }
        }
    }
}

/** «در حال بررسی…» با چرخنده‌ی کوچک */
@Composable
private fun FinderStatusRow(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** کارت نتیجه‌ی بررسی کل کشور با دکمه‌ی ادامه */
@Composable
private fun FinderCard(text: String, buttonLabel: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.size(12.dp))
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(buttonLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** یک استان: نام، شمار کتابخانه‌ها و نشان باز/بسته */
@Composable
private fun ProvinceRow(province: PlaceScan, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LibraryTile(province.place.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(province.place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "${faNum(province.count)} کتابخانه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "جمع کردن" else "باز کردن",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** عنوان یک شهر و شمار کتابخانه‌های دارای کتاب در آن */
@Composable
private fun CityHeader(city: PlaceScan) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Place,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "${city.place.name} — ${faNum(city.count)} کتابخانه",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}
