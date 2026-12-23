package dev.ars.egsfreebies.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Freebie

private val StoreCardShape = RoundedCornerShape(20.dp)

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
fun FreebieCard(
    item: Freebie,
    isCurrent: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalEgsExtraColors.current
    val dateText = if (isCurrent) {
        "До ${item.endText}"
    } else {
        "С ${item.startText} по ${item.endText}"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .clickable(role = Role.Button, onClick = onOpen),
        shape = StoreCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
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
                    contentDescription = "Обложка: ${item.title}",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    color = if (isCurrent) {
                        extra.freeContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isCurrent) {
                        extra.onFreeContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = if (isCurrent) "Сейчас" else "Скоро",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                ActionPill(label = "В Epic")
            }
        }
    }
}

@Composable
fun DealCard(
    title: String,
    imageUrl: String,
    actionLabel: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackImageUrl: String? = null,
    imageAspectRatio: Float = 16f / 9f,
    discountPercent: Int = 0,
    originalPrice: String = "",
    finalPrice: String = "",
    isFree: Boolean = false,
) {
    val extra = LocalEgsExtraColors.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .clickable(role = Role.Button, onClick = onOpen),
        shape = StoreCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(imageAspectRatio)) {
                RemoteImage(
                    primaryUrl = imageUrl,
                    fallbackUrl = fallbackImageUrl,
                    contentDescription = "Обложка: $title",
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    color = if (isFree) extra.freeContainer else extra.discountContainer,
                    contentColor = if (isFree) extra.onFreeContainer else extra.onDiscountContainer,
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Text(
                        text = if (isFree) "Бесплатно" else "−$discountPercent%",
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row {
                        if (isFree) {
                            Text(
                                text = "Бесплатно",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = extra.free,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                            if (originalPrice.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                OriginalPrice(originalPrice)
                            }
                        } else {
                            Text(
                                text = finalPrice.ifEmpty { "—" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                            if (originalPrice.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                OriginalPrice(originalPrice)
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Spacer(Modifier.weight(1f))
                    ActionPill(label = actionLabel)
                }
            }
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
        modifier = Modifier.alignByBaseline(),
    )
}
