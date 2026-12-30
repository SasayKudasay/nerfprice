package dev.ars.egsfreebies.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.StoreId

sealed interface ShareTarget {
    data class FreebieItem(val item: Freebie) : ShareTarget
    data class DealItem(val item: Deal) : ShareTarget

    val title: String
        get() = when (this) {
            is FreebieItem -> item.title
            is DealItem -> item.title
        }

    val store: StoreId
        get() = when (this) {
            is FreebieItem -> item.store
            is DealItem -> item.store
        }
}

fun buildShareText(context: Context, target: ShareTarget): String = when (target) {
    is ShareTarget.FreebieItem -> {
        val item = target.item
        context.getString(R.string.share_text_freebie, item.title, item.store.label, item.url)
    }
    is ShareTarget.DealItem -> {
        val deal = target.item
        if (deal.isFree) {
            context.getString(R.string.share_text_freebie, deal.title, deal.store.label, deal.url)
        } else {
            context.getString(R.string.share_text_deal, deal.title, deal.discountPercent, deal.store.label, deal.url)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareOfferSheet(
    target: ShareTarget,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.share_sheet_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = target.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.share_action),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    }
}
