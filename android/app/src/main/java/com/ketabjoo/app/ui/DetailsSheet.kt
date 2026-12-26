package com.ketabjoo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isFinite
import com.ketabjoo.app.api.PERSIAN_ORDER
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.model.BookDetails
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.CopyInfo
import com.ketabjoo.app.model.LibraryRef
import kotlinx.coroutines.launch

/**
 * جزئیات کتاب (سطح اول): هدر با جلد و مشخصات کوتاه، نوار «موجود در N کتابخانه» و فهرست کتابخانه‌ها.
 * لمس هر کتابخانه [LibrarySheet] را (سطح دوم) روی همین شیت باز می‌کند.
 * کتابخانه‌ها برای مکان جستجوی فعلی هستند؛ با «جستجو در شهرهای دیگر» ([FinderController]) از سراسر کشور
 * پرس‌وجو می‌شود — و اگر کتاب در این مکان نباشد این جستجو خودش شروع می‌شود.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailsSheet(state: AppState, row: BookRow) {
    var details by remember(row.recordNumber) { mutableStateOf<BookDetails?>(null) }
    var detailsFailed by remember(row.recordNumber) { mutableStateOf(false) }
    var libs by remember(row.recordNumber) { mutableStateOf<List<LibraryRef>?>(null) }
    var libsFailed by remember(row.recordNumber) { mutableStateOf(false) }
    var specsExpanded by rememberSaveable(row.recordNumber) { mutableStateOf(false) }

    /** نسخه‌های هر کتابخانه برای خلاصه‌ی ردیفش: غایب = در حال دریافت، null = دریافت ناموفق */
    val summaries = remember(row.recordNumber) { mutableStateMapOf<String, List<CopyInfo>?>() }
    val scope = rememberCoroutineScope()
    val finder = rememberFinder(row, state.filters)
    val wholeCountry = state.filters.wholeCountry

    fun load() {
        scope.launch {
            launch {
                detailsFailed = false
                runSuspendCatching { SamanplApi.detailsOf(row.recordNumber, row.materialId, state.filters.orgType) }
                    .onSuccess { details = it }
                    .onFailure { detailsFailed = true }
            }
            launch {
                libsFailed = false
                runSuspendCatching {
                    SamanplApi.librariesOf(row.recordNumber, state.filters.ostan, state.filters.city)
                }
                    .onSuccess { libs = it }
                    .onFailure { libsFailed = true }
            }
        }
    }

    /** خلاصه‌ی نسخه‌های یک کتابخانه؛ فقط برای ردیف‌های روی صفحه صدا زده می‌شود و درخواست تکراری نمی‌رود */
    fun prefetchCopies(orgId: String) {
        if (summaries.containsKey(orgId)) return
        scope.launch {
            val result = runSuspendCatching { SamanplApi.copiesOf(row.recordNumber, orgId) }
            summaries[orgId] = result.getOrNull()   // null = ناموفق؛ خودِ شیت کتابخانه «تلاش دوباره» دارد
        }
    }

    LaunchedEffect(row.recordNumber) { load() }
    // در مکان فعلی نیست؟ بی‌درنگ از کل کشور پرس‌وجو می‌شود (یک درخواست) تا پیشنهاد «شهرهای دیگر» آماده باشد
    LaunchedEffect(libs?.size) {
        if (libs?.isEmpty() == true && !wholeCountry && finder.phase == FinderPhase.Idle) finder.start()
    }

    ModalBottomSheet(
        onDismissRequest = { state.closeDetails() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // هدر و نوار ثابت می‌مانند؛ فقط فهرست اسکرول می‌کند و از نصف ارتفاع بیشتر نمی‌شود
            val listMaxHeight = (if (maxHeight.isFinite) maxHeight else LocalConfiguration.current.screenHeightDp.dp) * 0.5f
            val sorted = remember(libs) { libs?.sortedWith(compareBy(PERSIAN_ORDER) { it.name }) }

            Column(Modifier.fillMaxWidth()) {
                BookHeader(
                    row = row,
                    details = details,
                    saved = state.isSaved(row),
                    onToggleSave = { state.toggleBookmark(row) }
                )
                // تا فهرست این مکان نیامده باشد هنوز چیزی برای گفتن نیست (اسکلتون می‌آید)
                if (libsFailed || sorted != null) {
                    if (finder.phase != FinderPhase.Idle) {
                        FinderHeader(wholeCountry, onClose = { finder.reset() })
                    } else {
                        if (!sorted.isNullOrEmpty()) AvailabilityBanner(sorted.size, wholeCountry)
                        FinderEntryButton(wholeCountry) { finder.launch() }
                    }
                }
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = listMaxHeight),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    item(key = "specs") {
                        SpecsExpander(
                            details = details,
                            failed = detailsFailed,
                            expanded = specsExpanded,
                            onToggle = { specsExpanded = !specsExpanded }
                        )
                    }
                    if (finder.phase != FinderPhase.Idle) {
                        finderItems(finder) { state.openLibrary(it) }
                    } else {
                        when {
                            libsFailed -> item(key = "libs-error") {
                                SectionMessage(
                                    Icons.Filled.CloudOff,
                                    "دریافت کتابخانه‌های این مکان ممکن نشد",
                                    retryLabel = "تلاش دوباره",
                                    onRetry = { load() }
                                )
                            }
                            sorted == null -> items(5, key = { "sk$it" }) { SkeletonLibRow() }
                            sorted.isEmpty() -> item(key = "libs-none") {
                                SectionMessage(Icons.Filled.LocalLibrary, "در کتابخانه‌های این مکان موجود نیست")
                            }
                            else -> {
                                item(key = "libs-title") { SectionTitle("کتابخانه‌ها") }
                                items(sorted, key = { it.orgId }) { lib ->
                                    LibraryRow(
                                        lib = lib,
                                        copies = summaries[lib.orgId],
                                        loading = !summaries.containsKey(lib.orgId),
                                        onOpen = { state.openLibrary(lib) },
                                        onVisible = { prefetchCopies(lib.orgId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // سطح دوم: نمای اختصاصی یک کتابخانه، روی شیت کتاب
    state.selectedLib?.let { lib -> LibrarySheet(state, row, lib) }
}

/** هدر: جلد، عنوان، پدیدآور، چند چیپ کوتاه و دکمه‌ی ذخیره */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookHeader(row: BookRow, details: BookDetails?, saved: Boolean, onToggleSave: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        CoverBox(
            title = row.title,
            recordNumber = row.recordNumber,
            modifier = Modifier.width(92.dp),
            height = 132.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (row.creators.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    row.creators,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallTag("سند ${faNum(row.recordNumber)}")
                details?.chips?.forEach { SmallTag(it) }
            }
        }
        // دکمه‌ی ذخیره؛ کلیکش به کارت‌های زیرش نمی‌رسد
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(start = 4.dp)
        ) {
            IconToggleButton(checked = saved, onCheckedChange = { onToggleSave() }) {
                Icon(
                    imageVector = if (saved) Icons.Filled.Bookmark else Icons.Outlined.Bookmark,
                    contentDescription = if (saved) "برداشتن نشان" else "ذخیره‌ی کتاب",
                    tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (saved) "ذخیره شد" else "ذخیره",
                style = MaterialTheme.typography.labelSmall,
                color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** نوار «موجود در N کتابخانه» — بالای فهرست و ثابت */
@Composable
private fun AvailabilityBanner(count: Int, wholeCountry: Boolean) {
    val content = MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.LocalLibrary, contentDescription = null, tint = content)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 1) "موجود در ۱ کتابخانه" else "موجود در ${faNum(count)} کتابخانه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = content
                )
                Text(
                    if (wholeCountry) "در سراسر کشور — لمس هر کتابخانه، نسخه‌های آن را باز می‌کند"
                    else "در مکان انتخاب‌شده — لمس هر کتابخانه، نسخه‌های آن را باز می‌کند",
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.8f)
                )
            }
        }
    }
}

/** یک کتابخانه در فهرست: کاشی رنگی، نام و خلاصه‌ی زنده‌ی نسخه‌ها */
@Composable
internal fun LibraryRow(
    lib: LibraryRef,
    copies: List<CopyInfo>?,
    loading: Boolean,
    onOpen: () -> Unit,
    onVisible: () -> Unit,
) {
    // خلاصه‌ی نسخه‌ها فقط برای ردیف‌هایی گرفته می‌شود که روی صفحه‌اند
    LaunchedEffect(lib.orgId) { onVisible() }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LibraryTile(lib.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lib.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            when {
                copies != null -> Text(
                    copySummary(copies),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (copies.any { it.statusKind == "ok" }) FontWeight.Bold else FontWeight.Normal,
                    color = if (copies.any { it.statusKind == "ok" }) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                loading -> ShimmerBox(Modifier.width(120.dp).height(12.dp))
                else -> Text(
                    "برای دیدن نسخه‌ها لمس کنید",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** «مشخصات کامل کتاب» — پیش‌فرض جمع‌شده تا فهرست کتابخانه‌ها همان بالا دیده شود */
@Composable
private fun SpecsExpander(details: BookDetails?, failed: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "مشخصات کامل کتاب",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(Modifier.padding(bottom = 8.dp)) {
                when {
                    failed -> Text(
                        "دریافت مشخصات ممکن نشد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    details == null -> Text(
                        "در حال دریافت…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    details.rows.isEmpty() -> Text(
                        "مشخصات بیشتری برای این کتاب ثبت نشده است",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> details.rows.forEach { (label, value) ->
                        InfoRow(label, value)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

/** ردیف جای‌نگه‌دار تا فهرست کتابخانه‌ها برسد */
@Composable
private fun SkeletonLibRow() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 7.dp)) {
        ShimmerBox(Modifier.size(40.dp), shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            ShimmerBox(Modifier.width(150.dp).height(16.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerBox(Modifier.width(90.dp).height(12.dp))
        }
    }
}
