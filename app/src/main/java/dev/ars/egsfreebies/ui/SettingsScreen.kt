package dev.ars.egsfreebies.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Currencies
import dev.ars.egsfreebies.data.IconVariant
import dev.ars.egsfreebies.data.Regions
import dev.ars.egsfreebies.data.StoreId
import dev.ars.egsfreebies.data.ThemeMode
import dev.ars.egsfreebies.update.UpdateUiState
import kotlinx.coroutines.launch
import java.util.Locale

private enum class NotificationKind { FREEBIES, DISCOUNTS }

@Composable
fun SettingsScreen(
    state: EgsUiState,
    updateState: UpdateUiState,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onFreebieNotificationsChange: (Boolean) -> Unit,
    onDiscountNotificationsChange: (Boolean) -> Unit,
    onStoreNotificationsChange: (StoreId, Boolean) -> Unit,
    onRegionChange: (String?) -> Unit,
    onCurrencyChange: (String?) -> Unit,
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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var systemNotificationsAllowed by remember { mutableStateOf(areNotificationsAllowed(context)) }
    var pendingKind by remember { mutableStateOf<NotificationKind?>(null) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        systemNotificationsAllowed = areNotificationsAllowed(context)
    }

    fun applyToggle(kind: NotificationKind, enabled: Boolean) {
        when (kind) {
            NotificationKind.FREEBIES -> onFreebieNotificationsChange(enabled)
            NotificationKind.DISCOUNTS -> onDiscountNotificationsChange(enabled)
        }
    }

    fun showSnack(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val kind = pendingKind
        pendingKind = null
        systemNotificationsAllowed = areNotificationsAllowed(context)
        if (granted && kind != null) {
            applyToggle(kind, true)
        } else {
            showSnack(
                message = "Уведомления запрещены. Разрешите их в настройках Android.",
                actionLabel = "Открыть",
                onAction = { openNotificationSettings(context) },
            )
        }
    }

    fun requestToggle(kind: NotificationKind, enabled: Boolean) {
        if (!enabled) {
            applyToggle(kind, false)
            return
        }
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingKind = kind
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            applyToggle(kind, true)
        }
    }

    fun pickTime(minutes: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(hour * 60 + minute) },
            minutes / 60,
            minutes % 60,
            true,
        ).show()
    }

    if (showRegionDialog) {
        RegionPickerDialog(
            regionOverride = state.regionOverride,
            autoCountryCode = state.autoCountryCode,
            onSelect = { code ->
                showRegionDialog = false
                onRegionChange(code)
            },
            onDismiss = { showRegionDialog = false },
        )
    }

    if (showCurrencyDialog) {
        CurrencyPickerDialog(
            currencyOverride = state.currencyOverride,
            onSelect = { code ->
                showCurrencyDialog = false
                onCurrencyChange(code)
            },
            onDismiss = { showCurrencyDialog = false },
        )
    }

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
            SettingsTopBar(onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            ) {
                Spacer(Modifier.height(8.dp))

                // --- Регион и валюта ---
                SettingsSectionTitle(title = "Регион и валюта")
                Spacer(Modifier.height(10.dp))
                RegionCard(state = state, onClick = { showRegionDialog = true })
                Spacer(Modifier.height(10.dp))
                CurrencyCard(state = state, onClick = { showCurrencyDialog = true })
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Регион влияет на цены Epic Games, Steam и GOG. Humble Bundle показывает цены витрины (обычно USD) и не зависит от ручного региона, а Prime Gaming от региона не зависит. Выбранная валюта применяется ко всем магазинам пересчётом по курсу.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                // --- Уведомления ---
                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle(title = "Уведомления")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Раздачи и скидки можно включить отдельно. Уведомления приходят о новых позициях и об окончании акций, срок которых известен.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        NotificationToggleRow(
                            iconRes = R.drawable.ic_gamepad,
                            iconBackground = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = "Бесплатные раздачи",
                            subtitle = "Новые раздачи Epic Games, Steam, GOG и Prime Gaming",
                            checked = state.freebieNotificationsEnabled,
                            onCheckedChange = { requestToggle(NotificationKind.FREEBIES, it) },
                        )
                        SettingsDivider()
                        NotificationToggleRow(
                            iconRes = R.drawable.ic_local_offer,
                            iconBackground = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            title = "Скидки",
                            subtitle = "Новые предложения в топ-30 Epic, Steam, GOG и Humble Bundle",
                            checked = state.discountNotificationsEnabled,
                            onCheckedChange = { requestToggle(NotificationKind.DISCOUNTS, it) },
                        )
                    }
                }

                if (!systemNotificationsAllowed && (state.freebieNotificationsEnabled || state.discountNotificationsEnabled)) {
                    Spacer(Modifier.height(12.dp))
                    NotificationPermissionWarning(
                        onOpenSettings = { openNotificationSettings(context) },
                    )
                }

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Магазины",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                        )
                        StoreId.entries.forEachIndexed { index, store ->
                            if (index > 0) SettingsDivider()
                            StoreToggleRow(
                                store = store,
                                checked = state.storeNotifications[store] ?: true,
                                onCheckedChange = { onStoreNotificationsChange(store, it) },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Интервал проверки",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Как часто проверять новые раздачи и скидки в фоне",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            SegmentedRow(
                                options = SettingsStoreIntervals.map { it to "$it ч" },
                                selected = state.intervalHours,
                                onSelect = onIntervalChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        SettingsDivider()
                        NotificationToggleRow(
                            iconRes = R.drawable.ic_moon,
                            iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = "Тихие часы",
                            subtitle = "Не проверять фоном и не присылать напоминания в выбранное время",
                            checked = state.quietHoursEnabled,
                            onCheckedChange = onQuietHoursEnabledChange,
                        )
                        if (state.quietHoursEnabled) {
                            SettingsDivider()
                            QuietTimeRow(
                                label = "Начало",
                                minutes = state.quietStartMinutes,
                                onClick = {
                                    pickTime(state.quietStartMinutes, onQuietStartChange)
                                },
                            )
                            SettingsDivider()
                            QuietTimeRow(
                                label = "Конец",
                                minutes = state.quietEndMinutes,
                                onClick = {
                                    pickTime(state.quietEndMinutes, onQuietEndChange)
                                },
                            )
                            val start = state.quietStartMinutes
                            val end = state.quietEndMinutes
                            Text(
                                text = if (start == end) {
                                    "Начало и конец совпадают — тихие часы не действуют. Выберите разное время."
                                } else {
                                    buildString {
                                        append("Тихие часы: с ").append(formatMinutes(start)).append(" до ")
                                        append(formatMinutes(end))
                                        if (start > end) append(" (через полночь)")
                                        append(". Проверки и напоминания в это время переносятся на ")
                                        append(formatMinutes(end)).append('.')
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
                            )
                        }
                    }
                }

                if (state.freebieNotificationsEnabled || state.discountNotificationsEnabled) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            onCheckNow()
                            showSnack("Проверяем новые позиции…")
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Проверить сейчас", fontWeight = FontWeight.SemiBold)
                    }
                }

                // --- Внешний вид ---
                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle(title = "Внешний вид")
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Тема",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(10.dp))
                            SegmentedRow(
                                options = ThemeMode.entries.map { it to it.label },
                                selected = state.themeMode,
                                onSelect = onThemeModeChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        SettingsDivider()
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Иконка приложения",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Значок на рабочем столе и в списке приложений. Меняется сразу.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconOptionCard(
                                    label = IconVariant.GRAPHITE.label,
                                    imageRes = R.drawable.ic_icon_preview_graphite,
                                    selected = state.iconVariant == IconVariant.GRAPHITE,
                                    onClick = { onIconVariantChange(IconVariant.GRAPHITE) },
                                    modifier = Modifier.weight(1f),
                                )
                                IconOptionCard(
                                    label = IconVariant.ACCENT.label,
                                    imageRes = R.drawable.ic_icon_preview_accent,
                                    selected = state.iconVariant == IconVariant.ACCENT,
                                    onClick = { onIconVariantChange(IconVariant.ACCENT) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        SettingsDivider()
                        NotificationToggleRow(
                            iconRes = R.drawable.ic_view_list,
                            iconBackground = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = "Компактный список",
                            subtitle = "Показывать карточки раздач и скидок компактнее",
                            checked = state.compactMode,
                            onCheckedChange = onCompactModeChange,
                        )
                    }
                }

                // --- Обновление приложения ---
                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle(title = "Обновление приложения")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Приложение проверяет новые версии на GitHub Releases и может скачать APK для установки поверх текущей.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                UpdatesSettingsCard(
                    update = updateState,
                    onCheckUpdates = onCheckForUpdates,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                )

                Spacer(Modifier.height(16.dp))
                HowItWorksCard(intervalHours = state.intervalHours)

                Spacer(Modifier.height(12.dp))
                DataSourcesCard()

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Фоновая проверка выполняется с выбранным интервалом (${state.intervalHours} ч), когда есть интернет. Android может откладывать фоновые задачи для экономии заряда.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val SettingsStoreIntervals = listOf(1, 3, 6)

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = "Назад",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}

