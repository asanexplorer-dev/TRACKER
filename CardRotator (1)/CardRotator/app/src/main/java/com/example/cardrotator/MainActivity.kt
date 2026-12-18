package com.example.cardrotator

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cardrotator.ui.CardRotatorTheme
import com.example.cardrotator.ui.CardViewModel
import com.example.cardrotator.ui.ImportDialogs
import com.example.cardrotator.ui.HistoryScreen
import com.example.cardrotator.ui.ManageScreen
import com.example.cardrotator.ui.RotationScreen
import com.example.cardrotator.ui.TodayScreen
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { CardRotatorTheme { AppRoot() } }
    }

    override fun onResume() {
        super.onResume()
        // Max brightness while the app is in front; the system restores it when we leave.
        val lp = window.attributes
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        window.attributes = lp
    }
}

private enum class Screen { Home, Today, Manage, History }

@Composable
private fun AppRoot(vm: CardViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var historyCardId by rememberSaveable { mutableLongStateOf(0L) }

    // "Today" is recomputed from the clock on every resume...
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshToday() }
    // ...and at local midnight if the app happens to stay open across it.
    LaunchedEffect(Unit) {
        while (true) {
            val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(0) + 500)
            vm.refreshToday()
        }
    }

    BackHandler(enabled = screen != Screen.Home) {
        screen = if (screen == Screen.History) Screen.Manage else Screen.Home
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding()) {
            when (screen) {
                Screen.Home -> RotationScreen(
                    vm,
                    onOpenManage = { screen = Screen.Manage },
                    onOpenToday = { screen = Screen.Today },
                )
                Screen.Today -> TodayScreen(vm, onBack = { screen = Screen.Home })
                Screen.Manage -> ManageScreen(
                    vm,
                    onBack = { screen = Screen.Home },
                    onHistory = { id -> historyCardId = id; screen = Screen.History },
                )
                Screen.History -> HistoryScreen(vm, historyCardId, onBack = { screen = Screen.Manage })
            }
            // Import progress/results are global so "Add" works from any screen.
            ImportDialogs(vm)
        }
    }
}
