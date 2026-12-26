package com.ketabjoo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ketabjoo.app.ui.AboutSheet
import com.ketabjoo.app.ui.AppState
import com.ketabjoo.app.ui.DetailsSheet
import com.ketabjoo.app.ui.FiltersSheet
import com.ketabjoo.app.ui.HomeScreen
import com.ketabjoo.app.ui.KetabjooTheme
import com.ketabjoo.app.ui.ResultsScreen
import com.ketabjoo.app.ui.SavedScreen
import com.ketabjoo.app.ui.Screen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // اپ فارسی است: چیدمان همیشه راست‌به‌چپ، حتی روی گوشی‌ای که زبانش انگلیسی است.
            // شیت‌ها و پنجره‌ها همین جهت را از این‌جا به ارث می‌برند
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KetabjooTheme {
                    // ViewModel از چرخش گوشی جان سالم به در می‌برد
                    val state: AppState = viewModel()
                    BackHandler(enabled = state.screen != Screen.Home) { state.goHome() }

                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                            when (state.screen) {
                                Screen.Home -> HomeScreen(state)
                                Screen.Results -> ResultsScreen(state)
                                Screen.Saved -> SavedScreen(state)
                            }
                            SnackbarHost(state.snackbar, Modifier.align(Alignment.BottomCenter))
                        }
                        if (state.showFilters) FiltersSheet(state)
                        if (state.showAbout) AboutSheet(state)
                        state.selected?.let { row -> DetailsSheet(state, row) }
                    }
                }
            }
        }
    }
}