@Composable
private fun RegionCard(
    state: EgsUiState,
    onClick: () -> Unit,
) {
    val region = state.region
    val value = when {
        region == null -> "Определяется автоматически…"
        region.isAuto -> "Авто (по IP): ${region.name}"
        else -> "${region.name} · выбран вручную"
    }
    val autoCode = state.autoCountryCode
    val subtitle = if (state.regionOverride != null && autoCode != null) {
        "Авто по IP: ${Regions.nameFor(autoCode)}. Нажмите, чтобы изменить регион"
    } else {
        "Страна, для которой Epic Games, Steam и GOG показывают цены"
    }
    PricingCard(
        iconRes = R.drawable.ic_public,
        title = "Регион",
        value = value,
        subtitle = subtitle,
        onClick = onClick,
    )
}

@Composable
private fun CurrencyCard(
    state: EgsUiState,
    onClick: () -> Unit,
) {
    val code = state.currencyOverride
    val value = if (code == null) {
        "Авто (валюта магазинов)"
    } else {
        "$code · ${Currencies.nameFor(code)}"
    }
    val subtitle = if (code == null) {
        "Показывать цены в валюте каждого магазина для выбранного региона"
    } else {
        "Цены в других валютах пересчитываются по курсу и помечаются знаком ≈"
    }
    PricingCard(
        iconRes = R.drawable.ic_currency,
        title = "Валюта",
        value = value,
        subtitle = subtitle,
        onClick = onClick,
    )
}

