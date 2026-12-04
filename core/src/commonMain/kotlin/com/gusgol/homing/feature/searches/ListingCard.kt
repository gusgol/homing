package com.gusgol.homing.feature.searches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.tabularNumbers
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.listing_bedrooms
import com.gusgol.homing.resources.listing_needs_review
import com.gusgol.homing.resources.listing_parking
import com.gusgol.homing.resources.listing_read_failed
import com.gusgol.homing.resources.listing_reading
import com.gusgol.homing.resources.listing_source_image
import com.gusgol.homing.resources.listing_untitled
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A compact listing card; photos, ratings, and status join it with #9 and #11. */
@Composable
internal fun ListingCard(
    listing: Listing,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val facts = listing.facts
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(HomingTheme.spacing.gutterMd),
            verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
        ) {
            statusLabel(listing)?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = colors.tertiary)
            }
            Text(
                text = facts.title ?: listing.source.host ?: stringResource(Res.string.listing_untitled),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            facts.price?.let {
                Text(
                    text = BrNumbers.formatMoney(it),
                    style = MaterialTheme.typography.titleLarge.tabularNumbers(),
                    color = colors.primary,
                )
            }
            val metrics =
                listOfNotNull(
                    facts.areaM2?.let { "${BrNumbers.formatDecimal(it)} m²" },
                    facts.bedrooms?.let { pluralStringResource(Res.plurals.listing_bedrooms, it, it) },
                    facts.parkingSpaces?.let { pluralStringResource(Res.plurals.listing_parking, it, it) },
                )
            if (metrics.isNotEmpty()) {
                Text(
                    text = metrics.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = colors.onSurfaceVariant,
                )
            }
            if (listing.source.type == SourceType.Image) {
                Text(
                    text = stringResource(Res.string.listing_source_image),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            listing.source.host?.let {
                Text(
                    text = it,
                    style = HomingTheme.extendedTypography.monoSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun statusLabel(listing: Listing): String? =
    when {
        listing.extraction.isRunning -> stringResource(Res.string.listing_reading)
        listing.reviewed -> null
        listing.extraction.status == ExtractionStatus.Failed -> stringResource(Res.string.listing_read_failed)
        else -> stringResource(Res.string.listing_needs_review)
    }
