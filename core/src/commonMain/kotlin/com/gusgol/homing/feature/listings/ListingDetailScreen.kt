package com.gusgol.homing.feature.listings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.common_cancel
import com.gusgol.homing.resources.detail_added_by
import com.gusgol.homing.resources.detail_area
import com.gusgol.homing.resources.detail_auto_filled
import com.gusgol.homing.resources.detail_auto_filled_ai
import com.gusgol.homing.resources.detail_city_state
import com.gusgol.homing.resources.detail_delete
import com.gusgol.homing.resources.detail_delete_body
import com.gusgol.homing.resources.detail_delete_confirm
import com.gusgol.homing.resources.detail_delete_failed
import com.gusgol.homing.resources.detail_delete_title
import com.gusgol.homing.resources.detail_edit
import com.gusgol.homing.resources.detail_edited_by
import com.gusgol.homing.resources.detail_label_area
import com.gusgol.homing.resources.detail_label_condo
import com.gusgol.homing.resources.detail_label_iptu
import com.gusgol.homing.resources.detail_label_price
import com.gusgol.homing.resources.detail_more
import com.gusgol.homing.resources.detail_open_listing
import com.gusgol.homing.resources.detail_per_month
import com.gusgol.homing.resources.detail_per_year
import com.gusgol.homing.resources.detail_photo
import com.gusgol.homing.resources.detail_photos
import com.gusgol.homing.resources.detail_section_description
import com.gusgol.homing.resources.detail_section_source
import com.gusgol.homing.resources.detail_someone
import com.gusgol.homing.resources.detail_type_rent
import com.gusgol.homing.resources.detail_type_sale
import com.gusgol.homing.resources.detail_unknown
import com.gusgol.homing.resources.detail_you
import com.gusgol.homing.resources.evaluation_comments
import com.gusgol.homing.resources.evaluation_delete
import com.gusgol.homing.resources.evaluation_empty
import com.gusgol.homing.resources.evaluation_invalid
import com.gusgol.homing.resources.evaluation_policy
import com.gusgol.homing.resources.evaluation_rating
import com.gusgol.homing.resources.evaluation_retry
import com.gusgol.homing.resources.evaluation_send
import com.gusgol.homing.resources.evaluation_stars
import com.gusgol.homing.resources.evaluation_status
import com.gusgol.homing.resources.listing_needs_review
import com.gusgol.homing.resources.listing_untitled
import com.gusgol.homing.resources.review_error_title
import com.gusgol.homing.resources.review_field_address
import com.gusgol.homing.resources.review_field_bathrooms
import com.gusgol.homing.resources.review_field_bedrooms
import com.gusgol.homing.resources.review_field_city
import com.gusgol.homing.resources.review_field_neighborhood
import com.gusgol.homing.resources.review_field_parking
import com.gusgol.homing.resources.review_field_suites
import com.gusgol.homing.resources.review_from_ai
import com.gusgol.homing.resources.review_location_found
import com.gusgol.homing.resources.review_location_missing
import com.gusgol.homing.resources.review_missing_body
import com.gusgol.homing.resources.review_missing_title
import com.gusgol.homing.resources.review_section_details
import com.gusgol.homing.resources.review_section_location
import com.gusgol.homing.resources.review_section_price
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
private val PhotoHeight = 220.dp
private val PhotoWidth = 300.dp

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
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(HomingIcons.ArrowBack, contentDescription = stringResource(Res.string.common_back))
                    }
                },
                title = {},
                actions = {
                    if (detail != null && !state.deleting) {
                        IconButton(onClick = onEdit) {
                            Icon(HomingIcons.Edit, contentDescription = stringResource(Res.string.detail_edit))
                        }
                        if (detail.canDelete) {
                            DetailMenu(onDelete = viewModel::askToDelete)
                        }
                    }
                },
            )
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
                val value = current.value
                when {
                    // Our own delete removes the listing before we navigate away: no "missing" flash.
                    state.deleting || state.deleted -> {
                        LoadingContent(content)
                    }

                    value == null -> {
                        MessageContent(
                            title = stringResource(Res.string.review_missing_title),
                            body = stringResource(Res.string.review_missing_body),
                            modifier = content,
                        )
                    }

                    else -> {
                        Box(modifier = content, contentAlignment = Alignment.TopCenter) {
                            DetailContent(value, state, viewModel, evaluationViewModel)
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
private fun DetailMenu(onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(HomingIcons.MoreVert, contentDescription = stringResource(Res.string.detail_more))
        }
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
private fun DetailContent(
    detail: ListingDetail,
    state: ListingDetailUiState,
    viewModel: ListingDetailViewModel,
    evaluationViewModel: ListingEvaluationViewModel,
) {
    val listing = detail.listing
    val facts = listing.facts
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(vertical = spacing.gutterSm),
        verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
    ) {
        Photos(displayablePhotoUrls(facts.imageUrls))
        Column(
            modifier = Modifier.padding(horizontal = spacing.pageMargin),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
        ) {
            Header(listing)
            EvaluationContent(listing, viewModel, evaluationViewModel)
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
            AutoFilledNote(listing)

            SectionTitle(Res.string.review_section_price)
            FactRows {
                FactRow(
                    Res.string.detail_label_price,
                    facts.price?.let(BrNumbers::formatMoney),
                    listing,
                    FactField.Price,
                )
                FactRow(
                    Res.string.detail_label_condo,
                    facts.condoFee?.let { stringResource(Res.string.detail_per_month, BrNumbers.formatMoney(it)) },
                    listing,
                    FactField.CondoFee,
                )
                FactRow(
                    Res.string.detail_label_iptu,
                    iptu(facts.iptu, facts.iptuPeriod),
                    listing,
                    FactField.Iptu,
                    last = true,
                )
            }

            SectionTitle(Res.string.review_section_details)
            FactRows {
                FactRow(
                    Res.string.detail_label_area,
                    facts.areaM2?.let { stringResource(Res.string.detail_area, BrNumbers.formatDecimal(it)) },
                    listing,
                    FactField.Area,
                )
                FactRow(Res.string.review_field_bedrooms, facts.bedrooms?.toString(), listing, FactField.Bedrooms)
                FactRow(Res.string.review_field_suites, facts.suites?.toString(), listing, FactField.Suites)
                FactRow(Res.string.review_field_bathrooms, facts.bathrooms?.toString(), listing, FactField.Bathrooms)
                FactRow(
                    Res.string.review_field_parking,
                    facts.parkingSpaces?.toString(),
                    listing,
                    FactField.Parking,
                    last = true,
                )
            }

            SectionTitle(Res.string.review_section_location)
            FactRows {
                FactRow(Res.string.review_field_address, facts.address, listing, FactField.Address)
                FactRow(Res.string.review_field_neighborhood, facts.neighborhood, listing, FactField.Neighborhood)
                val city = facts.city
                val region = facts.state
                FactRow(
                    Res.string.review_field_city,
                    if (city != null && region != null) {
                        stringResource(Res.string.detail_city_state, city, region)
                    } else {
                        city ?: region
                    },
                    listing,
                    FactField.City,
                    last = true,
                )
            }
            Text(
                text =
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
                color = colors.onSurfaceVariant,
            )

            SectionTitle(Res.string.detail_section_description)
            Text(
                text = facts.description ?: stringResource(Res.string.detail_unknown),
                style = MaterialTheme.typography.bodyMedium,
                color = if (facts.description == null) colors.onSurfaceVariant else colors.onSurface,
            )

            SectionTitle(Res.string.detail_section_source)
            Source(listing, viewModel)
            History(detail, viewModel.now())
        }
    }
}

@Composable
private fun Photos(urls: List<String>) {
    if (urls.isEmpty()) return
    val spacing = HomingTheme.spacing
    LazyRow(
        contentPadding = PaddingValues(horizontal = spacing.pageMargin),
        horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
    ) {
        itemsIndexed(urls) { index, url ->
            AsyncImage(
                model = url,
                contentDescription = stringResource(Res.string.detail_photo, index + 1, urls.size),
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .height(PhotoHeight)
                        .width(if (urls.size == 1) PhotoWidth * 2 else PhotoWidth)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
            )
        }
    }
}

@Composable
private fun Header(listing: Listing) {
    val facts = listing.facts
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        if (!listing.reviewed && !listing.extraction.isRunning) {
            Text(
                stringResource(Res.string.listing_needs_review),
                style = MaterialTheme.typography.labelMedium,
                color = colors.tertiary,
            )
        }
        facts.listingType?.let {
            Text(
                text =
                    stringResource(
                        if (it ==
                            ListingType.Sale
                        ) {
                            Res.string.detail_type_sale
                        } else {
                            Res.string.detail_type_rent
                        },
                    ),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
        }
        Text(
            text = facts.title ?: listing.source.host ?: stringResource(Res.string.listing_untitled),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        facts.price?.let {
            Text(
                text = BrNumbers.formatMoney(it),
                style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                color = colors.primary,
            )
        }
    }
}

/** A note when automatic values are on screen that nobody confirmed yet. */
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
private fun FactRows(content: @Composable () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = HomingTheme.spacing.gutterMd),
    ) { content() }
}

/** One fact; an unknown value reads "Não informado", never zero or a guess. */
@Composable
private fun FactRow(
    label: StringResource,
    value: String?,
    listing: Listing,
    field: FactField,
    last: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val labelText = stringResource(label)
    val shown = value ?: stringResource(Res.string.detail_unknown)
    val suggested = listing.sourceOf(field) == FactSource.Ai
    val suggestedText = if (suggested) stringResource(Res.string.review_from_ai) else null
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = HomingTheme.spacing.gutterSm)
                .clearAndSetSemantics {
                    contentDescription = listOfNotNull(labelText, shown, suggestedText).joinToString(", ")
                },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = shown,
                style = MaterialTheme.typography.bodyLarge.tabularNumbers(),
                color = if (value == null) colors.onSurfaceVariant else colors.onSurface,
            )
        }
        suggestedText?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.tertiary)
        }
    }
    if (!last) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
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
private fun Source(
    listing: Listing,
    viewModel: ListingDetailViewModel,
) {
    if (listing.source.type == SourceType.Image) {
        val image by viewModel.sourceImage.collectAsStateWithLifecycle()
        SourceImageCard(image, viewModel::loadSourceImage)
        return
    }
    val url = listing.source.url ?: return
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        listing.source.host?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(
            text = url,
            style = HomingTheme.extendedTypography.monoSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
        )
        OutlinedButton(
            // Only http(s) links are ever stored (validated on capture and by the Security Rules).
            onClick = {
                try {
                    uriHandler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    // No app can open it; nothing else to do.
                }
            },
            modifier = Modifier.padding(top = HomingTheme.spacing.gutterXs),
        ) {
            Icon(HomingIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                stringResource(Res.string.detail_open_listing),
                modifier = Modifier.padding(start = HomingTheme.spacing.gutterSm),
            )
        }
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

@Composable
private fun EvaluationContent(
    listing: Listing,
    detail: ListingDetailViewModel,
    vm: ListingEvaluationViewModel,
) {
    var expanded by remember { mutableStateOf(false) }
    val evaluation by vm.evaluation.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm)) {
        Text(stringResource(Res.string.evaluation_status), style = MaterialTheme.typography.titleSmall)
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(statusText(listing.status)) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ListingStatus.entries.forEach { status ->
                    DropdownMenuItem(text = { Text(statusText(status)) }, onClick = {
                        expanded = false
                        detail.setStatus(status)
                    })
                }
            }
        }
        when (val current = evaluation) {
            LoadState.Loading -> {
                LoadingContent(Modifier.fillMaxWidth())
            }

            is LoadState.Failed -> {
                TextButton(onClick = vm::retry) { Text(stringResource(Res.string.evaluation_retry)) }
            }

            is LoadState.Ready -> {
                val value = current.value
                Text(stringResource(Res.string.evaluation_rating), style = MaterialTheme.typography.titleSmall)
                Row {
                    (1..5).forEach { stars ->
                        val starLabel = stringResource(Res.string.evaluation_stars, stars)
                        TextButton(
                            onClick = { vm.rate(stars) },
                            modifier = Modifier.semantics { contentDescription = starLabel },
                            contentPadding = PaddingValues(HomingTheme.spacing.gutterXs),
                        ) {
                            Text(if (stars <= (value.myStars ?: 0)) "★" else "☆")
                        }
                    }
                }
                value.others.forEach { Text("${name(it.person)}: ${it.stars}/5") }
                Text(stringResource(Res.string.evaluation_comments), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(Res.string.evaluation_policy), style = MaterialTheme.typography.bodySmall)
                if (value.comments.isEmpty()) Text(stringResource(Res.string.evaluation_empty))
                value.comments.forEach { item ->
                    Text(
                        "${name(item.author)} · ${timeAgo(item.comment.createdAt, vm.now())}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(item.comment.text)
                    if (item.canDelete) {
                        TextButton(onClick = {
                            vm.deleteComment(item)
                        }) { Text(stringResource(Res.string.evaluation_delete)) }
                    }
                }
                OutlinedTextField(
                    state = vm.draft,
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(Res.string.evaluation_comments)) },
                    isError = state.invalidComment,
                )
                if (state.invalidComment) {
                    Text(
                        stringResource(Res.string.evaluation_invalid),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                MessageBanner(message = state.error.text(), isError = true)
                OutlinedButton(
                    onClick = vm::sendComment,
                    enabled = !state.sending,
                ) { Text(stringResource(Res.string.evaluation_send)) }
            }
        }
    }
}
