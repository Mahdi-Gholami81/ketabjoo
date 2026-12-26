package com.ketabjoo.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ketabjoo.app.data.hasCustomFilters
import com.ketabjoo.app.data.showsRecentHistory

/**
 * کادر جستجوی مشترک خانه و نتایج: فوکوس، پیشنهادها، کلید جستجو و دکمه‌ی بازگشت را یک‌جا مدیریت می‌کند.
 * وقتی کادر فوکوس دارد پیشنهادها دیده می‌شوند؛ [submit] جستجو را اجرا و کیبورد و پیشنهادها را می‌بندد.
 */
class SearchBox(
    val state: AppState,
    private val focusManager: FocusManager,
    private val keyboard: SoftwareKeyboardController?,
) {
    val interaction = MutableInteractionSource()

    /** کادر جستجو — برای برگرداندن فوکوس بعد از پاک کردن متن */
    val focusRequester = FocusRequester()

    var focused by mutableStateOf(false)

    /** پیشنهادهای زیر کادر؛ خالی یعنی چیزی برای نشان دادن نیست */
    val suggestions: List<String>
        get() = if (focused) state.suggestions() else emptyList()

    /** تاریخچه (به‌جای تطبیق‌ها) نشان داده می‌شود: کادر خالی است یا هنوز همان متنِ آخرین جستجو در آن است */
    val showingRecent: Boolean
        get() = showsRecentHistory(state.query, state.lastQuery)

    fun dismiss() {
        focusManager.clearFocus()
    }

    fun submit() {
        dismiss()
        keyboard?.hide()
        state.submitSearch()
    }

    fun pick(query: String) {
        state.query = query
        submit()
    }

    /** متن کادر را پاک می‌کند و فوکوس همان‌جا می‌ماند تا کاربر بی‌درنگ چیز تازه‌ای بنویسد */
    fun clear() {
        state.query = ""
        focusRequester.requestFocus()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberSearchBox(state: AppState): SearchBox {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val box = remember(state) { SearchBox(state, focusManager, keyboard) }
    box.focused = box.interaction.collectIsFocusedAsState().value

    // با کیبوردِ باز، بازگشت اول کیبورد را می‌بندد (کار خودِ سیستم)؛ بعدش پیشنهادها و بعد صفحه
    val imeVisible = WindowInsets.isImeVisible
    BackHandler(enabled = box.focused && box.suggestions.isNotEmpty() && !imeVisible) { box.dismiss() }

    return box
}

/**
 * کادر جستجو: بدون راهنمایی اضافه، فقط «نام کتاب…».
 * در انتهای کادر (سمت چپ در راست‌به‌چپ): دکمه‌ی پاک‌کردن — فقط وقتی متنی هست — و کنترل یکپارچه‌ی
 * جستجو + تنظیمات پیشرفته. هر دو در یک ردیف می‌نشینند تا روی هم نیفتند.
 */
@Composable
fun SearchField(
    box: SearchBox,
    modifier: Modifier = Modifier,
) {
    val state = box.state
    OutlinedTextField(
        value = state.query,
        onValueChange = { state.query = it },
        modifier = modifier.focusRequester(box.focusRequester),
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text("نام کتاب…", style = MaterialTheme.typography.bodyMedium) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { box.clear() }) {
                        Icon(Icons.Filled.Close, contentDescription = "پاک کردن", modifier = Modifier.size(20.dp))
                    }
                }
                SearchFilterButton(
                    onSearch = { box.submit() },
                    onFilters = {
                        box.dismiss()
                        state.openFilters()
                    },
                    modifier = Modifier.width(92.dp),
                    compact = true,
                    filtersActive = hasCustomFilters(state.filters),
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { box.submit() }),
        interactionSource = box.interaction,
    )
}

/**
 * پیشنهادهای زیر کادر جستجو: وقتی کادر خالی است عنوان «جستجوهای اخیر»، «پاک کردن» و دکمه‌ی حذف هر مورد را دارد.
 */
@Composable
fun SearchSuggestions(box: SearchBox, modifier: Modifier = Modifier) {
    val state = box.state
    val recent = box.showingRecent
    Column(modifier) {
        if (recent) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "جستجوهای اخیر",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { state.clearRecent() },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text("پاک کردن") }
            }
        }
        box.suggestions.forEach { query ->
            SuggestionRow(
                query = query,
                removable = recent,
                onPick = { box.pick(query) },
                onRemove = { state.removeRecent(query) }
            )
        }
    }
}

@Composable
private fun SuggestionRow(
    query: String,
    removable: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPick)
            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = if (removable) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            query,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp)
        )
        if (removable) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "حذف از تاریخچه",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
