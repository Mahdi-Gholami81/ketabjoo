package com.ketabjoo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ketabjoo.app.api.SamanplApi
import com.ketabjoo.app.model.BookRow
import com.ketabjoo.app.model.CopyInfo
import com.ketabjoo.app.model.LibraryRef
import kotlinx.coroutines.launch

/**
 * جزئیات کتاب در یک کتابخانه (سطح دوم): آمار وضعیت نسخه‌ها، «جای کتاب در قفسه» و کارت هر نسخه.
 * روی شیت کتاب باز می‌شود؛ با بستنش شیت کتاب سر جایش است.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySheet(state: AppState, row: BookRow, lib: LibraryRef) {
    var copies by remember(row.recordNumber, lib.orgId) { mutableStateOf<List<CopyInfo>?>(null) }
    var failed by remember(row.recordNumber, lib.orgId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            failed = false
            runSuspendCatching { SamanplApi.copiesOf(row.recordNumber, lib.orgId) }
                .onSuccess { copies = it }
                .onFailure { failed = true }
        }
    }

    LaunchedEffect(row.recordNumber, lib.orgId) { load() }

    ModalBottomSheet(
        onDismissRequest = { state.closeLibrary() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        val list = copies
        LazyColumn(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
                LibraryHeader(lib.name, bookTitle = row.title, onClose = { state.closeLibrary() })
            }
            when {
                failed -> item(key = "error") {
                    SectionMessage(
                        Icons.Filled.CloudOff,
                        "دریافت نسخه‌ها ممکن نشد",
                        retryLabel = "تلاش دوباره",
                        onRetry = { load() }
                    )
                }
                list == null -> items(3, key = { "skeleton$it" }) { index ->
                    ShimmerBox(
                        Modifier
                            .fillMaxWidth()
                            .height(if (index == 0) 76.dp else 96.dp),
                        shape = RoundedCornerShape(16.dp)
                    )
                }
                list.isEmpty() -> item(key = "empty") {
                    SectionMessage(
                        Icons.AutoMirrored.Filled.MenuBook,
                        "نسخه‌ای از این کتاب برای این کتابخانه ثبت نشده است"
                    )
                }
                else -> {
                    item(key = "stats") { CopyStats(list) }
                    if (list.any { it.section.isNotBlank() || it.rade.isNotBlank() || it.ctrlNo.isNotBlank() || it.shelf.isNotBlank() }) {
                        item(key = "find") { FindItCard(list) }
                    }
                    item(key = "copies-title") { SectionTitle("نسخه‌ها (${faNum(list.size)})") }
                    items(list) { copy -> CopyCard(copy) }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(libName: String, bookTitle: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LibraryTile(libName, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                libName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                bookTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "بستن")
        }
    }
}

/** آمار وضعیت نسخه‌ها: کل، قابل امانت، غیرقابل امانت و مفقود */
@Composable
private fun CopyStats(copies: List<CopyInfo>) {
    val colors = copyColors()
    val ok = copies.count { it.statusKind == "ok" }
    val ref = copies.count { it.statusKind == "ref" }
    val gone = copies.count { it.statusKind == "gone" }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            faNum(copies.size), "نسخه",
            MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer,
            Modifier.weight(1f)
        )
        StatTile(faNum(ok), "قابل امانت", colors.okContainer, colors.onOk, Modifier.weight(1f))
        StatTile(faNum(ref), "غیرقابل امانت", colors.refContainer, colors.onRef, Modifier.weight(1f))
        StatTile(faNum(gone), "مفقود", colors.goneContainer, colors.onGone, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(value: String, label: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = container) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = content
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** «جای کتاب در قفسه»: بخش، رده‌بندی، شماره‌ی کنترل و قفسه — مقادیر تکراری یک بار نشان داده می‌شوند */
@Composable
private fun FindItCard(copies: List<CopyInfo>) {
    fun distinct(key: (CopyInfo) -> String) = copies.map(key).filter { it.isNotBlank() }.distinct()
    val sections = distinct { it.section }
    val rades = distinct { it.rade }
    val ctrls = distinct { it.ctrlNo }
    val shelves = distinct { it.shelf }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "جای کتاب در قفسه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            FindItLine("بخش", sections)
            FindItLine("رده‌بندی", rades)
            FindItLine("شماره‌ی کنترل", ctrls)
            FindItLine("قفسه", shelves)
        }
    }
}

@Composable
private fun FindItLine(label: String, values: List<String>) {
    if (values.isEmpty()) return
    CopyLine(label, values.joinToString("، "))
}
