package com.gusgol.homing.feature.listings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.tabularNumbers
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.FactSource
import com.gusgol.homing.core.domain.listing.IptuPeriod
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.platform.rememberTextSharing
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.common_cancel
import com.gusgol.homing.resources.detail_added_by
import com.gusgol.homing.resources.detail_area
import com.gusgol.homing.resources.detail_auto_filled
import com.gusgol.homing.resources.detail_auto_filled_ai
import com.gusgol.homing.resources.detail_change_status
import com.gusgol.homing.resources.detail_city_state
import com.gusgol.homing.resources.detail_delete
import com.gusgol.homing.resources.detail_delete_body
import com.gusgol.homing.resources.detail_delete_confirm
import com.gusgol.homing.resources.detail_delete_failed
import com.gusgol.homing.resources.detail_delete_title
import com.gusgol.homing.resources.detail_description_less
import com.gusgol.homing.resources.detail_description_more
import com.gusgol.homing.resources.detail_edit
import com.gusgol.homing.resources.detail_edited_by
import com.gusgol.homing.resources.detail_label_area
import com.gusgol.homing.resources.detail_label_condo
import com.gusgol.homing.resources.detail_label_iptu
import com.gusgol.homing.resources.detail_label_price
import com.gusgol.homing.resources.detail_label_rent
import com.gusgol.homing.resources.detail_label_sale
import com.gusgol.homing.resources.detail_more
import com.gusgol.homing.resources.detail_open_listing
import com.gusgol.homing.resources.detail_per_month
import com.gusgol.homing.resources.detail_per_year
import com.gusgol.homing.resources.detail_photo
import com.gusgol.homing.resources.detail_photo_counter
import com.gusgol.homing.resources.detail_section_description
import com.gusgol.homing.resources.detail_section_source
import com.gusgol.homing.resources.detail_share
import com.gusgol.homing.resources.detail_someone
import com.gusgol.homing.resources.detail_unknown
import com.gusgol.homing.resources.detail_you
import com.gusgol.homing.resources.listing_needs_review
import com.gusgol.homing.resources.listing_untitled
import com.gusgol.homing.resources.review_error_title
import com.gusgol.homing.resources.review_field_bathrooms
import com.gusgol.homing.resources.review_field_bedrooms
import com.gusgol.homing.resources.review_field_parking
import com.gusgol.homing.resources.review_field_suites
import com.gusgol.homing.resources.review_from_ai
import com.gusgol.homing.resources.review_location_found
import com.gusgol.homing.resources.review_location_missing
import com.gusgol.homing.resources.review_missing_body
import com.gusgol.homing.resources.review_missing_title
import com.gusgol.homing.resources.review_section_details
import com.gusgol.homing.resources.status_interested
import com.gusgol.homing.resources.status_new
import com.gusgol.homing.resources.status_rejected
import com.gusgol.homing.resources.status_visited
import com.gusgol.homing.resources.status_want_visit
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.displayablePhotoUrls
import com.gusgol.homing.ui.components.text
import com.gusgol.homing.ui.components.timeAgo
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

private val ContentMaxWidth = 560.dp
private val GalleryHeight = 288.dp

