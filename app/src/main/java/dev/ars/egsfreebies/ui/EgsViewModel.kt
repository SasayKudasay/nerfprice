package dev.ars.egsfreebies.ui

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ars.egsfreebies.data.AppLanguage
import dev.ars.egsfreebies.data.Currencies
import dev.ars.egsfreebies.data.DISCOUNT_PAGE_SIZE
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
import dev.ars.egsfreebies.data.StoreSnapshot
import dev.ars.egsfreebies.data.StoresRepository
import dev.ars.egsfreebies.data.ThemeMode
import dev.ars.egsfreebies.data.IconVariant
import dev.ars.egsfreebies.notifications.NotificationScheduler
import dev.ars.egsfreebies.notifications.Notifier
import dev.ars.egsfreebies.update.AppVersion
import dev.ars.egsfreebies.update.UpdateInstaller
import dev.ars.egsfreebies.update.UpdateRepository
import dev.ars.egsfreebies.update.UpdateUiState
import dev.ars.egsfreebies.update.describeDownloadError
import dev.ars.egsfreebies.update.describeUpdateError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.util.Locale

/** Состояние постраничной подгрузки скидок магазина: offset — сколько записей API уже просмотрено. */
data class DiscountPaging(
    val offset: Int = 0,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
)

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
    val discountPaging: Map<StoreId, DiscountPaging> = emptyMap(),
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
    val language: AppLanguage = AppLanguage.SYSTEM,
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

    /** Скидки и бесплатные позиции с известным сроком окончания. */
    val timedDeals: List<Deal>
        get() = (epicDiscounts + steamFree + steamDiscounts + gogFree + gogDiscounts + humbleDiscounts)
            .filter { it.end != null }
}

class EgsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StoresRepository()
    private val settings = SettingsStore(application)
    private val _state = MutableStateFlow(EgsUiState())
    val state: StateFlow<EgsUiState> = _state.asStateFlow()
    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
    private var refreshJob: Job? = null
    private var refreshGeneration = 0
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null

    init {
        val versionInfo = readVersionInfo()
        _updateState.value = UpdateUiState(
            currentVersion = versionInfo.versionName,
            currentVersionCode = versionInfo.versionCode,
        )
        _state.update {
            it.copy(
                regionOverride = settings.regionOverride,
                currencyOverride = settings.currencyOverride,
                freebieNotificationsEnabled = settings.freebieNotificationsEnabled,
                discountNotificationsEnabled = settings.discountNotificationsEnabled,
                storeNotifications = settings.storeNotificationsSnapshot(),
                language = settings.language,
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
        startUpdateCheck(manual = false)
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
                    Loc.s(R.string.conversion_notice)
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
                        discountPaging = discountPagingAfterRefresh(old.discountPaging, snapshot),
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
                        freebies = snapshot.timedCurrent,
                        discounts = snapshot.timedDeals,
                        fromWorker = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == refreshGeneration) {
                    _state.update {
                        it.copy(
                            loaded = true,
                            refreshing = false,
                            discountPaging = it.discountPaging.mapValues { (_, paging) -> paging.copy(loading = false) },
                        )
                    }
                }
            }
        }
    }

    fun loadMoreDiscounts(store: StoreId) {
        val current = _state.value
        val region = current.region ?: return
        val paging = current.discountPaging[store] ?: return
        if (!paging.hasMore || paging.loading || current.refreshing) return
        val generation = refreshGeneration
        _state.update { old ->
            old.copy(discountPaging = old.discountPaging + (store to paging.copy(loading = true)))
        }
        viewModelScope.launch {
            val targetCurrency = settings.currencyOverride
            val rates = if (targetCurrency != null) ExchangeRates.load(getApplication()) else null
            val result = repository.fetchDiscountsPage(store, region, paging.offset)
            if (generation != refreshGeneration) return@launch
            _state.update { old ->
                result.fold(
                    onSuccess = { page ->
                        val target = PriceConverter.normalizeTarget(targetCurrency)
                        val incoming = if (target != null && rates != null && rates[target] != null) {
                            PriceConverter.convertDeals(page.deals, target, rates)
                        } else {
                            page.deals
                        }
                        val nextPaging = DiscountPaging(
                            offset = paging.offset + page.scanned,
                            hasMore = page.scanned >= DISCOUNT_PAGE_SIZE,
                        )
                        old.withDiscountDeals(store, mergeDeals(old.discountDeals(store), incoming), error = null)
                            .copy(discountPaging = old.discountPaging + (store to nextPaging))
                    },
                    onFailure = { error ->
                        val failedPaging = paging.copy(loading = false)
                        old.withDiscountDeals(store, old.discountDeals(store), repository.friendlyError(error))
                            .copy(discountPaging = old.discountPaging + (store to failedPaging))
                    },
                )
            }
        }
    }

    private fun discountPagingAfterRefresh(
        old: Map<StoreId, DiscountPaging>,
        snapshot: StoreSnapshot,
    ): Map<StoreId, DiscountPaging> = PAGED_DISCOUNT_STORES.associateWith { store ->
        val scanned = snapshot.discountScanned[store]
        when {
            scanned != null -> DiscountPaging(offset = scanned, hasMore = scanned >= DISCOUNT_PAGE_SIZE)
            else -> old[store]?.copy(loading = false) ?: DiscountPaging()
        }
    }

    private fun EgsUiState.discountDeals(store: StoreId): List<Deal> = when (store) {
        StoreId.EPIC -> epicDiscounts
        StoreId.STEAM -> steamDiscounts
        StoreId.GOG -> gogDiscounts
        else -> emptyList()
    }

    private fun EgsUiState.withDiscountDeals(store: StoreId, deals: List<Deal>, error: String?): EgsUiState = when (store) {
        StoreId.EPIC -> copy(epicDiscounts = deals, epicDiscountsError = error)
        StoreId.STEAM -> copy(steamDiscounts = deals, steamDiscountsError = error)
        StoreId.GOG -> copy(gogDiscounts = deals, gogDiscountsError = error)
        else -> this
    }

    private fun mergeDeals(existing: List<Deal>, incoming: List<Deal>): List<Deal> {
        val seen = existing.mapTo(HashSet()) { it.id }
        return existing + incoming.filter { seen.add(it.id) }
    }

    fun setFreebieNotifications(enabled: Boolean) {
        settings.freebieNotificationsEnabled = enabled
        _state.update { it.copy(freebieNotificationsEnabled = enabled) }
        NotificationScheduler.sync(getApplication(), checkNow = enabled)
        rescheduleEndingReminders()
    }

    fun setDiscountNotifications(enabled: Boolean) {
        settings.discountNotificationsEnabled = enabled
        _state.update { it.copy(discountNotificationsEnabled = enabled) }
        NotificationScheduler.sync(getApplication(), checkNow = enabled)
        rescheduleEndingReminders()
    }

    fun setStoreNotifications(store: StoreId, enabled: Boolean) {
        settings.setStoreNotificationsEnabled(store, enabled)
        _state.update { old ->
            old.copy(storeNotifications = old.storeNotifications + (store to enabled))
        }
        rescheduleEndingReminders()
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
                discountPaging = emptyMap(),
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

    fun setLanguage(language: AppLanguage) {
        if (settings.language == language) return
        settings.language = language
        Loc.refresh()
        Notifier.refreshChannels(getApplication())
        resetPricingAndRefresh { it.copy(language = language) }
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

    fun checkForUpdates() {
        startUpdateCheck(manual = true)
    }

    private fun startUpdateCheck(manual: Boolean) {
        if (updateCheckJob?.isActive == true) return
        if (updateDownloadJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            _updateState.update { it.copy(checking = true, checkError = null) }
            try {
                val app = getApplication<Application>()
                val release = UpdateRepository.fetchLatest()
                val current = _updateState.value.currentVersion
                val newer = AppVersion.isNewer(release.version, current)
                val now = System.currentTimeMillis()
                if (newer) {
                    val existing = UpdateRepository.findDownloadedApk(app, release)
                    UpdateInstaller.cleanupDownloads(app, keep = existing?.file)
                    _updateState.update { old ->
                        old.copy(
                            checking = false,
                            checked = true,
                            lastCheckedAtMillis = now,
                            available = release,
                            checkError = null,
                            downloadedFile = existing?.file,
                            checksumVerified = existing?.checksumVerified ?: false,
                            downloadedBytes = existing?.file?.length() ?: 0L,
                            totalBytes = release.apkSize ?: existing?.file?.length(),
                            downloadError = null,
                        )
                    }
                } else {
                    UpdateInstaller.cleanupDownloads(app, keep = null)
                    _updateState.update { old ->
                        old.copy(
                            checking = false,
                            checked = true,
                            lastCheckedAtMillis = now,
                            available = null,
                            checkError = null,
                            downloadedFile = null,
                            checksumVerified = false,
                            downloadedBytes = 0L,
                            totalBytes = null,
                            downloadError = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                _updateState.update { it.copy(checking = false) }
                throw e
            } catch (e: Exception) {
                _updateState.update { old ->
                    old.copy(
                        checking = false,
                        checkError = if (manual) describeUpdateError(e) else old.checkError,
                    )
                }
            }
        }
    }

    private fun readVersionInfo(): VersionInfo {
        val app = getApplication<Application>()
        return try {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            VersionInfo(
                versionName = info.versionName?.trim()?.takeIf { it.isNotEmpty() } ?: "—",
                versionCode = versionCode,
            )
        } catch (_: Exception) {
            VersionInfo("—", 0L)
        }
    }

    private fun rescheduleEndingReminders() {
        val current = _state.value
        NotificationScheduler.scheduleEndingReminders(
            context = getApplication(),
            freebies = current.timedCurrent,
            discounts = current.timedDeals,
            fromWorker = false,
        )
    }

    fun downloadUpdate() {
        val current = _updateState.value
        val release = current.available ?: return
        if (updateDownloadJob?.isActive == true) return
        if (current.downloadedFile?.isFile == true) return
        val app = getApplication<Application>()
        val target = UpdateInstaller.apkFile(app, release)
        updateDownloadJob = viewModelScope.launch {
            _updateState.update { old ->
                if (old.available?.version != release.version) return@update old
                old.copy(
                    downloading = true,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSize,
                    downloadedFile = null,
                    checksumVerified = false,
                    downloadError = null,
                )
            }
            try {
                val verified = UpdateRepository.downloadApk(release, target) { downloaded, total ->
                    _updateState.update { old ->
                        if (old.available?.version == release.version && old.downloading) {
                            old.copy(
                                downloadedBytes = downloaded,
                                totalBytes = total ?: old.totalBytes,
                            )
                        } else {
                            old
                        }
                    }
                }
                _updateState.update { old ->
                    if (old.available?.version != release.version) return@update old
                    old.copy(
                        downloading = false,
                        downloadedFile = target,
                        downloadedBytes = target.length(),
                        totalBytes = release.apkSize ?: target.length(),
                        checksumVerified = verified,
                        downloadError = null,
                    )
                }
            } catch (e: CancellationException) {
                deleteDownloadFiles(target)
                _updateState.update { old ->
                    if (old.available?.version != release.version) return@update old
                    old.copy(
                        downloading = false,
                        downloadedFile = null,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSize,
                        checksumVerified = false,
                        downloadError = null,
                    )
                }
                throw e
            } catch (e: Exception) {
                deleteDownloadFiles(target)
                _updateState.update { old ->
                    if (old.available?.version != release.version) return@update old
                    old.copy(
                        downloading = false,
                        downloadedFile = null,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSize,
                        checksumVerified = false,
                        downloadError = describeDownloadError(e),
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        updateDownloadJob?.cancel()
    }

    private fun deleteDownloadFiles(target: File) {
        target.delete()
        target.parentFile?.let { File(it, target.name + ".part").delete() }
    }

    private data class VersionInfo(
        val versionName: String,
        val versionCode: Long,
    )

    companion object {
        private const val STALE_AFTER_MS = 5 * 60 * 1000L
        private val PAGED_DISCOUNT_STORES = listOf(StoreId.EPIC, StoreId.STEAM, StoreId.GOG)
    }
}
