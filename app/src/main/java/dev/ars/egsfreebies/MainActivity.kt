package dev.ars.egsfreebies

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ars.egsfreebies.data.ThemeMode
import dev.ars.egsfreebies.ui.EgsFreebiesScreen
import dev.ars.egsfreebies.ui.EgsFreebiesTheme
import dev.ars.egsfreebies.ui.EgsViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: EgsViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Loc.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                )
            }
            EgsFreebiesTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    EgsFreebiesScreen(
                        state = state,
                        updateState = updateState,
                        onRefresh = { viewModel.refresh() },
                        onLoadMoreDiscounts = viewModel::loadMoreDiscounts,
                        onCheckForUpdates = viewModel::checkForUpdates,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onCancelDownload = viewModel::cancelDownload,
                        onFreebieNotificationsChange = viewModel::setFreebieNotifications,
                        onDiscountNotificationsChange = viewModel::setDiscountNotifications,
                        onStoreNotificationsChange = viewModel::setStoreNotifications,
                        onRegionChange = viewModel::setRegionOverride,
                        onCurrencyChange = viewModel::setCurrencyOverride,
                        onLanguageChange = { language ->
                            if (language != state.language) {
                                viewModel.setLanguage(language)
                                recreate()
                            }
                        },
                        onThemeModeChange = viewModel::setThemeMode,
                        onIconVariantChange = viewModel::setIconVariant,
                        onCompactModeChange = viewModel::setCompactMode,
                        onIntervalChange = viewModel::setCheckIntervalHours,
                        onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
                        onQuietStartChange = viewModel::setQuietStart,
                        onQuietEndChange = viewModel::setQuietEnd,
                        onCheckNow = viewModel::checkNow,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refreshIfStale()
    }
}
