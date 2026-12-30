package dev.ars.egsfreebies.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.AppLanguage
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.IconVariant
import dev.ars.egsfreebies.data.StoreId
import dev.ars.egsfreebies.data.ThemeMode
import dev.ars.egsfreebies.update.UpdateUiState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private data class SubTab(val label: String, val count: Int)

private data class SectionCopy(
    val introTitle: Int,
    val introSubtitle: Int,
    val emptyTitle: Int,
    val emptyBody: Int,
)

private enum class DealSort(val key: String, val labelRes: Int) {
    LOADED("loaded", R.string.deals_sort_loaded),
    DISCOUNT("discount", R.string.deals_sort_discount),
    PRICE("price", R.string.deals_sort_price),
    NAME("name", R.string.deals_sort_name),
    ENDING("ending", R.string.deals_sort_ending),
}

private const val ENDING_SOON_FILTER_MS = 48L * 60L * 60L * 1000L

private val EpicCurrentCopy = SectionCopy(
    introTitle = R.string.section_epic_current_title,
    introSubtitle = R.string.section_epic_current_subtitle,
    emptyTitle = R.string.section_epic_current_empty_title,
    emptyBody = R.string.section_epic_current_empty_body,
)

private val EpicUpcomingCopy = SectionCopy(
    introTitle = R.string.section_epic_upcoming_title,
    introSubtitle = R.string.section_epic_upcoming_subtitle,
    emptyTitle = R.string.section_epic_upcoming_empty_title,
    emptyBody = R.string.section_epic_upcoming_empty_body,
)

private val EpicDiscountsCopy = SectionCopy(
    introTitle = R.string.section_epic_discounts_title,
    introSubtitle = R.string.section_epic_discounts_subtitle,
    emptyTitle = R.string.section_epic_discounts_empty_title,
    emptyBody = R.string.section_discounts_empty_body,
)

private val SteamFreeCopy = SectionCopy(
    introTitle = R.string.section_steam_free_title,
    introSubtitle = R.string.section_steam_free_subtitle,
    emptyTitle = R.string.section_steam_free_empty_title,
    emptyBody = R.string.section_steam_free_empty_body,
)

private val SteamDiscountsCopy = SectionCopy(
    introTitle = R.string.section_steam_discounts_title,
    introSubtitle = R.string.section_steam_discounts_subtitle,
    emptyTitle = R.string.section_steam_discounts_empty_title,
    emptyBody = R.string.section_discounts_empty_body,
)

private val GogFreeCopy = SectionCopy(
    introTitle = R.string.section_gog_free_title,
    introSubtitle = R.string.section_gog_free_subtitle,
    emptyTitle = R.string.section_gog_free_empty_title,
    emptyBody = R.string.section_gog_free_empty_body,
)

private val GogDiscountsCopy = SectionCopy(
    introTitle = R.string.section_gog_discounts_title,
    introSubtitle = R.string.section_gog_discounts_subtitle,
    emptyTitle = R.string.section_gog_discounts_empty_title,
    emptyBody = R.string.section_discounts_empty_body,
)

private val PrimeCurrentCopy = SectionCopy(
    introTitle = R.string.section_prime_current_title,
    introSubtitle = R.string.section_prime_current_subtitle,
    emptyTitle = R.string.section_prime_current_empty_title,
    emptyBody = R.string.section_prime_current_empty_body,
)

private val PrimeUpcomingCopy = SectionCopy(
    introTitle = R.string.section_prime_upcoming_title,
    introSubtitle = R.string.section_prime_upcoming_subtitle,
    emptyTitle = R.string.section_prime_upcoming_empty_title,
    emptyBody = R.string.section_prime_upcoming_empty_body,
)

private val HumbleDiscountsCopy = SectionCopy(
    introTitle = R.string.section_humble_discounts_title,
    introSubtitle = R.string.section_humble_discounts_subtitle,
    emptyTitle = R.string.section_humble_discounts_empty_title,
    emptyBody = R.string.section_discounts_empty_body,
)

