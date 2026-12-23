package dev.ars.egsfreebies.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ars.egsfreebies.data.Dates
import dev.ars.egsfreebies.data.EpicDiscount
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.SettingsStore
import dev.ars.egsfreebies.data.SteamItem
import dev.ars.egsfreebies.data.StoresRepository
import dev.ars.egsfreebies.notifications.NotificationScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class EgsUiState(
    val loaded: Boolean = false,
    val refreshing: Boolean = false,
    val current: List<Freebie> = emptyList(),
    val upcoming: List<Freebie> = emptyList(),
    val epicDiscounts: List<EpicDiscount> = emptyList(),
    val steamFree: List<SteamItem> = emptyList(),
    val steamDiscounts: List<SteamItem> = emptyList(),
    val epicFreebiesError: String? = null,
    val epicDiscountsError: String? = null,
    val steamFreeError: String? = null,
    val steamDiscountsError: String? = null,
    val updatedText: String? = null,
    val lastUpdatedMillis: Long? = null,
    val freebieNotificationsEnabled: Boolean = false,
    val discountNotificationsEnabled: Boolean = false,
) {
    val initialLoading: Boolean get() = refreshing && !loaded
}

class EgsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StoresRepository()
    private val settings = SettingsStore(application)
    private val _state = MutableStateFlow(EgsUiState())
    val state: StateFlow<EgsUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null

    init {
        _state.update {
            it.copy(
                freebieNotificationsEnabled = settings.freebieNotificationsEnabled,
                discountNotificationsEnabled = settings.discountNotificationsEnabled,
            )
        }
        NotificationScheduler.sync(application)
        refresh()
    }

    fun refreshIfStale() {
        val current = _state.value
        if (refreshJob?.isActive == true || !current.loaded) return
        val last = current.lastUpdatedMillis ?: 0L
        if (System.currentTimeMillis() - last >= STALE_AFTER_MS) refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            try {
                val snapshot = repository.fetchAll()
                val now = Instant.now()
                val updatedText = Dates.format(now, now)
                val nowMillis = System.currentTimeMillis()
                _state.update { old ->
                    old.copy(
                        loaded = true,
                        refreshing = false,
                        current = if (snapshot.epicFreebiesError == null) snapshot.current else old.current,
                        upcoming = if (snapshot.epicFreebiesError == null) snapshot.upcoming else old.upcoming,
                        epicDiscounts = if (snapshot.epicDiscountsError == null) snapshot.epicDiscounts else old.epicDiscounts,
                        steamFree = if (snapshot.steamFreeError == null) snapshot.steamFree else old.steamFree,
                        steamDiscounts = if (snapshot.steamDiscountsError == null) snapshot.steamDiscounts else old.steamDiscounts,
                        epicFreebiesError = snapshot.epicFreebiesError,
                        epicDiscountsError = snapshot.epicDiscountsError,
                        steamFreeError = snapshot.steamFreeError,
                        steamDiscountsError = snapshot.steamDiscountsError,
                        updatedText = if (snapshot.hasAnySuccess) updatedText else old.updatedText,
                        lastUpdatedMillis = if (snapshot.hasAnySuccess) nowMillis else old.lastUpdatedMillis,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loaded = true, refreshing = false) }
            }
        }
    }

    fun setFreebieNotifications(enabled: Boolean) {
        settings.freebieNotificationsEnabled = enabled
        _state.update { it.copy(freebieNotificationsEnabled = enabled) }
        NotificationScheduler.sync(getApplication(), checkNow = enabled)
    }

    fun setDiscountNotifications(enabled: Boolean) {
        settings.discountNotificationsEnabled = enabled
        _state.update { it.copy(discountNotificationsEnabled = enabled) }
        NotificationScheduler.sync(getApplication(), checkNow = enabled)
    }

    companion object {
        private const val STALE_AFTER_MS = 5 * 60 * 1000L
    }
}
