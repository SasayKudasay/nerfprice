package dev.ars.egsfreebies

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ars.egsfreebies.ui.EgsFreebiesScreen
import dev.ars.egsfreebies.ui.EgsFreebiesTheme
import dev.ars.egsfreebies.ui.EgsViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: EgsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EgsFreebiesTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    EgsFreebiesScreen(
                        state = state,
                        onRefresh = viewModel::refresh,
                        onFreebieNotificationsChange = viewModel::setFreebieNotifications,
                        onDiscountNotificationsChange = viewModel::setDiscountNotifications,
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