@Composable
fun EgsFreebiesScreen(
    state: EgsUiState,
    updateState: UpdateUiState,
    onRefresh: () -> Unit,
    onLoadMoreDiscounts: (StoreId) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onFreebieNotificationsChange: (Boolean) -> Unit,
    onDiscountNotificationsChange: (Boolean) -> Unit,
    onStoreNotificationsChange: (StoreId, Boolean) -> Unit,
    onRegionChange: (String?) -> Unit,
    onCurrencyChange: (String?) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onIconVariantChange: (IconVariant) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietStartChange: (Int) -> Unit,
    onQuietEndChange: (Int) -> Unit,
    onCheckNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var storeIndex by rememberSaveable { mutableIntStateOf(0) }
    var epicTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var steamTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var gogTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var primeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var shareTarget by remember { mutableStateOf<ShareTarget?>(null) }

    BackHandler(enabled = showSettings) { showSettings = false }

    LaunchedEffect(updateState.available) {
        if (updateState.available == null) showUpdateDialog = false
    }

    if (showSettings) {
        SettingsScreen(
            state = state,
            updateState = updateState,
            onBack = { showSettings = false },
            onCheckForUpdates = onCheckForUpdates,
            onOpenUpdateDialog = { showUpdateDialog = true },
            onFreebieNotificationsChange = onFreebieNotificationsChange,
            onDiscountNotificationsChange = onDiscountNotificationsChange,
            onStoreNotificationsChange = onStoreNotificationsChange,
            onRegionChange = onRegionChange,
            onCurrencyChange = onCurrencyChange,
            onLanguageChange = onLanguageChange,
            onThemeModeChange = onThemeModeChange,
            onIconVariantChange = onIconVariantChange,
            onCompactModeChange = onCompactModeChange,
            onIntervalChange = onIntervalChange,
            onQuietHoursEnabledChange = onQuietHoursEnabledChange,
            onQuietStartChange = onQuietStartChange,
            onQuietEndChange = onQuietEndChange,
            onCheckNow = onCheckNow,
            modifier = modifier,
        )
        if (showUpdateDialog && updateState.available != null) {
            UpdateDialog(
                update = updateState,
                onDismiss = { showUpdateDialog = false },
                onDownload = onDownloadUpdate,
                onCancelDownload = onCancelDownload,
            )
        }
        return
    }

    fun showSnack(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    fun openDeal(deal: Deal) {
        if (!LinkOpener.openDeal(context, deal)) {
            showSnack(context.getString(R.string.snackbar_open_link_error))
        }
    }

    fun openFreebie(item: Freebie) {
        if (!LinkOpener.openWeb(context, item.url)) {
            showSnack(context.getString(R.string.snackbar_open_store_error, item.store.label))
        }
    }

    fun shareFreebie(item: Freebie) {
        shareTarget = ShareTarget.FreebieItem(item)
    }

    fun shareDeal(deal: Deal) {
        shareTarget = ShareTarget.DealItem(deal)
    }

    fun addToCalendar(item: Freebie) {
        if (!CalendarAdder.add(context, item)) {
            showSnack(context.getString(R.string.snackbar_open_calendar_error))
        }
    }

    fun addFreebieEndingToCalendar(item: Freebie) {
        if (!CalendarAdder.addEnding(context, item)) {
            showSnack(context.getString(R.string.snackbar_open_calendar_error))
        }
    }

    fun addDealEndingToCalendar(deal: Deal) {
        if (!CalendarAdder.addEnding(context, deal)) {
            showSnack(context.getString(R.string.snackbar_open_calendar_error))
        }
    }

    val busy = !state.loaded || state.refreshing
    val store = StoreId.entries[storeIndex.coerceIn(StoreId.entries.indices)]
    val compact = state.compactMode

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Header(
                state = state,
                busy = busy,
                onRefresh = onRefresh,
                onOpenSettings = { showSettings = true },
            )
            if (updateState.available != null) {
                UpdateAvailableBanner(
                    update = updateState,
                    onWhatNew = { showUpdateDialog = true },
                    onDownload = onDownloadUpdate,
                    onCancelDownload = onCancelDownload,
                )
            }
            StoreSwitcher(
                selectedIndex = storeIndex,
                onSelect = { storeIndex = it },
            )
            when (store) {
                StoreId.EPIC -> SubTabRow(
                    tabs = listOf(
                        SubTab(stringResource(R.string.label_now), state.current.size),
                        SubTab(stringResource(R.string.label_soon), state.upcoming.size),
                        SubTab(stringResource(R.string.label_calendar), state.upcoming.size + state.primeUpcoming.size),
                        SubTab(stringResource(R.string.label_discounts), state.epicDiscounts.size),
                    ),
                    selectedIndex = epicTabIndex,
                    onSelect = { epicTabIndex = it },
                )

                StoreId.STEAM -> SubTabRow(
                    tabs = listOf(
                        SubTab(stringResource(R.string.label_giveaways), state.steamFree.size),
                        SubTab(stringResource(R.string.label_discounts), state.steamDiscounts.size),
                    ),
                    selectedIndex = steamTabIndex,
                    onSelect = { steamTabIndex = it },
                )

                StoreId.GOG -> SubTabRow(
                    tabs = listOf(
                        SubTab(stringResource(R.string.label_free), state.gogFree.size),
                        SubTab(stringResource(R.string.label_discounts), state.gogDiscounts.size),
                    ),
                    selectedIndex = gogTabIndex,
                    onSelect = { gogTabIndex = it },
                )

                StoreId.PRIME -> SubTabRow(
                    tabs = listOf(
                        SubTab(stringResource(R.string.label_now), state.primeCurrent.size),
                        SubTab(stringResource(R.string.label_soon), state.primeUpcoming.size),
                    ),
                    selectedIndex = primeTabIndex,
                    onSelect = { primeTabIndex = it },
                )

                StoreId.HUMBLE -> SubTabRow(
                    tabs = listOf(
                        SubTab(stringResource(R.string.label_discounts), state.humbleDiscounts.size),
                    ),
                    selectedIndex = 0,
                    onSelect = {},
                )
            }
            RefreshProgress(visible = state.loaded && state.refreshing)
            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    !state.loaded -> LoadingState(Modifier.fillMaxSize())

                    store == StoreId.EPIC && epicTabIndex == 0 -> FreebiesSection(
                        items = state.current,
                        isCurrent = true,
                        error = state.epicFreebiesError,
                        refreshing = state.refreshing,
                        copy = EpicCurrentCopy,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openFreebie(it) },
                        onLongPress = { shareFreebie(it) },
                        onAddToCalendar = { addFreebieEndingToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.EPIC && epicTabIndex == 1 -> FreebiesSection(
                        items = state.upcoming,
                        isCurrent = false,
                        error = state.epicFreebiesError,
                        refreshing = state.refreshing,
                        copy = EpicUpcomingCopy,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openFreebie(it) },
                        onLongPress = { shareFreebie(it) },
                        onAddToCalendar = { addToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.EPIC && epicTabIndex == 2 -> CalendarSection(
                        epicUpcoming = state.upcoming,
                        primeUpcoming = state.primeUpcoming,
                        epicError = state.epicFreebiesError,
                        primeError = state.primeFreebiesError,
                        refreshing = state.refreshing,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openFreebie(it) },
                        onLongPress = { shareFreebie(it) },
                        onAddToCalendar = { addToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.EPIC -> DealsSection(
                        sectionKey = "epic_discounts",
                        items = state.epicDiscounts,
                        error = state.epicDiscountsError,
                        refreshing = state.refreshing,
                        copy = EpicDiscountsCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = true,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        paging = state.discountPaging[StoreId.EPIC],
                        onLoadMore = { onLoadMoreDiscounts(StoreId.EPIC) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.STEAM && steamTabIndex == 0 -> DealsSection(
                        sectionKey = "steam_free",
                        items = state.steamFree,
                        error = state.steamFreeError,
                        refreshing = state.refreshing,
                        copy = SteamFreeCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = false,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.STEAM -> DealsSection(
                        sectionKey = "steam_discounts",
                        items = state.steamDiscounts,
                        error = state.steamDiscountsError,
                        refreshing = state.refreshing,
                        copy = SteamDiscountsCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = true,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        paging = state.discountPaging[StoreId.STEAM],
                        onLoadMore = { onLoadMoreDiscounts(StoreId.STEAM) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.GOG && gogTabIndex == 0 -> DealsSection(
                        sectionKey = "gog_free",
                        items = state.gogFree,
                        error = state.gogFreeError,
                        refreshing = state.refreshing,
                        copy = GogFreeCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = false,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.GOG -> DealsSection(
                        sectionKey = "gog_discounts",
                        items = state.gogDiscounts,
                        error = state.gogDiscountsError,
                        refreshing = state.refreshing,
                        copy = GogDiscountsCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = true,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        paging = state.discountPaging[StoreId.GOG],
                        onLoadMore = { onLoadMoreDiscounts(StoreId.GOG) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.PRIME && primeTabIndex == 0 -> FreebiesSection(
                        items = state.primeCurrent,
                        isCurrent = true,
                        error = state.primeFreebiesError,
                        refreshing = state.refreshing,
                        copy = PrimeCurrentCopy,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openFreebie(it) },
                        onLongPress = { shareFreebie(it) },
                        onAddToCalendar = { addFreebieEndingToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == StoreId.PRIME -> FreebiesSection(
                        items = state.primeUpcoming,
                        isCurrent = false,
                        error = state.primeFreebiesError,
                        refreshing = state.refreshing,
                        copy = PrimeUpcomingCopy,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openFreebie(it) },
                        onLongPress = { shareFreebie(it) },
                        onAddToCalendar = { addToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    else -> DealsSection(
                        sectionKey = "humble_discounts",
                        items = state.humbleDiscounts,
                        error = state.humbleDiscountsError,
                        refreshing = state.refreshing,
                        copy = HumbleDiscountsCopy,
                        priceNotice = state.conversionNotice,
                        showFilters = true,
                        compact = compact,
                        onRefresh = onRefresh,
                        onOpen = { openDeal(it) },
                        onLongPress = { shareDeal(it) },
                        onAddToCalendar = { addDealEndingToCalendar(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    shareTarget?.let { target ->
        ShareOfferSheet(
            target = target,
            onDismiss = { shareTarget = null },
            onShare = {
                val text = buildShareText(context, target)
                shareTarget = null
                if (!ShareOpener.shareText(context, text, context.getString(R.string.share_chooser_title))) {
                    showSnack(context.getString(R.string.share_error))
                }
            },
        )
    }

    if (showUpdateDialog && updateState.available != null) {
        UpdateDialog(
            update = updateState,
            onDismiss = { showUpdateDialog = false },
            onDownload = onDownloadUpdate,
            onCancelDownload = onCancelDownload,
        )
    }
}

@Composable
private fun Header(
    state: EgsUiState,
    busy: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val loadingText = stringResource(R.string.common_loading_giveaways)
    val updatedText = state.updatedText?.let { stringResource(R.string.common_updated, it) }
    val storeCurrency = stringResource(R.string.widget_currency_stores)
    val fallbackText = stringResource(R.string.store_subtitle_fallback)
    val subtitle = when {
        !state.loaded -> loadingText
        else -> buildString {
            updatedText?.let { append(it) }
            state.region?.let { region ->
                if (isNotEmpty()) append(" · ")
                append(region.name).append(" · ")
                append(state.currencyOverride ?: storeCurrency)
            }
            if (isEmpty()) append(fallbackText)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gamepad),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "NerfPrice",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.common_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(2.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            IconButton(
                onClick = onRefresh,
                enabled = !busy,
                modifier = Modifier.size(44.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = stringResource(R.string.common_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreSwitcher(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StoreId.entries.forEachIndexed { index, store ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(50)
            val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                modifier = Modifier
                    .clip(shape)
                    .selectable(selected = selected, onClick = { onSelect(index) }, role = Role.Tab),
                shape = shape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = content,
                border = BorderStroke(
                    1.dp,
                    if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (selected) content else storeColor(store)),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = store.shortLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubTabRow(
    tabs: List<SubTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            SubTabChip(
                tab = tab,
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun SubTabChip(
    tab: SubTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }
    Surface(
        modifier = Modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        shape = shape,
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.width(7.dp))
            Surface(
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                contentColor = content,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = tab.count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun FreebiesSection(
    items: List<Freebie>,
    isCurrent: Boolean,
    error: String?,
    refreshing: Boolean,
    copy: SectionCopy,
    compact: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Freebie) -> Unit,
    onLongPress: (Freebie) -> Unit,
    onAddToCalendar: (Freebie) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        items.isEmpty() && error != null -> ErrorState(
            message = error,
            refreshing = refreshing,
            onRetry = onRefresh,
            modifier = modifier,
        )

        items.isEmpty() -> EmptyState(
            title = stringResource(copy.emptyTitle),
            body = stringResource(copy.emptyBody),
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            item(key = "intro") {
                ListIntro(title = stringResource(copy.introTitle), subtitle = stringResource(copy.introSubtitle))
            }
            if (error != null) {
                item(key = "error") {
                    InlineErrorBanner(message = error, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            items(
                items = items,
                key = { "${it.store.key}|${it.kind}|${it.id}|${it.start}" },
            ) { item ->
                FreebieCard(
                    item = item,
                    isCurrent = isCurrent,
                    compact = compact,
                    onOpen = { onOpen(item) },
                    onLongPress = { onLongPress(item) },
                    onAddToCalendar = { onAddToCalendar(item) },
                    calendarLabel = if (isCurrent) stringResource(R.string.calendar_ending_in_calendar) else stringResource(R.string.calendar_add_to_calendar),
                )
            }
        }
    }
}

@Composable
private fun CalendarSection(
    epicUpcoming: List<Freebie>,
    primeUpcoming: List<Freebie>,
    epicError: String?,
    primeError: String?,
    refreshing: Boolean,
    compact: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Freebie) -> Unit,
    onLongPress: (Freebie) -> Unit,
    onAddToCalendar: (Freebie) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val items = remember(epicUpcoming, primeUpcoming) {
        (epicUpcoming + primeUpcoming).sortedWith(
            compareBy<Freebie> { it.start }.thenBy { it.title.lowercase(Locale.ROOT) },
        )
    }
    val grouped = remember(items) {
        items.groupBy { it.start.atZone(zone).toLocalDate() }.toList().sortedBy { it.first }
    }
    val errorText = buildString {
        epicError?.let { append("Epic Games: ").append(it) }
        primeError?.let {
            if (isNotEmpty()) append(' ')
            append("Prime Gaming: ").append(it)
        }
    }
    when {
        items.isEmpty() && errorText.isNotEmpty() -> ErrorState(
            message = errorText,
            refreshing = refreshing,
            onRetry = onRefresh,
            modifier = modifier,
        )

        items.isEmpty() -> EmptyState(
            title = stringResource(R.string.calendar_empty_title),
            body = stringResource(R.string.calendar_empty_body),
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            item(key = "intro") {
                ListIntro(
                    title = stringResource(R.string.calendar_intro_title),
                    subtitle = stringResource(R.string.calendar_intro_subtitle),
                )
            }
            if (errorText.isNotEmpty()) {
                item(key = "error") {
                    InlineErrorBanner(message = errorText, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            grouped.forEach { (date: LocalDate, dayItems: List<Freebie>) ->
                item(key = "date_$date") {
                    DateHeader(date)
                }
                items(
                    items = dayItems,
                    key = { "${it.store.key}|${it.kind}|${it.id}|${it.start}" },
                ) { item ->
                    FreebieCard(
                        item = item,
                        isCurrent = false,
                        compact = compact,
                        onOpen = { onOpen(item) },
                        onLongPress = { onLongPress(item) },
                        onAddToCalendar = { onAddToCalendar(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DateHeader(date: LocalDate) {
    val month = stringArrayResource(R.array.dates_months_long)[date.monthValue - 1]
    Text(
        text = stringResource(R.string.dates_calendar_header, date.dayOfMonth, month, date.year),
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun DealsSection(
    sectionKey: String,
    items: List<Deal>,
    error: String?,
    refreshing: Boolean,
    copy: SectionCopy,
    priceNotice: String?,
    showFilters: Boolean,
    compact: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Deal) -> Unit,
    onLongPress: (Deal) -> Unit,
    onAddToCalendar: (Deal) -> Unit,
    paging: DiscountPaging? = null,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable(sectionKey) { mutableStateOf("") }
    var highDiscountOnly by rememberSaveable(sectionKey) { mutableStateOf(false) }
    var endingSoonOnly by rememberSaveable(sectionKey) { mutableStateOf(false) }
    var sortKey by rememberSaveable(sectionKey) { mutableStateOf(DealSort.LOADED.key) }
    val sortMode = DealSort.entries.firstOrNull { it.key == sortKey } ?: DealSort.LOADED
    val hasDeadlines = items.any { deal -> deal.end?.isAfter(Instant.now()) == true }

    val filtered = remember(items, query, highDiscountOnly, endingSoonOnly, sortMode) {
        if (!showFilters) {
            items
        } else {
            val needle = query.trim().lowercase(Locale.ROOT)
            val now = Instant.now()
            val soonLimit = now.plusMillis(ENDING_SOON_FILTER_MS)
            items.asSequence()
                .filter { !highDiscountOnly || it.discountPercent >= 50 }
                .filter {
                    !endingSoonOnly || it.end?.let { end -> end.isAfter(now) && !end.isAfter(soonLimit) } == true
                }
                .filter { needle.isEmpty() || it.title.lowercase(Locale.ROOT).contains(needle) }
                .sortedWith(
                    when (sortMode) {
                        DealSort.LOADED -> compareBy<Deal> { 0 }
                        DealSort.DISCOUNT -> compareByDescending<Deal> { it.discountPercent }
                            .thenBy { it.title.lowercase(Locale.ROOT) }
                        DealSort.PRICE -> compareBy<Deal> { it.finalAmount ?: Double.MAX_VALUE }
                            .thenBy { it.title.lowercase(Locale.ROOT) }
                        DealSort.NAME -> compareBy<Deal> { it.title.lowercase(Locale.ROOT) }
                        DealSort.ENDING -> compareBy<Deal> {
                            it.end?.takeIf { end -> end.isAfter(now) } ?: Instant.MAX
                        }
                            .thenBy { it.title.lowercase(Locale.ROOT) }
                    },
                )
                .toList()
        }
    }

    when {
        items.isEmpty() && error != null -> ErrorState(
            message = error,
            refreshing = refreshing,
            onRetry = onRefresh,
            modifier = modifier,
        )

        items.isEmpty() -> EmptyState(
            title = stringResource(copy.emptyTitle),
            body = stringResource(copy.emptyBody),
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            item(key = "intro") {
                ListIntro(title = stringResource(copy.introTitle), subtitle = stringResource(copy.introSubtitle))
            }
            if (priceNotice != null) {
                item(key = "price_notice") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ) {
                        Text(
                            text = priceNotice,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            if (error != null) {
                item(key = "error") {
                    InlineErrorBanner(message = error, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            if (showFilters) {
                item(key = "controls") {
                    DealsControls(
                        query = query,
                        onQueryChange = { query = it },
                        highDiscountOnly = highDiscountOnly,
                        onHighDiscountToggle = { highDiscountOnly = !highDiscountOnly },
                        endingSoonOnly = endingSoonOnly,
                        onEndingSoonToggle = { endingSoonOnly = !endingSoonOnly },
                        showEndingFilter = hasDeadlines,
                        showDeadlineSort = hasDeadlines,
                        sortMode = sortMode,
                        onSortChange = { sortKey = it.key },
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "no_results") {
                    NoResults(
                        onReset = {
                            query = ""
                            highDiscountOnly = false
                            endingSoonOnly = false
                        },
                    )
                }
            } else {
                items(
                    items = filtered,
                    key = { "${it.store.key}:${it.id}" },
                ) { deal ->
                    DealCard(
                        deal = deal,
                        compact = compact,
                        onOpen = { onOpen(deal) },
                        onLongPress = { onLongPress(deal) },
                        onAddToCalendar = { onAddToCalendar(deal) },
                    )
                }
            }
            if (paging != null && paging.hasMore) {
                item(key = "load_more") {
                    LoadMoreButton(loading = paging.loading, onClick = onLoadMore)
                }
            }
        }
    }
}

@Composable
private fun LoadMoreButton(loading: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text = if (loading) stringResource(R.string.deals_load_more_loading) else stringResource(R.string.deals_load_more))
    }
}

@Composable
private fun DealsControls(
    query: String,
    onQueryChange: (String) -> Unit,
    highDiscountOnly: Boolean,
    onHighDiscountToggle: () -> Unit,
    endingSoonOnly: Boolean,
    onEndingSoonToggle: () -> Unit,
    showEndingFilter: Boolean,
    showDeadlineSort: Boolean,
    sortMode: DealSort,
    onSortChange: (DealSort) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchField(query = query, onQueryChange = onQueryChange)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterPill(
                label = stringResource(R.string.deals_filter_high_discount),
                selected = highDiscountOnly,
                onClick = onHighDiscountToggle,
                role = Role.Checkbox,
            )
            if (showEndingFilter) {
                FilterPill(
                    label = stringResource(R.string.deals_filter_ending_soon),
                    selected = endingSoonOnly,
                    onClick = onEndingSoonToggle,
                    role = Role.Checkbox,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            DealSort.entries.forEach { mode ->
                if (mode == DealSort.ENDING && !showDeadlineSort) return@forEach
                FilterPill(
                    label = stringResource(mode.labelRes),
                    selected = sortMode == mode,
                    onClick = { onSortChange(mode) },
                    role = Role.RadioButton,
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.deals_search_hint),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.deals_search_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    role: Role,
) {
    val shape = RoundedCornerShape(50)
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }
    Surface(
        modifier = Modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = role),
        shape = shape,
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun NoResults(onReset: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.deals_no_results_title),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.deals_no_results_body),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onReset) {
            Text(stringResource(R.string.deals_reset_filters), fontWeight = FontWeight.SemiBold)
        }
    }
}
