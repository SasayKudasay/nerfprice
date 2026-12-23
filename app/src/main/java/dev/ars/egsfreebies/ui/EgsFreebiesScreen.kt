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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.EpicDiscount
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.SteamItem
import kotlinx.coroutines.launch

private enum class Store(val label: String) {
    EPIC("Epic Games"),
    STEAM("Steam"),
}

private data class SubTab(val label: String, val count: Int)

private data class SectionCopy(
    val introTitle: String,
    val introSubtitle: String,
    val emptyTitle: String,
    val emptyBody: String,
)

private val EpicCurrentCopy = SectionCopy(
    introTitle = "Бесплатно сейчас",
    introSubtitle = "Успейте добавить игры в библиотеку, пока идёт раздача.",
    emptyTitle = "Сейчас бесплатных игр Epic нет",
    emptyBody = "Загляните во вкладку «Скоро» или «Скидки» — там может быть что-то интересное.",
)

private val EpicUpcomingCopy = SectionCopy(
    introTitle = "Скоро бесплатно",
    introSubtitle = "Игры, которые станут бесплатными в Epic Games Store.",
    emptyTitle = "Будущих раздач Epic пока не объявлено",
    emptyBody = "Epic обычно анонсирует следующую игру ближе к концу текущей раздачи.",
)

private val EpicDiscountsCopy = SectionCopy(
    introTitle = "Лучшие скидки Epic",
    introSubtitle = "Топ-30 предложений Epic Games Store · цены вашего региона",
    emptyTitle = "Скидок Epic сейчас нет",
    emptyBody = "Попробуйте обновить данные позже — возможно, скидки уже появились.",
)

private val SteamFreeCopy = SectionCopy(
    introTitle = "Бесплатно в Steam",
    introSubtitle = "Игры, которые сейчас можно забрать бесплатно.",
    emptyTitle = "Бесплатных раздач в Steam сейчас нет",
    emptyBody = "Загляните позже — возможно, бесплатные игры появятся.",
)

private val SteamDiscountsCopy = SectionCopy(
    introTitle = "Лучшие скидки Steam",
    introSubtitle = "Топ-30 предложений Steam · цены вашего региона",
    emptyTitle = "Скидок Steam сейчас нет",
    emptyBody = "Попробуйте обновить данные позже — возможно, скидки уже появились.",
)

