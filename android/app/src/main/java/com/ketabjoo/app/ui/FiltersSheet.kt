package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ketabjoo.app.data.normalizeQuery
import com.ketabjoo.app.model.DropdownItem

private val matchOptions = listOf(
    DropdownItem("like", "شامل باشد"),
    DropdownItem("not like", "شامل نباشد")
)

private val orderOptions = listOf(
    DropdownItem("onvan_a", "عنوان — صعودی"),
    DropdownItem("onvan_d", "عنوان — نزولی"),
    DropdownItem("author_a", "نویسنده — صعودی"),
    DropdownItem("author_d", "نویسنده — نزولی"),
    DropdownItem("publisher_a", "ناشر — صعودی"),
    DropdownItem("publisher_d", "ناشر — نزولی"),
    DropdownItem("Pyear_a", "سال نشر — صعودی"),
    DropdownItem("Pyear_d", "سال نشر — نزولی")
)

/** از این تعداد به بالا، پنجره‌ی انتخاب کادر جستجوی نام دارد */
private const val SEARCHABLE_FROM = 10

/**
 * فیلترهای جستجو. تغییرها روی پیش‌نویس است و فقط با «اعمال» در جستجو اثر می‌کند؛
 * بستن شیت بدون اعمال همه‌چیز را به حالت قبل برمی‌گرداند.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersSheet(state: AppState) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { state.dismissFilters() },
        sheetState = sheetState
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Text(
                "فیلترهای جستجو",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))

            FilterRow("نوع کتابخانه", state.draft.orgType, state.orgTypes) { state.setDraft("orgType", it) }
            FilterRow("استان", state.draft.ostan, state.ostans, state.metaLoading["ostans"] == true) { state.setDraft("ostan", it) }
            FilterRow("شهر", state.draft.city, state.cities, state.metaLoading["cities"] == true) { state.setDraft("city", it) }
            FilterRow("کتابخانه", state.draft.lib, state.libs, state.metaLoading["libs"] == true) { state.setDraft("lib", it) }
            FilterRow("زبان", state.draft.lang, state.langs) { state.setDraft("lang", it) }
            FilterRow("نوع ماده", state.draft.mat, state.mats) { state.setDraft("mat", it) }
            FilterRow("جستجو در", state.draft.field, state.fields, state.metaLoading["fields"] == true) { state.setDraft("field", it) }
            FilterRow("نوع تطبیق", state.draft.match, matchOptions) { state.setDraft("match", it) }
            FilterRow("نوع ترتیب", state.draft.order, orderOptions) { state.setDraft("order", it) }

            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { state.resetDraft() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("پیش‌فرض")
                }
                Button(
                    onClick = { state.applyFilters() },
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                ) {
                    Text(
                        if (state.query.isNotBlank() || state.lastQuery.isNotBlank()) "اعمال و جستجو" else "اعمال",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** یک ردیف «نام فیلتر: مقدار فعلی»؛ لمسش پنجره‌ی انتخاب را باز می‌کند */
@Composable
private fun FilterRow(label: String, current: String, options: List<DropdownItem>, loading: Boolean = false, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val cur = options.firstOrNull { it.id == current }

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !loading) { open = true }
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                // تا رسیدن لیست تازه، مقدار قبلی روشن‌تر دیده می‌شود که «در حال به‌روزرسانی» است
                if (loading) "در حال دریافت…" else (cur?.name ?: current),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.2f)
            )
            if (loading) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    if (open) {
        PickDialog(
            title = label,
            options = options,
            current = current,
            onDismiss = { open = false },
            onPick = {
                onPick(it)
                open = false
            }
        )
    }
}

/** پنجره‌ی انتخاب یک مقدار؛ برای فهرست‌های بلند (مثل کتابخانه‌های یک شهر) کادر جستجو دارد */
@Composable
private fun PickDialog(
    title: String,
    options: List<DropdownItem>,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var q by rememberSaveable { mutableStateOf("") }
    val needle = normalizeQuery(q)
    val shown = if (needle.isEmpty()) options else options.filter { normalizeQuery(it.name).contains(needle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (options.size >= SEARCHABLE_FROM) {
                    OutlinedTextField(
                        value = q,
                        onValueChange = { q = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("جستجو…", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        keyboardOptions = KeyboardOptions.Default,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (shown.isEmpty()) {
                        Text(
                            "موردی پیدا نشد",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    shown.forEach { o ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(o.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = o.id == current, onClick = { onPick(o.id) })
                            Spacer(Modifier.width(6.dp))
                            Text(o.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
