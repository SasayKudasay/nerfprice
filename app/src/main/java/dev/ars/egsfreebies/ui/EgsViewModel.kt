package dev.ars.egsfreebies.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ars.egsfreebies.data.Currencies
import dev.ars.egsfreebies.data.DataCache
import dev.ars.egsfreebies.data.Dates
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.ExchangeRates
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.PriceConverter
import dev.ars.egsfreebies.data.RegionSelection
import dev.ars.egsfreebies.data.SettingsStore
import dev.ars.egsfreebies.data.StoreId
import dev.ars.egsfreebies.data.StoreRegion
import dev.ars.egsfreebies.data.StoresRepository
import dev.ars.egsfreebies.data.ThemeMode
import dev.ars.egsfreebies.data.IconVariant
import dev.ars.egsfreebies.notifications.NotificationScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.Locale

data class EgsUiState(
    val loaded: Boolean = false,
    val refreshing: Boolean = false,
    val current: List<Freebie> = emptyList(),
    val upcoming: List<Freebie> = emptyList(),
    val primeCurrent: List<Freebie> = emptyList(),
    val primeUpcoming: List<Freebie> = emptyList(),
    val epicDiscounts: List<Deal> = emptyList(),
    val steamFree: List<Deal> = emptyList(),
    val steamDiscounts: List<Deal> = emptyList(),
    val gogFree: List<Deal> = emptyList(),
    val gogDiscounts: List<Deal> = emptyList(),
    val humbleDiscounts: List<Deal> = emptyList(),
    val epicFreebiesError: String? = null,
    val primeFreebiesError: String? = null,
    val epicDiscountsError: String? = null,
    val steamFreeError: String? = null,
    val steamDiscountsError: String? = null,
    val gogFreeError: String? = null,
    val gogDiscountsError: String? = null,
    val humbleDiscountsError: String? = null,
    val updatedText: String? = null,
    val lastUpdatedMillis: Long? = null,
    val region: RegionSelection? = null,
    val regionOverride: String? = null,
    val currencyOverride: String? = null,
    val autoCountryCode: String? = null,
    val conversionNotice: String? = null,
    val freebieNotificationsEnabled: Boolean = false,
    val discountNotificationsEnabled: Boolean = false,
    val storeNotifications: Map<StoreId, Boolean> = StoreId.entries.associateWith { true },
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val iconVariant: IconVariant = IconVariant.GRAPHITE,
    val compactMode: Boolean = false,
    val intervalHours: Int = SettingsStore.DEFAULT_INTERVAL_HOURS,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = SettingsStore.DEFAULT_QUIET_START,
    val quietEndMinutes: Int = SettingsStore.DEFAULT_QUIET_END,
) {
    val initialLoading: Boolean get() = refreshing && !loaded

    /** Все временные раздачи, которые идут прямо сейчас. */
    val timedCurrent: List<Freebie> get() = current + primeCurrent
}

class EgsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StoresRepository()
    private val settings = SettingsStore(application)
    private val _state = MutableStateFlow(EgsUiState())
    val state: StateFlow<EgsUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null
    private var refreshGeneration = 0

    init {
        _state.update {
            it.copy(
                regionOverride = settings.regionOverride,
                currencyOverride = settings.currencyOverride,
                freebieNotificationsEnabled = settings.freebieNotificationsEnabled,
                discountNotificationsEnabled = settings.discountNotificationsEnabled,
                storeNotifications = settings.storeNotificationsSnapshot(),
                themeMode = settings.themeMode,
                iconVariant = settings.iconVariant,
                compactMode = settings.compactMode,
                intervalHours = settings.checkIntervalHours,
                quietHoursEnabled = settings.quietHoursEnabled,
                quietStartMinutes = settings.quietStartMinutes,
                quietEndMinutes = settings.quietEndMinutes,
            )
        }
        NotificationScheduler.sync(application)
        viewModelScope.launch {
            val auto = StoreRegion.autoCountryCode()
            _state.update { it.copy(autoCountryCode = auto) }
        }
        refresh()
    }

    fun refreshIfStale() {
        val current = _state.value
        if (refreshJob?.isActive == true || !current.loaded) return
        val last = current.lastUpdatedMillis ?: 0L
        if (System.currentTimeMillis() - last >= STALE_AFTER_MS) refresh()
    }

    fun refresh(force: Boolean = false) {
        if (refreshJob?.isActive == true && !force) return
        if (force) refreshJob?.cancel()
        val generation = ++refreshGeneration
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            try {
                val regionOverride = settings.regionOverride
                val targetCurrency = settings.currencyOverride
                val region = StoreRegion.resolve(regionOverride)
                if (generation != refreshGeneration) return@launch
                _state.update { old ->
                    if (old.region == region) old else old.copy(region = region)
                }
                val rates = if (targetCurrency != null) {
                    ExchangeRates.load(getApplication())
                } else {
                    null
                }
                if (generation != refreshGeneration) return@launch
                val rawSnapshot = repository.fetchAll(region)
                if (generation != refreshGeneration) return@launch
                val snapshot = PriceConverter.convertSnapshot(rawSnapshot, targetCurrency, rates)
                val conversionFailed = targetCurrency != null &&
                    (rates == null || rates[targetCurrency] == null)
                val conversionNotice = if (conversionFailed) {
                    "Не удалось загрузить курсы валют — цены показаны в валюте магазинов."
                } else {
                    null
                }
                val now = Instant.now()
                val updatedText = Dates.format(now, now)
                val nowMillis = System.currentTimeMillis()
                _state.update { old ->
                    old.copy(
                        loaded = true,
                        refreshing = false,
                        region = region,
                        regionOverride = regionOverride,
                        currencyOverride = targetCurrency,
                        conversionNotice = conversionNotice,
                        current = if (snapshot.epicFreebiesError == null) snapshot.current else old.current,
                        upcoming = if (snapshot.epicFreebiesError == null) snapshot.upcoming else old.upcoming,
                        primeCurrent = if (snapshot.primeFreebiesError == null) snapshot.primeCurrent else old.primeCurrent,
                        primeUpcoming = if (snapshot.primeFreebiesError == null) snapshot.primeUpcoming else old.primeUpcoming,
                        epicDiscounts = if (snapshot.epicDiscountsError == null) snapshot.epicDiscounts else old.epicDiscounts,
                        steamFree = if (snapshot.steamFreeError == null) snapshot.steamFree else old.steamFree,
                        steamDiscounts = if (snapshot.steamDiscountsError == null) snapshot.steamDiscounts else old.steamDiscounts,
                        gogFree = if (snapshot.gogFreeError == null) snapshot.gogFree else old.gogFree,
                        gogDiscounts = if (snapshot.gogDiscountsError == null) snapshot.gogDiscounts else old.gogDiscounts,
                        humbleDiscounts = if (snapshot.humbleDiscountsError == null) snapshot.humbleDiscounts else old.humbleDiscounts,
                        epicFreebiesError = snapshot.epicFreebiesError,
                        primeFreebiesError = snapshot.primeFreebiesError,
                        epicDiscountsError = snapshot.epicDiscountsError,
                        steamFreeError = snapshot.steamFreeError,
                        steamDiscountsError = snapshot.steamDiscountsError,
                        gogFreeError = snapshot.gogFreeError,
                        gogDiscountsError = snapshot.gogDiscountsError,
                        humbleDiscountsError = snapshot.humbleDiscountsError,
                        updatedText = if (snapshot.hasAnySuccess) updatedText else old.updatedText,
                        lastUpdatedMillis = if (snapshot.hasAnySuccess) nowMillis else old.lastUpdatedMillis,
                    )
                }
                if (snapshot.hasAnySuccess) {
                    DataCache.save(getApplication(), snapshot, region, targetCurrency)
                    NotificationScheduler.scheduleEndingReminders(
                        context = getApplication(),
                        current = snapshot.timedCurrent,
                        fromWorker = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == refreshGeneration) {
                    _state.update { it.copy(loaded = true, refreshing = false) }
                }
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

    fun setStoreNotifications(store: StoreId, enabled: Boolean) {
        settings.setStoreNotificationsEnabled(store, enabled)
        _state.update { old ->
            old.copy(storeNotifications = old.storeNotifications + (store to enabled))
        }
        val current = _state.value
        if (current.freebieNotificationsEnabled) {
            NotificationScheduler.scheduleEndingReminders(
                context = getApplication(),
                current = current.timedCurrent,
                fromWorker = false,
            )
        }
    }

    fun setRegionOverride(countryCode: String?) {
        val code = countryCode?.uppercase(Locale.ROOT)?.takeIf { it.length == 2 }
        if (settings.regionOverride == code) return
        settings.regionOverride = code
        resetPricingAndRefresh { it.copy(regionOverride = code) }
    }

    fun setCurrencyOverride(currencyCode: String?) {
        val normalized = when {
            currencyCode == null -> null
            else -> Currencies.find(currencyCode)?.code ?: return
        }
        if (settings.currencyOverride == normalized) return
        settings.currencyOverride = normalized
        resetPricingAndRefresh { it.copy(currencyOverride = normalized) }
    }

    private fun resetPricingAndRefresh(update: (EgsUiState) -> EgsUiState) {
        _state.update { old ->
            update(old).copy(
                loaded = false,
                refreshing = false,
                conversionNotice = null,
                current = emptyList(),
                upcoming = emptyList(),
                primeCurrent = emptyList(),
                primeUpcoming = emptyList(),
                epicDiscounts = emptyList(),
                steamFree = emptyList(),
                steamDiscounts = emptyList(),
                gogFree = emptyList(),
                gogDiscounts = emptyList(),
                humbleDiscounts = emptyList(),
                epicFreebiesError = null,
                primeFreebiesError = null,
                epicDiscountsError = null,
                steamFreeError = null,
                steamDiscountsError = null,
                gogFreeError = null,
                gogDiscountsError = null,
                humbleDiscountsError = null,
                updatedText = null,
                lastUpdatedMillis = null,
            )
        }
        refresh(force = true)
    }

    fun setThemeMode(mode: ThemeMode) {
        settings.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun setIconVariant(variant: IconVariant) {
        settings.iconVariant = variant
        LauncherIconManager.apply(getApplication(), variant)
        _state.update { it.copy(iconVariant = variant) }
    }

    fun setCompactMode(enabled: Boolean) {
        settings.compactMode = enabled
        _state.update { it.copy(compactMode = enabled) }
    }

    fun setCheckIntervalHours(hours: Int) {
        if (hours !in SettingsStore.ALLOWED_INTERVALS) return
        settings.checkIntervalHours = hours
        _state.update { it.copy(intervalHours = hours) }
        NotificationScheduler.sync(getApplication())
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        settings.quietHoursEnabled = enabled
        _state.update { it.copy(quietHoursEnabled = enabled) }
        rescheduleEndingReminders()
    }

    fun setQuietStart(minutes: Int) {
        val value = minutes.coerceIn(0, 1439)
        settings.quietStartMinutes = value
        _state.update { it.copy(quietStartMinutes = value) }
        rescheduleEndingReminders()
    }

    fun setQuietEnd(minutes: Int) {
        val value = minutes.coerceIn(0, 1439)
        settings.quietEndMinutes = value
        _state.update { it.copy(quietEndMinutes = value) }
        rescheduleEndingReminders()
    }

    fun checkNow() {
        NotificationScheduler.checkNow(getApplication())
    }

    private fun rescheduleEndingReminders() {
        val current = _state.value
        if (!current.freebieNotificationsEnabled) return
        NotificationScheduler.scheduleEndingReminders(
            context = getApplication(),
            current = current.timedCurrent,
            fromWorker = false,
        )
    }

    companion object {
        private const val STALE_AFTER_MS = 5 * 60 * 1000L
    }
}
