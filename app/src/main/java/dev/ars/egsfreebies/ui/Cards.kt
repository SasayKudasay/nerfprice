package dev.ars.egsfreebies.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Dates
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.StoreId
import java.time.Instant

private val StoreCardShape = RoundedCornerShape(20.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.cardClick(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val shareLabel = stringResource(R.string.share_action)
    return combinedClickable(
        role = Role.Button,
        onLongClickLabel = if (onLongClick != null) shareLabel else null,
        onLongClick = onLongClick?.let { callback ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                callback()
            }
        },
        onClick = onClick,
    )
}

@Composable
fun storeColor(store: StoreId): Color {
    val extra = LocalEgsExtraColors.current
    return when (store) {
        StoreId.EPIC -> extra.epic
        StoreId.STEAM -> extra.steam
        StoreId.GOG -> extra.gog
        StoreId.PRIME -> extra.prime
        StoreId.HUMBLE -> extra.humble
    }
}

@Composable
private fun ActionPill(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_open_in_new),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, isCurrent: Boolean) {
    val extra = LocalEgsExtraColors.current
    Surface(
        color = if (isCurrent) extra.freeContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isCurrent) extra.onFreeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StoreChip(store: StoreId) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(storeColor(store)),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = store.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun CalendarTextButton(
    onClick: () -> Unit,
    label: String = stringResource(R.string.calendar_add_to_calendar),
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun deadlineColor(end: Instant, now: Instant): Color =
    if (Dates.isEndingSoon(end, now)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
fun FreebieCard(
    item: Freebie,
    isCurrent: Boolean,
    compact: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onAddToCalendar: (() -> Unit)? = null,
    calendarLabel: String = stringResource(R.string.calendar_add_to_calendar),
) {
    val now = Instant.now()
    val dateText = if (isCurrent) {
        val remaining = Dates.remainingText(item.end, now)
        if (remaining != null) {
            stringResource(R.string.dates_until_with_remaining, item.endText, remaining)
        } else {
            stringResource(R.string.dates_until, item.endText)
        }
    } else {
        stringResource(R.string.card_freebie_period, item.startText, item.endText)
    }
    val urgent = isCurrent && Dates.isEndingSoon(item.end, now)

    if (compact) {
        CompactFreebieCard(
            item = item,
            isCurrent = isCurrent,
            dateText = dateText,
            urgent = urgent,
            onOpen = onOpen,
            onLongPress = onLongPress,
            onAddToCalendar = onAddToCalendar,
            calendarLabel = calendarLabel,
            modifier = modifier,
        )
        return
    }

    if (item.store == StoreId.PRIME) {
        WideFreebieCard(
            item = item,
            isCurrent = isCurrent,
            dateText = dateText,
            urgent = urgent,
            onOpen = onOpen,
            onLongPress = onLongPress,
            onAddToCalendar = onAddToCalendar,
            calendarLabel = calendarLabel,
            modifier = modifier,
        )
        return
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .cardClick(onClick = onOpen, onLongClick = onLongPress),
        shape = StoreCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(112.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp)),
                ) {
                    RemoteImage(
                        primaryUrl = item.imageUrl,
                        contentDescription = stringResource(R.string.common_cover_description, item.title),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(text = if (isCurrent) stringResource(R.string.label_now) else stringResource(R.string.label_soon), isCurrent = isCurrent)
                        StoreChip(store = item.store)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                    ActionPill(label = item.store.actionLabel)
                }
            }
            if (onAddToCalendar != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                ) {
                    CalendarTextButton(onClick = onAddToCalendar, label = calendarLabel)
                }
            }
        }
    }
}

