package com.gusgol.homing.feature.searches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.tabularNumbers
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.listing_bedrooms
import com.gusgol.homing.resources.listing_needs_review
import com.gusgol.homing.resources.listing_parking
import com.gusgol.homing.resources.listing_read_failed
import com.gusgol.homing.resources.listing_reading
import com.gusgol.homing.resources.listing_source_image
import com.gusgol.homing.resources.listing_untitled
import com.gusgol.homing.resources.status_interested
import com.gusgol.homing.resources.status_new
import com.gusgol.homing.resources.status_rejected
import com.gusgol.homing.resources.status_visited
import com.gusgol.homing.resources.status_want_visit
import com.gusgol.homing.ui.components.displayablePhotoUrls
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A listing in the Search list: cover photo, title or address, place, price, main metrics and status.
 * Every fact may be missing, so each line only shows what the listing has; ratings join with #11.
 */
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
        Column {
            Cover(listing)
            Column(
                modifier = Modifier.padding(HomingTheme.spacing.gutterMd),
                verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
            ) {
                Details(listing)
            }
        }
    }
}

/** The first photo the source published; a quiet placeholder when there is none or it fails to load. */
@Composable
private fun Cover(listing: Listing) {
    val colors = MaterialTheme.colorScheme
    val url = displayablePhotoUrls(listing.facts.imageUrls).firstOrNull()
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CoverHeight)
                .background(colors.surfaceContainerLow)
                .testTag(if (url == null) ListingCardTags.NO_PHOTO else ListingCardTags.COVER),
    ) {
        var failed by remember(url) { mutableStateOf(false) }
        if (url == null || failed) {
            Icon(
                HomingIcons.Home,
                contentDescription = null,
                tint = colors.outline,
                modifier = Modifier.size(HomingTheme.spacing.section),
            )
        }
        if (url != null) {
            AsyncImage(
                model = url,
                // Decorative: the card's text already names the listing.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Details(listing: Listing) {
    val facts = listing.facts
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(
            when (listing.status) {
                ListingStatus.New -> Res.string.status_new
                ListingStatus.Interested -> Res.string.status_interested
                ListingStatus.WantToVisit -> Res.string.status_want_visit
                ListingStatus.Visited -> Res.string.status_visited
                ListingStatus.Rejected -> Res.string.status_rejected
            },
        ),
        style = MaterialTheme.typography.labelMedium,
        color = colors.primary,
    )
    statusLabel(listing)?.let {
        Text(it, style = MaterialTheme.typography.labelMedium, color = colors.tertiary)
    }
    val place = listing.place()
    Text(
        text = listingTitle(listing),
        style = MaterialTheme.typography.titleMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    // The place, unless the title already fell back to it.
    if (place != null && (facts.title != null || facts.address != null)) {
        Text(
            text = place,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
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

/** A one-line listing for the map preview: title, place and price, opening the detail on tap. */
@Composable
internal fun CompactListingRow(
    listing: Listing,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val facts = listing.facts
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(HomingTheme.spacing.gutterSm),
            verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
        ) {
            Text(
                text = listingTitle(listing),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details =
                listOfNotNull(
                    facts.price?.let { BrNumbers.formatMoney(it) },
                    facts.areaM2?.let { "${BrNumbers.formatDecimal(it)} m²" },
                    facts.bedrooms?.let { pluralStringResource(Res.plurals.listing_bedrooms, it, it) },
                    listing.place().takeIf { facts.title != null || facts.address != null },
                )
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The best name a listing has: title, address, place, site, or "untitled". Never invented. */
@Composable
internal fun listingTitle(listing: Listing): String =
    listing.facts.title
        ?: listing.facts.address
        ?: listing.place()
        ?: listing.source.host
        ?: stringResource(Res.string.listing_untitled)

/** Neighborhood and city as the source gave them, e.g. "Pinheiros, São Paulo". */
internal fun Listing.place(): String? =
    listOfNotNull(facts.neighborhood, facts.city)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(", ")
        .ifEmpty { null }

internal object ListingCardTags {
    const val COVER = "listing_card_cover"
    const val NO_PHOTO = "listing_card_no_photo"
}

private val CoverHeight = 160.dp

@Composable
private fun statusLabel(listing: Listing): String? =
    when {
        listing.extraction.isRunning -> stringResource(Res.string.listing_reading)
        listing.reviewed -> null
        listing.extraction.status == ExtractionStatus.Failed -> stringResource(Res.string.listing_read_failed)
        else -> stringResource(Res.string.listing_needs_review)
    }