/** A saved listing: everything known about it, where it came from, and who changed it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingDetailScreen(
    viewModel: ListingDetailViewModel,
    evaluationViewModel: ListingEvaluationViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.detail.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }
    val detail = (loaded as? LoadState.Ready)?.value
    val showDetail = detail != null && !state.deleting && !state.deleted
    Scaffold(
        modifier = modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            if (!showDetail) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(HomingIcons.ArrowBack, contentDescription = stringResource(Res.string.common_back))
                        }
                    },
                    title = {},
                )
            }
        },
        bottomBar = {
            if (showDetail) {
                DetailActions(detail.listing.status, onEdit, viewModel::setStatus)
            }
        },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        when (val current = loaded) {
            LoadState.Loading -> {
                LoadingContent(content)
            }

            is LoadState.Failed -> {
                ErrorContent(
                    stringResource(Res.string.review_error_title),
                    current.error,
                    viewModel::retryLoading,
                    content,
                )
            }

            is LoadState.Ready -> {
                when {
                    // Our own delete removes the listing before we navigate away.
                    state.deleting || state.deleted -> {
                        LoadingContent(content)
                    }

                    current.value == null -> {
                        MessageContent(
                            title = stringResource(Res.string.review_missing_title),
                            body = stringResource(Res.string.review_missing_body),
                            modifier = content,
                        )
                    }

                    else -> {
                        Box(modifier = content, contentAlignment = Alignment.TopCenter) {
                            DetailContent(current.value, state, viewModel, evaluationViewModel, onBack)
                        }
                    }
                }
            }
        }
    }
    if (state.confirmingDelete) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(Res.string.detail_delete_title)) },
            text = { Text(stringResource(Res.string.detail_delete_body)) },
            confirmButton = {
                TextButton(onClick = viewModel::delete) {
                    Text(stringResource(Res.string.detail_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun DetailContent(
    detail: ListingDetail,
    state: ListingDetailUiState,
    viewModel: ListingDetailViewModel,
    evaluationViewModel: ListingEvaluationViewModel,
    onBack: () -> Unit,
) {
    val listing = detail.listing
    val spacing = HomingTheme.spacing
    Column(
        modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()),
    ) {
        Gallery(detail, onBack, viewModel::askToDelete)
        Column(
            modifier = Modifier.padding(horizontal = spacing.pageMargin, vertical = spacing.gutterLg),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterLg),
        ) {
            Header(detail)
            if (listing.extraction.isRunning ||
                listing.extraction.status == ExtractionStatus.Failed ||
                (listing.extraction.status == ExtractionStatus.Partial && !listing.reviewed)
            ) {
                ExtractionCard(
                    listing = listing,
                    canRetry = listing.extraction.canRetry(viewModel.now()),
                    retrying = state.retrying,
                    onRetry = viewModel::retryExtraction,
                )
            }
            MessageBanner(
                message =
                    if (state.deleteFailed) {
                        stringResource(
                            Res.string.detail_delete_failed,
                        )
                    } else {
                        state.error.text()
                    },
                isError = true,
            )
            PriceCard(listing)
            PropertyCharacteristics(listing)
            AutoFilledNote(listing)
            Description(listing.facts.description)
            Source(listing, viewModel)
            ListingDetailEvaluation(evaluationViewModel)
            History(detail, viewModel.now())
        }
    }
}

@Composable
private fun Gallery(
    detail: ListingDetail,
    onBack: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    val urls = displayablePhotoUrls(detail.listing.facts.imageUrls)
    val sourceUrl = detail.listing.source.url
    val sharing = rememberTextSharing()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (urls.isEmpty()) 64.dp else GalleryHeight)
                .background(if (urls.isEmpty()) colors.surface else colors.surfaceContainerHigh),
    ) {
        if (urls.isNotEmpty()) {
            val pager = rememberPagerState { urls.size }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(HomingIcons.Image, contentDescription = null, tint = colors.onSurfaceVariant)
                    AsyncImage(
                        model = urls[page],
                        contentDescription = stringResource(Res.string.detail_photo, page + 1, urls.size),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            if (urls.size > 1) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.gutterMd),
                    shape = CircleShape,
                    color = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface,
                ) {
                    Text(
                        stringResource(Res.string.detail_photo_counter, pager.currentPage + 1, urls.size),
                        modifier = Modifier.padding(horizontal = spacing.gutterMd, vertical = spacing.gutterXs),
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutterMd, vertical = spacing.gutterSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GalleryButton(HomingIcons.ArrowBack, Res.string.common_back, onBack)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
                if (sourceUrl != null) {
                    GalleryButton(HomingIcons.Share, Res.string.detail_share) { sharing.share(sourceUrl) }
                }
                if (detail.canDelete) DetailMenu(onDelete)
            }
        }
    }
}

@Composable
private fun GalleryButton(
    icon: ImageVector,
    label: StringResource,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.surfaceContainerLowest,
                contentColor = colors.onSurface,
            ),
    ) {
        Icon(icon, contentDescription = stringResource(label))
    }
}

@Composable
private fun DetailMenu(onDelete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        GalleryButton(HomingIcons.MoreVert, Res.string.detail_more) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.detail_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        HomingIcons.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun DetailActions(
    currentStatus: ListingStatus,
    onEdit: () -> Unit,
    onSetStatus: (ListingStatus) -> Unit,
) {
    val spacing = HomingTheme.spacing
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier =
                    Modifier
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterSm),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(stringResource(Res.string.detail_edit), textAlign = TextAlign.Center)
                }
                Box(Modifier.weight(1f)) {
                    Button(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.detail_change_status), textAlign = TextAlign.Center)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        ListingStatus.entries.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(statusText(status)) },
                                leadingIcon = { RadioButton(selected = status == currentStatus, onClick = null) },
                                onClick = {
                                    expanded = false
                                    onSetStatus(status)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(detail: ListingDetail) {
    val listing = detail.listing
    val facts = listing.facts
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    val cityRegion =
        if (facts.city != null && facts.state != null) {
            stringResource(Res.string.detail_city_state, facts.city, facts.state)
        } else {
            facts.city ?: facts.state
        }
    val address = listOfNotNull(facts.address, facts.neighborhood, cityRegion).joinToString(" · ")
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f, fill = false),
                shape = CircleShape,
                color = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.gutterMd, vertical = spacing.gutterXs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.gutterXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (listing.status == ListingStatus.WantToVisit) {
                        Icon(HomingIcons.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(statusText(listing.status), style = MaterialTheme.typography.labelMedium)
                }
            }
            detail.searchName?.let {
                Text(
                    it,
                    modifier = Modifier.weight(1f, fill = false).padding(start = spacing.gutterSm),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    textAlign = TextAlign.End,
                )
            }
        }
        Text(
            facts.title ?: listing.source.host ?: stringResource(Res.string.listing_untitled),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (address.isNotEmpty()) {
            Text(address, style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        if (address.isEmpty() || facts.location == null) {
            Text(
                stringResource(
                    if (facts.location !=
                        null
                    ) {
                        Res.string.review_location_found
                    } else {
                        Res.string.review_location_missing
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        if (!listing.reviewed && !listing.extraction.isRunning) {
            Text(
                stringResource(Res.string.listing_needs_review),
                style = MaterialTheme.typography.labelMedium,
                color = colors.tertiary,
            )
        }
    }
}

@Composable
private fun PriceCard(listing: Listing) {
    val facts = listing.facts
    val spacing = HomingTheme.spacing
    val priceLabel =
        when (facts.listingType) {
            ListingType.Sale -> Res.string.detail_label_sale
            ListingType.Rent -> Res.string.detail_label_rent
            null -> Res.string.detail_label_price
        }
    val price = facts.price?.let(BrNumbers::formatMoney)
    ListingDetailCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                FactLabel(priceLabel)
                SuggestedFact(listing, FactField.Price)
            }
            Text(
                price ?: stringResource(Res.string.detail_unknown),
                modifier = Modifier.weight(1.8f),
                color =
                    if (price ==
                        null
                    ) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                style = MaterialTheme.typography.headlineLarge.tabularNumbers(),
                textAlign = TextAlign.End,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterMd)) {
            DetailFact(
                label = Res.string.detail_label_condo,
                value = facts.condoFee?.let { stringResource(Res.string.detail_per_month, BrNumbers.formatMoney(it)) },
                listing = listing,
                field = FactField.CondoFee,
                modifier = Modifier.weight(1f),
            )
            DetailFact(
                label = Res.string.detail_label_iptu,
                value = iptu(facts.iptu, facts.iptuPeriod),
                listing = listing,
                field = FactField.Iptu,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private data class PropertyCharacteristic(
    val label: StringResource,
    val value: String?,
    val field: FactField,
    val icon: ImageVector,
)

@Composable
private fun PropertyCharacteristics(listing: Listing) {
    val facts = listing.facts
    val spacing = HomingTheme.spacing
    val items =
        listOf(
            PropertyCharacteristic(
                Res.string.detail_label_area,
                facts.areaM2?.let { stringResource(Res.string.detail_area, BrNumbers.formatDecimal(it)) },
                FactField.Area,
                HomingIcons.Ruler,
            ),
            PropertyCharacteristic(
                Res.string.review_field_bedrooms,
                facts.bedrooms?.toString(),
                FactField.Bedrooms,
                HomingIcons.Bed,
            ),
            PropertyCharacteristic(
                Res.string.review_field_suites,
                facts.suites?.toString(),
                FactField.Suites,
                HomingIcons.Bed,
            ),
            PropertyCharacteristic(
                Res.string.review_field_bathrooms,
                facts.bathrooms?.toString(),
                FactField.Bathrooms,
                HomingIcons.Bathtub,
            ),
            PropertyCharacteristic(
                Res.string.review_field_parking,
                facts.parkingSpaces?.toString(),
                FactField.Parking,
                HomingIcons.Car,
            ),
        )
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
        ListingDetailHeading(Res.string.review_section_details)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f) 2 else 3
            Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
                items.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
                    ) {
                        row.forEach { item ->
                            ListingDetailCard(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = MaterialTheme.shapes.medium,
                                compact = true,
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                DetailFact(item.label, item.value, listing, item.field, valueFirst = true)
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailFact(
    label: StringResource,
    value: String?,
    listing: Listing,
    field: FactField,
    modifier: Modifier = Modifier,
    valueFirst: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        if (!valueFirst) FactLabel(label)
        Text(
            value ?: stringResource(Res.string.detail_unknown),
            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
            color =
                if (value ==
                    null
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
        if (valueFirst) FactLabel(label)
        SuggestedFact(listing, field)
    }
}

@Composable
private fun FactLabel(label: StringResource) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SuggestedFact(
    listing: Listing,
    field: FactField,
) {
    if (listing.sourceOf(field) == FactSource.Ai) {
        Text(
            stringResource(Res.string.review_from_ai),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}

@Composable
internal fun ListingDetailHeading(
    title: StringResource,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
internal fun ListingDetailCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    compact: Boolean = false,
    toned: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = HomingTheme.spacing
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = if (toned) colors.surfaceContainerLow else colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(if (compact) spacing.gutterSm + spacing.gutterXs else spacing.gutterMd),
            verticalArrangement = Arrangement.spacedBy(if (compact) spacing.gutterXs else spacing.gutterSm),
            content = content,
        )
    }
}

@Composable
private fun Description(description: String?) {
    val spacing = HomingTheme.spacing
    var expanded by rememberSaveable(description) { mutableStateOf(false) }
    var overflows by rememberSaveable(description) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
        ListingDetailHeading(Res.string.detail_section_description)
        Text(
            text = description ?: stringResource(Res.string.detail_unknown),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (overflows || expanded) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    stringResource(
                        if (expanded) Res.string.detail_description_less else Res.string.detail_description_more,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Source(
    listing: Listing,
    viewModel: ListingDetailViewModel,
) {
    if (listing.source.type == SourceType.Image) {
        val image by viewModel.sourceImage.collectAsStateWithLifecycle()
        ListingDetailCard(toned = true) {
            FactLabel(Res.string.detail_section_source)
            SourceImageCard(image, viewModel::loadSourceImage)
        }
        return
    }
    val url = listing.source.url ?: return
    val uriHandler = LocalUriHandler.current
    val spacing = HomingTheme.spacing
    ListingDetailCard(toned = true) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.gutterXs)) {
                FactLabel(Res.string.detail_section_source)
                Text(listing.source.host ?: url, style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                // Capture and Security Rules validate stored links as HTTP(S).
                onClick = {
                    try {
                        uriHandler.openUri(url)
                    } catch (_: IllegalArgumentException) {
                        // No app can open this URI.
                    }
                },
                modifier = Modifier.weight(1.3f, fill = false),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(stringResource(Res.string.detail_open_listing), modifier = Modifier.weight(1f, fill = false))
                Icon(
                    HomingIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.padding(start = spacing.gutterXs).size(16.dp),
                )
            }
        }
        if (listing.source.host != null) {
            Text(
                text = url,
                style = HomingTheme.extendedTypography.monoSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AutoFilledNote(listing: Listing) {
    val sources = FactField.entries.mapNotNull(listing::sourceOf)
    if (sources.isEmpty()) return
    Text(
        text =
            stringResource(
                if (FactSource.Ai in sources) Res.string.detail_auto_filled_ai else Res.string.detail_auto_filled,
            ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun iptu(
    value: Money?,
    period: IptuPeriod?,
): String? {
    val amount = value?.let(BrNumbers::formatMoney) ?: return null
    return when (period) {
        IptuPeriod.Monthly -> stringResource(Res.string.detail_per_month, amount)
        IptuPeriod.Yearly -> stringResource(Res.string.detail_per_year, amount)
        null -> amount
    }
}

@Composable
private fun History(
    detail: ListingDetail,
    now: Instant,
) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        Text(
            stringResource(Res.string.detail_added_by, name(detail.addedBy), timeAgo(detail.listing.createdAt, now)),
            style = style,
            color = color,
        )
        detail.editedBy?.let {
            Text(
                stringResource(Res.string.detail_edited_by, name(it), timeAgo(detail.listing.updatedAt, now)),
                style = style,
                color = color,
            )
        }
    }
}

@Composable
internal fun name(person: Person): String =
    when (person) {
        Person.You -> stringResource(Res.string.detail_you)
        is Person.Member -> person.name
        Person.Someone -> stringResource(Res.string.detail_someone)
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
