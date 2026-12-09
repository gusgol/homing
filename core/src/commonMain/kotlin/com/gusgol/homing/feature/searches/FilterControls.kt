package com.gusgol.homing.feature.searches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.ListingFilter
import com.gusgol.homing.core.domain.listing.ListingSort
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_cancel
import com.gusgol.homing.resources.filter_active
import com.gusgol.homing.resources.filter_all
import com.gusgol.homing.resources.filter_apply
import com.gusgol.homing.resources.filter_area
import com.gusgol.homing.resources.filter_bedrooms
import com.gusgol.homing.resources.filter_invalid
import com.gusgol.homing.resources.filter_location
import com.gusgol.homing.resources.filter_max_area
import com.gusgol.homing.resources.filter_max_price
import com.gusgol.homing.resources.filter_min_area
import com.gusgol.homing.resources.filter_min_price
import com.gusgol.homing.resources.filter_no
import com.gusgol.homing.resources.filter_price
import com.gusgol.homing.resources.filter_rating
import com.gusgol.homing.resources.filter_recent
import com.gusgol.homing.resources.filter_reset
import com.gusgol.homing.resources.filter_sort
import com.gusgol.homing.resources.filter_status
import com.gusgol.homing.resources.filter_title
import com.gusgol.homing.resources.filter_yes
import com.gusgol.homing.resources.status_interested
import com.gusgol.homing.resources.status_new
import com.gusgol.homing.resources.status_rejected
import com.gusgol.homing.resources.status_visited
import com.gusgol.homing.resources.status_want_visit
import com.gusgol.homing.ui.components.statusText
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FilterControls(
    filter: ListingFilter,
    onFilter: (ListingFilter) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val hasFilters = filter.copy(query = "") != ListingFilter()
    var sortOpen by remember { mutableStateOf(false) }
    FlowRow(
        modifier = Modifier.padding(horizontal = HomingTheme.spacing.pageMargin),
        horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm),
    ) {
        OutlinedButton(onClick = { open = true }) {
            Text(stringResource(if (!hasFilters) Res.string.filter_title else Res.string.filter_active))
        }
        Box {
            OutlinedButton(onClick = { sortOpen = true }) { Text(sortLabel(filter.sort)) }
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                ListingSort.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = { Text(sortLabel(sort)) },
                        onClick = {
                            sortOpen = false
                            onFilter(filter.copy(sort = sort))
                        },
                    )
                }
            }
        }
        if (hasFilters) {
            TextButton(onClick = { onFilter(ListingFilter(query = filter.query)) }) {
                Text(stringResource(Res.string.filter_reset))
            }
        }
    }
    if (filter.copy(query = "", sort = ListingSort.Newest) != ListingFilter()) {
        val summary =
            listOfNotNull(
                filter.status?.let { statusText(it) },
                filter.minimumPrice?.let {
                    "${stringResource(Res.string.filter_min_price)}: " + BrNumbers.formatAmount(it)
                },
                filter.maximumPrice?.let {
                    "${stringResource(Res.string.filter_max_price)}: " + BrNumbers.formatAmount(it)
                },
                filter.minimumArea?.let {
                    "${stringResource(Res.string.filter_min_area)}: " + BrNumbers.formatDecimal(it)
                },
                filter.maximumArea?.let {
                    "${stringResource(Res.string.filter_max_area)}: " + BrNumbers.formatDecimal(it)
                },
                filter.bedrooms?.let { "${stringResource(Res.string.filter_bedrooms)}: $it" },
                filter.hasLocation?.let { locationLabel(it) },
            )
        Text(
            summary.joinToString(" · "),
            modifier = Modifier.padding(horizontal = HomingTheme.spacing.pageMargin),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (open) {
        FilterDialog(filter, onDismiss = { open = false }, onApply = {
            onFilter(it)
            open = false
        })
    }
}

@Composable
private fun FilterDialog(
    initial: ListingFilter,
    onDismiss: () -> Unit,
    onApply: (ListingFilter) -> Unit,
) {
    var status by remember { mutableStateOf(initial.status) }
    var location by remember { mutableStateOf(initial.hasLocation) }
    var sort by remember { mutableStateOf(initial.sort) }
    var minPrice by remember { mutableStateOf(initial.minimumPrice?.let(BrNumbers::formatAmount) ?: "") }
    var maxPrice by remember { mutableStateOf(initial.maximumPrice?.let(BrNumbers::formatAmount) ?: "") }
    var minArea by remember { mutableStateOf(initial.minimumArea?.let(BrNumbers::formatDecimal) ?: "") }
    var maxArea by remember { mutableStateOf(initial.maximumArea?.let(BrNumbers::formatDecimal) ?: "") }
    var bedrooms by remember { mutableStateOf(initial.bedrooms?.toString() ?: "") }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.filter_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
            ) {
                val minPriceLabel = stringResource(Res.string.filter_min_price)
                val maxPriceLabel = stringResource(Res.string.filter_max_price)
                val minAreaLabel = stringResource(Res.string.filter_min_area)
                val maxAreaLabel = stringResource(Res.string.filter_max_area)
                val bedroomsLabel = stringResource(Res.string.filter_bedrooms)
                Choice(
                    stringResource(Res.string.filter_status),
                    status?.let { statusText(it) } ?: stringResource(Res.string.filter_all),
                    listOf(null to stringResource(Res.string.filter_all)) +
                        ListingStatus.entries.map { it to statusText(it) },
                    { status = it },
                )
                Choice(
                    stringResource(Res.string.filter_location),
                    locationLabel(location),
                    listOf(null to locationLabel(null), true to locationLabel(true), false to locationLabel(false)),
                    {
                        location =
                            it
                    },
                )
                Choice(
                    stringResource(Res.string.filter_sort),
                    sortLabel(sort),
                    ListingSort.entries.map {
                        it to
                            sortLabel(it)
                    },
                    { sort = it },
                )
                Text(minPriceLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    minPrice,
                    { minPrice = it },
                    modifier = Modifier.semantics { contentDescription = minPriceLabel },
                )
                Text(maxPriceLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    maxPrice,
                    { maxPrice = it },
                    modifier = Modifier.semantics { contentDescription = maxPriceLabel },
                )
                Text(minAreaLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    minArea,
                    { minArea = it },
                    modifier = Modifier.semantics { contentDescription = minAreaLabel },
                )
                Text(maxAreaLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    maxArea,
                    { maxArea = it },
                    modifier = Modifier.semantics { contentDescription = maxAreaLabel },
                )
                Text(bedroomsLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    bedrooms,
                    { bedrooms = it },
                    modifier = Modifier.semantics { contentDescription = bedroomsLabel },
                )
                if (invalid) Text(stringResource(Res.string.filter_invalid), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lo = BrNumbers.parseMoney(minPrice)
                val hi = BrNumbers.parseMoney(maxPrice)
                val areaLo = BrNumbers.parseDecimal(minArea)
                val areaHi = BrNumbers.parseDecimal(maxArea)
                val beds = BrNumbers.parseCount(bedrooms)
                invalid = (minPrice.isNotBlank() && lo == null) || (maxPrice.isNotBlank() && hi == null) ||
                    (minArea.isNotBlank() && areaLo == null) || (maxArea.isNotBlank() && areaHi == null) ||
                    (bedrooms.isNotBlank() && beds == null) || (lo != null && hi != null && lo > hi) ||
                    (areaLo != null && areaHi != null && areaLo > areaHi)
                if (!invalid) {
                    onApply(
                        ListingFilter(status, lo, hi, areaLo, areaHi, beds, location, sort, initial.query),
                    )
                }
            }) { Text(stringResource(Res.string.filter_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

@Composable
private fun <T> Choice(
    label: String,
    selected: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("$label: $selected") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    onSelect(value)
                    expanded =
                        false
                })
            }
        }
    }
}

@Composable private fun locationLabel(value: Boolean?) =
    stringResource(
        when (value) {
            true -> Res.string.filter_yes
            false -> Res.string.filter_no
            null -> Res.string.filter_all
        },
    )

@Composable private fun sortLabel(value: ListingSort) =
    stringResource(
        when (value) {
            ListingSort.Newest -> Res.string.filter_recent
            ListingSort.Price -> Res.string.filter_price
            ListingSort.Area -> Res.string.filter_area
            ListingSort.Rating -> Res.string.filter_rating
        },
    )
