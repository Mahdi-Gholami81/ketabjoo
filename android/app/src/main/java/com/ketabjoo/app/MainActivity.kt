package com.ketabjoo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.ketabjoo.app.ui.AppState
import com.ketabjoo.app.ui.DetailsSheet
import com.ketabjoo.app.ui.FiltersSheet
import com.ketabjoo.app.ui.HomeScreen
import com.ketabjoo.app.ui.KetabjooTheme
import com.ketabjoo.app.ui.ResultsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialQuery = intent?.getStringExtra("query")
        setContent {
            KetabjooTheme {
                val scope = rememberCoroutineScope()
                val state = remember { AppState(scope) }
                LaunchedEffect(Unit) {
                    state.loadMeta()
                    if (!initialQuery.isNullOrBlank()) {
                        state.query = initialQuery
                        state.runSearch(1)
                    }
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!state.searchMode) {
                        HomeScreen(state)
                    } else {
                        ResultsScreen(state)
                    }
                    if (state.showFilters) FiltersSheet(state)
                    state.selected?.let { row -> DetailsSheet(state, row) }
                }
            }
        }
    }
}