@Composable
fun EgsFreebiesScreen(
    state: EgsUiState,
    onRefresh: () -> Unit,
    onFreebieNotificationsChange: (Boolean) -> Unit,
    onDiscountNotificationsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var storeIndex by rememberSaveable { mutableIntStateOf(0) }
    var epicTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var steamTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showSettings) { showSettings = false }

    if (showSettings) {
        SettingsScreen(
            freebieNotificationsEnabled = state.freebieNotificationsEnabled,
            discountNotificationsEnabled = state.discountNotificationsEnabled,
            onBack = { showSettings = false },
            onFreebieNotificationsChange = onFreebieNotificationsChange,
            onDiscountNotificationsChange = onDiscountNotificationsChange,
            modifier = modifier,
        )
        return
    }

    fun showOpenError(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    fun openEpic(url: String) {
        if (!LinkOpener.openEpic(context, url)) {
            showOpenError("Не удалось открыть Epic Games Store. Проверьте, что установлен браузер.")
        }
    }

    fun openSteam(item: SteamItem) {
        if (!LinkOpener.openSteam(context, item.appId, item.url)) {
            showOpenError("Не удалось открыть Steam. Проверьте, что установлен браузер или приложение Steam.")
        }
    }

    val busy = !state.loaded || state.refreshing
    val store = if (storeIndex == 0) Store.EPIC else Store.STEAM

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
            StoreSwitcher(
                selectedIndex = storeIndex,
                onSelect = { storeIndex = it },
            )
            if (store == Store.EPIC) {
                val tabs = listOf(
                    SubTab("Сейчас", state.current.size),
                    SubTab("Скоро", state.upcoming.size),
                    SubTab("Скидки", state.epicDiscounts.size),
                )
                SubTabRow(
                    tabs = tabs,
                    selectedIndex = epicTabIndex,
                    onSelect = { epicTabIndex = it },
                )
            } else {
                val tabs = listOf(
                    SubTab("Раздачи", state.steamFree.size),
                    SubTab("Скидки", state.steamDiscounts.size),
                )
                SubTabRow(
                    tabs = tabs,
                    selectedIndex = steamTabIndex,
                    onSelect = { steamTabIndex = it },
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

                    store == Store.EPIC && epicTabIndex == 0 -> FreebiesSection(
                        items = state.current,
                        isCurrent = true,
                        error = state.epicFreebiesError,
                        refreshing = state.refreshing,
                        copy = EpicCurrentCopy,
                        onRefresh = onRefresh,
                        onOpen = { openEpic(it.url) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == Store.EPIC && epicTabIndex == 1 -> FreebiesSection(
                        items = state.upcoming,
                        isCurrent = false,
                        error = state.epicFreebiesError,
                        refreshing = state.refreshing,
                        copy = EpicUpcomingCopy,
                        onRefresh = onRefresh,
                        onOpen = { openEpic(it.url) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    store == Store.EPIC -> EpicDiscountsSection(
                        items = state.epicDiscounts,
                        error = state.epicDiscountsError,
                        refreshing = state.refreshing,
                        onRefresh = onRefresh,
                        onOpen = { openEpic(it.url) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    steamTabIndex == 0 -> SteamSection(
                        items = state.steamFree,
                        error = state.steamFreeError,
                        refreshing = state.refreshing,
                        copy = SteamFreeCopy,
                        onRefresh = onRefresh,
                        onOpen = { openSteam(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    else -> SteamSection(
                        items = state.steamDiscounts,
                        error = state.steamDiscountsError,
                        refreshing = state.refreshing,
                        copy = SteamDiscountsCopy,
                        onRefresh = onRefresh,
                        onOpen = { openSteam(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(
    state: EgsUiState,
    busy: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val subtitle = when {
        !state.loaded -> "Загружаем раздачи и скидки…"
        state.updatedText != null -> "Обновлено ${state.updatedText}"
        else -> "Раздачи и скидки Epic Games и Steam"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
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
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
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
                contentDescription = "Настройки",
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
                        contentDescription = "Обновить",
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
    val extra = LocalEgsExtraColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StoreSegment(
                label = Store.EPIC.label,
                dotColor = extra.epic,
                selected = selectedIndex == 0,
                onClick = { onSelect(0) },
                modifier = Modifier.weight(1f),
            )
            StoreSegment(
                label = Store.STEAM.label,
                dotColor = extra.steam,
                selected = selectedIndex == 1,
                onClick = { onSelect(1) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StoreSegment(
    label: String,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val foreground = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = foreground,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) foreground else dotColor),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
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
    onRefresh: () -> Unit,
    onOpen: (Freebie) -> Unit,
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
            title = copy.emptyTitle,
            body = copy.emptyBody,
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                ListIntro(title = copy.introTitle, subtitle = copy.introSubtitle)
            }
            if (error != null) {
                item(key = "error") {
                    InlineErrorBanner(message = error, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            items(
                items = items,
                key = { "${it.kind}|${it.id}|${it.start}" },
            ) { item ->
                FreebieCard(
                    item = item,
                    isCurrent = isCurrent,
                    onOpen = { onOpen(item) },
                )
            }
        }
    }
}

@Composable
private fun EpicDiscountsSection(
    items: List<EpicDiscount>,
    error: String?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpen: (EpicDiscount) -> Unit,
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
            title = EpicDiscountsCopy.emptyTitle,
            body = EpicDiscountsCopy.emptyBody,
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                ListIntro(
                    title = EpicDiscountsCopy.introTitle,
                    subtitle = EpicDiscountsCopy.introSubtitle,
                )
            }
            if (error != null) {
                item(key = "error") {
                    InlineErrorBanner(message = error, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            items(items = items, key = { it.id }) { item ->
                DealCard(
                    title = item.title,
                    imageUrl = item.imageUrl,
                    discountPercent = item.discountPercent,
                    originalPrice = item.originalPrice,
                    finalPrice = item.finalPrice,
                    actionLabel = "В Epic",
                    onOpen = { onOpen(item) },
                )
            }
        }
    }
}

@Composable
private fun SteamSection(
    items: List<SteamItem>,
    error: String?,
    refreshing: Boolean,
    copy: SectionCopy,
    onRefresh: () -> Unit,
    onOpen: (SteamItem) -> Unit,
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
            title = copy.emptyTitle,
            body = copy.emptyBody,
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        )

        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                ListIntro(title = copy.introTitle, subtitle = copy.introSubtitle)
            }
            if (error != null) {
                item(key = "error") {
                    InlineErrorBanner(message = error, refreshing = refreshing, onRetry = onRefresh)
                }
            }
            items(items = items, key = { it.appId }) { item ->
                DealCard(
                    title = item.title,
                    imageUrl = item.headerImageUrl,
                    fallbackImageUrl = item.imageUrl,
                    imageAspectRatio = 460f / 215f,
                    discountPercent = item.discountPercent,
                    originalPrice = item.originalPrice,
                    finalPrice = item.finalPrice,
                    isFree = item.isFree,
                    actionLabel = "В Steam",
                    onOpen = { onOpen(item) },
                )
            }
        }
    }
}
