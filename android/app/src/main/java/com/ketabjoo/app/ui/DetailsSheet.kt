package com.ketabjoo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.CopyInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailsSheet(state: AppState, row: BookRow) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()

    var details by remember(row.recordNumber) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var libs by remember(row.recordNumber) { mutableStateOf<List<com.ketabjoo.app.model.LibraryRef>>(emptyList()) }
    var libsLoading by remember(row.recordNumber) { mutableStateOf(true) }
    var libsError by remember(row.recordNumber) { mutableStateOf(false) }
    var openOrg by remember(row.recordNumber) { mutableStateOf<String?>(null) }
    var openOrgName by remember(row.recordNumber) { mutableStateOf("") }
    var copies by remember(row.recordNumber) { mutableStateOf<Map<String, List<CopyInfo>>>(emptyMap()) }
    var copiesLoading by remember(row.recordNumber) { mutableStateOf(false) }

    LaunchedEffect(row.recordNumber) {
        withContext(Dispatchers.IO) {
            details = runCatching {
                SamanplApi.detailsOf(row.recordNumber, row.materialId, state.filters.orgType)
            }.getOrDefault(emptyList())
            libs = runCatching {
                SamanplApi.librariesOf(row.recordNumber, state.filters.ostan, state.filters.city)
            }.getOrDefault(emptyList())
        }
        libsLoading = false
    }

    fun loadCopies(orgId: String) {
        scope.launch {
            copiesLoading = true
            try {
                val list = withContext(Dispatchers.IO) { SamanplApi.copiesOf(row.recordNumber, orgId) }
                copies = copies + (orgId to list)
            } catch (_: Exception) {
                copies = copies + (orgId to emptyList())
            } finally {
                copiesLoading = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { state.closeDetails() },
        sheetState = sheetState
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            // سربرگ: جلد + عنوان
            Row {
                CoverBox(
                    title = row.title,
                    recordNumber = row.recordNumber,
                    modifier = Modifier.width(96.dp),
                    height = 138.dp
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
                        Text(
                            row.creators,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            "شماره‌ی سند: ${faNum(row.recordNumber)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // مشخصات کتاب‌شناختی
            if (details.isNotEmpty()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    details.forEach { (label, value) ->
                        InfoRow(label, value)
                        HorizontalDividerThin()
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // کتابخانه‌های نگهدارنده
            Text("موجودیت در کتابخانه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            when {
                libsLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("در حال دریافت کتابخانه‌ها…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                libs.isEmpty() -> Text(
                    "در کتابخانه‌های انتخاب‌شده موجود نیست.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        libs.forEach { lib ->
                            FilterChip(
                                selected = openOrg == lib.orgId,
                                onClick = {
                                    if (openOrg == lib.orgId) {
                                        openOrg = null
                                    } else {
                                        openOrg = lib.orgId
                                        openOrgName = lib.name
                                        if (copies[lib.orgId] == null) loadCopies(lib.orgId)
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.LocalLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                                    )
                                },
                                label = { Text(lib.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "برای دیدن نسخه‌ها، روی نام کتابخانه لمس کنید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    openOrg?.let { org ->
                        Spacer(Modifier.height(10.dp))
                        when {
                            copiesLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("در حال دریافت نسخه‌ها…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            else -> {
                                val list = copies[org]
                                if (list == null || list.isEmpty()) {
                                    Text(
                                        "نسخه‌ای برای این کتابخانه ثبت نشده است.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        "نسخه‌های «$openOrgName» (${faNum(list.size)} نسخه)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    list.forEach { copy -> CopyCard(copy) }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun HorizontalDividerThin() {
    Spacer(Modifier.height(2.dp))
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
    Spacer(Modifier.height(2.dp))
}

/** کارت نسخه با رنگ وضعیت — دقیقاً مثل راهنمای خود سامانه */
@Composable
private fun CopyCard(copy: CopyInfo) {
    val colors = copyColors()
    val kind = copy.statusKind
    val stripe = colors.stripe(kind)
    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.6.dp, stripe),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = stripe.copy(alpha = 0.07f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Surface(shape = RoundedCornerShape(999.dp), color = colors.container(kind)) {
                Text(
                    copy.statusLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.label(kind)
                )
            }
            Spacer(Modifier.height(4.dp))
            CopyLine("بخش", copy.section)
            CopyLine("شماره‌ی کنترل", copy.ctrlNo)
            if (copy.rade.isNotEmpty()) CopyLine("رده", copy.rade)
            if (copy.volume.isNotEmpty()) CopyLine("جلد", copy.volume)
            CopyLine("شماره‌ی ثبت", copy.regNo)
            CopyLine("بارکد", copy.barcode)
        }
    }
}

@Composable
private fun CopyLine(label: String, value: String) {
    if (value.isBlank()) return
    Text(
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            ) { append(label + ": ") }
            // LTR isolate — بارکدها و اعداد لاتین را از متن فارسی جدا و مرتب نگه می‌دارد
            append("\u2066" + value + "\u2069")
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