@Composable
private fun PricingCard(
    iconRes: Int,
    title: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun StoreToggleRow(
    store: StoreId,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(storeColor(store)),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = store.label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun QuietTimeRow(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        val shape = RoundedCornerShape(12.dp)
        Surface(
            modifier = Modifier
                .clip(shape)
                .clickable(role = Role.Button, onClick = onClick),
            shape = shape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = formatMinutes(minutes),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

private fun formatMinutes(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

@Composable
private fun <T> SegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val shape = RoundedCornerShape(10.dp)
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .selectable(selected = isSelected, onClick = { onSelect(value) }, role = Role.RadioButton),
                    shape = shape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = contentColor,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IconOptionCard(
    label: String,
    imageRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = "Иконка «$label»",
                modifier = Modifier.size(68.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RegionPickerDialog(
    regionOverride: String?,
    autoCountryCode: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Text(
                    text = "Регион",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Страна, для которой Epic Games, Steam и GOG показывают цены. Валюта отображения выбирается отдельно.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    item(key = "auto") {
                        RegionRow(
                            title = "Авто (по IP)",
                            subtitle = autoCountryCode?.let {
                                "${Regions.nameFor(it)} · ${Regions.currencySummaryFor(it)}"
                            } ?: "Определить автоматически",
                            selected = regionOverride == null,
                            onClick = { onSelect(null) },
                        )
                    }
                    items(Regions.options, key = { it.countryCode }) { option ->
                        RegionRow(
                            title = option.name,
                            subtitle = "${option.countryCode} · ${option.currencySummary}",
                            selected = regionOverride.equals(option.countryCode, ignoreCase = true),
                            onClick = { onSelect(option.countryCode) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Закрыть", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyPickerDialog(
    currencyOverride: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Text(
                    text = "Валюта",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Цены магазинов пересчитываются в выбранную валюту по курсу. Если валюта магазина совпадает, цена остаётся без «≈».",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    item(key = "auto") {
                        RegionRow(
                            title = "Авто (валюта магазинов)",
                            subtitle = "Без пересчёта — цены в валюте каждого магазина",
                            selected = currencyOverride == null,
                            onClick = { onSelect(null) },
                        )
                    }
                    items(Currencies.options, key = { it.code }) { option ->
                        RegionRow(
                            title = option.name,
                            subtitle = "${option.code} · ${option.symbol}",
                            selected = currencyOverride.equals(option.code, ignoreCase = true),
                            onClick = { onSelect(option.code) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Закрыть", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(4.dp))
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NotificationToggleRow(
    iconRes: Int,
    iconBackground: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun NotificationPermissionWarning(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_error_outline),
                contentDescription = null,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Уведомления запрещены в системе",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Разрешите их для приложения, иначе переключатели не смогут показывать уведомления.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                )
            }
            TextButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text("Открыть", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HowItWorksCard(intervalHours: Int) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(
                text = "Как это работает",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            InfoLine(
                title = "Фоновая проверка",
                body = "С выбранным интервалом ($intervalHours ч) при наличии интернета.",
            )
            InfoLine(
                title = "Напоминания об окончании",
                body = "За 24 часа и за 2 часа до конца временной раздачи Epic Games или Prime Gaming и скидки Epic Games или Steam, если магазин сообщает срок. Для этого должны быть включены уведомления соответствующего раздела.",
            )
            InfoLine(
                title = "Тихие часы",
                body = "Проверки и напоминания в это время переносятся на окончание тихих часов, если акция ещё не закончилась.",
            )
            InfoLine(
                title = "Только новые позиции",
                body = "Повторно об уже показанных раздачах и скидках не сообщаем.",
            )
            InfoLine(
                title = "Первый запуск",
                body = "После включения приложение запоминает текущие позиции без уведомлений.",
            )
            InfoLine(
                title = "Разрешение Android",
                body = "На Android 13 и новее система спросит разрешение при включении переключателя.",
            )
            InfoLine(
                title = "Проверить сейчас",
                body = "Кнопка запускает проверку сразу, не дожидаясь фоновой, и не учитывает тихие часы.",
            )
        }
    }
}

@Composable
private fun DataSourcesCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(
                text = "Что важно знать о данных",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            InfoLine(
                title = "Регион и валюта",
                body = "Регион задаёт страну для цен Epic Games, Steam и GOG. Выбранная валюта пересчитывает все цены по курсу; цены в родной валюте магазина показываются без «≈».",
            )
            InfoLine(
                title = "Курсы валют",
                body = "Загружаются с open.er-api.com и кешируются. Если курса нет, цены остаются в валюте магазинов.",
            )
            InfoLine(
                title = "Humble Bundle",
                body = "Цены витрины обычно указаны в USD и не зависят от ручного выбора региона; при выбранной валюте они пересчитываются по курсу.",
            )
            InfoLine(
                title = "Prime Gaming",
                body = "Бесплатные игры доступны только с подпиской Amazon Prime.",
            )
            InfoLine(
                title = "GOG «Бесплатно»",
                body = "Это бесплатные игры каталога GOG, а не временные раздачи.",
            )
            InfoLine(
                title = "Сроки скидок",
                body = "Epic Games и Steam сообщают дату окончания для части скидок; у остальных позиций, а также у GOG и Humble Bundle срок окончания неизвестен, поэтому для них нет таймера и напоминаний.",
            )
            InfoLine(
                title = "Виджет рабочего стола",
                body = "Показывает до четырёх актуальных или ближайших раздач. Добавьте виджет NerfPrice на рабочий стол через меню лаунчера.",
            )
        }
    }
}

@Composable
private fun InfoLine(title: String, body: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun areNotificationsAllowed(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        } catch (_: ActivityNotFoundException) {
            // На некоторых прошивках нет и этого экрана.
        }
    }
}