@Composable
private fun WideFreebieCard(
    item: Freebie,
    isCurrent: Boolean,
    dateText: String,
    urgent: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    onAddToCalendar: (() -> Unit)?,
    calendarLabel: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .cardClick(onClick = onOpen, onLongClick = onLongPress),
        shape = StoreCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                RemoteImage(
                    primaryUrl = item.imageUrl,
                    contentDescription = stringResource(R.string.common_cover_description, item.title),
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (isCurrent) {
                            LocalEgsExtraColors.current.freeContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (isCurrent) {
                            LocalEgsExtraColors.current.onFreeContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = if (isCurrent) stringResource(R.string.label_now) else stringResource(R.string.label_soon),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(storeColor(item.store)),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = item.store.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionPill(label = item.store.actionLabel)
                }
                if (onAddToCalendar != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                    ) {
                        CalendarTextButton(onClick = onAddToCalendar, label = calendarLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactFreebieCard(
    item: Freebie,
    isCurrent: Boolean,
    dateText: String,
    urgent: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    onAddToCalendar: (() -> Unit)?,
    calendarLabel: String,
    modifier: Modifier = Modifier,
) {
    val extra = LocalEgsExtraColors.current
    val thumbWidth = if (item.store == StoreId.PRIME) 104.dp else 58.dp
    val thumbHeight = if (item.store == StoreId.PRIME) 59.dp else 78.dp
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .cardClick(onClick = onOpen, onLongClick = onLongPress),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                RemoteImage(
                    primaryUrl = item.imageUrl,
                    contentDescription = stringResource(R.string.common_cover_description, item.title),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isCurrent) extra.freeContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (isCurrent) extra.onFreeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = if (isCurrent) stringResource(R.string.label_now) else stringResource(R.string.label_soon),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(storeColor(item.store)),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = item.store.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onAddToCalendar != null) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onAddToCalendar,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = calendarLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            if (onAddToCalendar == null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_open_in_new),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
fun DealCard(
    deal: Deal,
    compact: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onAddToCalendar: (() -> Unit)? = null,
) {
    if (compact) {
        CompactDealCard(
            deal = deal,
            onOpen = onOpen,
            onLongPress = onLongPress,
            modifier = modifier,
            onAddToCalendar = onAddToCalendar,
        )
        return
    }
    val extra = LocalEgsExtraColors.current
    val isFree = deal.isFree
    val now = Instant.now()
    val end = deal.end?.takeIf { it.isAfter(now) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .cardClick(onClick = onOpen, onLongClick = onLongPress),
        shape = StoreCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(deal.imageAspectRatio)) {
                RemoteImage(
                    primaryUrl = deal.imageUrl,
                    fallbackUrl = deal.fallbackImageUrl,
                    contentDescription = stringResource(R.string.common_cover_description, deal.title),
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    color = if (isFree) extra.freeContainer else extra.discountContainer,
                    contentColor = if (isFree) extra.onFreeContainer else extra.onDiscountContainer,
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Text(
                        text = if (isFree) stringResource(R.string.label_free) else "−${deal.discountPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Text(
                    text = deal.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (end != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = Dates.deadlineText(end, now),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            color = deadlineColor(end, now),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (onAddToCalendar != null) {
                            Spacer(Modifier.width(8.dp))
                            CalendarTextButton(onClick = onAddToCalendar, label = stringResource(R.string.calendar_short))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(modifier = Modifier.weight(1f)) {
                        if (isFree) {
                            Text(
                                text = stringResource(R.string.label_free),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = extra.free,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                            if (deal.originalPrice.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                OriginalPrice(deal.originalPrice)
                            }
                        } else {
                            Text(
                                text = deal.finalPrice.ifEmpty { "—" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alignByBaseline().weight(1f, fill = false),
                            )
                            if (deal.originalPrice.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                OriginalPrice(deal.originalPrice)
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    ActionPill(label = deal.store.actionLabel)
                }
            }
        }
    }
}

@Composable
private fun CompactDealCard(
    deal: Deal,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onAddToCalendar: (() -> Unit)? = null,
) {
    val extra = LocalEgsExtraColors.current
    val isFree = deal.isFree
    val aspect = deal.imageAspectRatio.coerceIn(1.15f, 2.2f)
    val now = Instant.now()
    val end = deal.end?.takeIf { it.isAfter(now) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .cardClick(onClick = onOpen, onLongClick = onLongPress),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                RemoteImage(
                    primaryUrl = deal.imageUrl,
                    fallbackUrl = deal.fallbackImageUrl,
                    contentDescription = stringResource(R.string.common_cover_description, deal.title),
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                    color = if (isFree) extra.freeContainer else extra.discountContainer,
                    contentColor = if (isFree) extra.onFreeContainer else extra.onDiscountContainer,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = if (isFree) stringResource(R.string.label_free) else "−${deal.discountPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deal.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (isFree) stringResource(R.string.label_free) else deal.finalPrice.ifEmpty { "—" },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isFree) extra.free else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (deal.originalPrice.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = deal.originalPrice,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (end != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = Dates.deadlineText(end, now),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = deadlineColor(end, now),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (onAddToCalendar != null) {
                            IconButton(
                                onClick = onAddToCalendar,
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_calendar),
                                    contentDescription = stringResource(R.string.calendar_short),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_open_in_new),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun RowScope.OriginalPrice(price: String) {
    Text(
        text = price,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textDecoration = TextDecoration.LineThrough,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.alignByBaseline().weight(1f, fill = false),
    )
}
