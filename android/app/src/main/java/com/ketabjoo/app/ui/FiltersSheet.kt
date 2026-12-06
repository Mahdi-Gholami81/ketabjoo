package com.ketabjoo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersSheet(state: AppState) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { state.showFilters = false },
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

            FilterRow("نوع کتابخانه", state.filters.orgType, state.orgTypes) { state.setOrgType(it) }
            FilterRow("استان", state.filters.ostan, state.ostans) { state.setOstan(it) }
            FilterRow("شهر", state.filters.city, state.cities) { state.setCity(it) }
            FilterRow("کتابخانه", state.filters.lib, state.libs) { state.setFilter("lib", it) }
            FilterRow("زبان", state.filters.lang, state.langs) { state.setFilter("lang", it) }
            FilterRow("نوع ماده", state.filters.mat, state.mats) { state.setFilter("mat", it) }
            FilterRow("جستجو در", state.filters.field, state.fields) { state.setFilter("field", it) }
            FilterRow("نوع تطبیق", state.filters.match, matchOptions) { state.setFilter("match", it) }
            FilterRow("نوع ترتیب", state.filters.order, orderOptions) { state.setFilter("order", it) }

            Spacer(Modifier.padding(6.dp))
            Button(
                onClick = {
                    state.showFilters = false
                    state.runSearch(1)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text("اعمال و جستجو", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FilterRow(label: String, current: String, options: List<DropdownItem>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cur = options.firstOrNull { it.id == current }

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                cur?.name ?: current,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.2f)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    options.forEach { o ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick(o.id)
                                    open = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = o.id == current, onClick = {
                                onPick(o.id)
                                open = false
                            })
                            Spacer(Modifier.width(6.dp))
                            Text(o.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("بستن") }
            }
        )
    }
}
