package com.gusgol.homing.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gusgol.homing.core.designsystem.component.HomingBadge
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.status_interested
import com.gusgol.homing.resources.status_new
import com.gusgol.homing.resources.status_rejected
import com.gusgol.homing.resources.status_visited
import com.gusgol.homing.resources.status_want_visit
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ListingStatusBadge(
    status: ListingStatus,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val surface =
        when (status) {
            ListingStatus.WantToVisit -> colors.primary
            ListingStatus.Interested -> colors.secondaryContainer
            ListingStatus.New, ListingStatus.Visited, ListingStatus.Rejected -> colors.surfaceContainerLowest
        }
    HomingBadge(statusText(status), surface, modifier)
}

@Composable
internal fun statusText(status: ListingStatus): String =
    stringResource(
        when (status) {
            ListingStatus.New -> Res.string.status_new
            ListingStatus.Interested -> Res.string.status_interested
            ListingStatus.WantToVisit -> Res.string.status_want_visit
            ListingStatus.Visited -> Res.string.status_visited
            ListingStatus.Rejected -> Res.string.status_rejected
        },
    )
