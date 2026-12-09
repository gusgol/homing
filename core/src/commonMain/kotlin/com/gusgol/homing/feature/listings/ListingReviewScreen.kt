package com.gusgol.homing.feature.listings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.listing.ExtractionError
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactSource
import com.gusgol.homing.core.domain.listing.IptuPeriod
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.common_retry
import com.gusgol.homing.resources.extraction_error_blocked_url
import com.gusgol.homing.resources.extraction_error_http
import com.gusgol.homing.resources.extraction_error_internal
import com.gusgol.homing.resources.extraction_error_invalid_url
import com.gusgol.homing.resources.extraction_error_login
import com.gusgol.homing.resources.extraction_error_not_found
import com.gusgol.homing.resources.extraction_error_nothing_found
import com.gusgol.homing.resources.extraction_error_rate_limited
import com.gusgol.homing.resources.extraction_error_robots
import com.gusgol.homing.resources.extraction_error_timeout
import com.gusgol.homing.resources.extraction_error_too_large
import com.gusgol.homing.resources.extraction_error_unavailable
import com.gusgol.homing.resources.extraction_error_unreachable
import com.gusgol.homing.resources.extraction_error_unreadable_image
import com.gusgol.homing.resources.extraction_error_unsupported
import com.gusgol.homing.resources.review_body
import com.gusgol.homing.resources.review_edit_title
import com.gusgol.homing.resources.review_error_title
import com.gusgol.homing.resources.review_field_address
import com.gusgol.homing.resources.review_field_area
import com.gusgol.homing.resources.review_field_bathrooms
import com.gusgol.homing.resources.review_field_bedrooms
import com.gusgol.homing.resources.review_field_city
import com.gusgol.homing.resources.review_field_condo
import com.gusgol.homing.resources.review_field_description
import com.gusgol.homing.resources.review_field_iptu
import com.gusgol.homing.resources.review_field_neighborhood
import com.gusgol.homing.resources.review_field_parking
import com.gusgol.homing.resources.review_field_price
import com.gusgol.homing.resources.review_field_state
import com.gusgol.homing.resources.review_field_suites
import com.gusgol.homing.resources.review_field_title
import com.gusgol.homing.resources.review_field_type
import com.gusgol.homing.resources.review_from_ai
import com.gusgol.homing.resources.review_from_listing
import com.gusgol.homing.resources.review_iptu_monthly
import com.gusgol.homing.resources.review_iptu_yearly
import com.gusgol.homing.resources.review_location_found
import com.gusgol.homing.resources.review_location_missing
import com.gusgol.homing.resources.review_missing_body
import com.gusgol.homing.resources.review_missing_title
import com.gusgol.homing.resources.review_retry
import com.gusgol.homing.resources.review_save
import com.gusgol.homing.resources.review_section_details
import com.gusgol.homing.resources.review_section_location
import com.gusgol.homing.resources.review_section_price
import com.gusgol.homing.resources.review_source
import com.gusgol.homing.resources.review_source_image
import com.gusgol.homing.resources.review_source_image_failed
import com.gusgol.homing.resources.review_status_done_body
import com.gusgol.homing.resources.review_status_done_title
import com.gusgol.homing.resources.review_status_failed_title
import com.gusgol.homing.resources.review_status_partial_body
import com.gusgol.homing.resources.review_status_partial_title
import com.gusgol.homing.resources.review_status_reading_body
import com.gusgol.homing.resources.review_status_reading_title
import com.gusgol.homing.resources.review_title
import com.gusgol.homing.resources.review_type_rent
import com.gusgol.homing.resources.review_type_sale
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.text
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

private val ContentMaxWidth = 560.dp

/** Review what was captured, correct it, and save. Also the first edit screen for a listing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingReviewScreen(
    viewModel: ListingReviewViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.listing.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    val listing = (loaded as? LoadState.Ready)?.value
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
                title = {
                    Text(
                        stringResource(
                            if (listing?.reviewed ==
                                true
                            ) {
                                Res.string.review_edit_title
                            } else {
                                Res.string.review_title
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
        bottomBar = {
            if (listing != null) {
                Box(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(HomingTheme.spacing.gutterSm),
                    contentAlignment = Alignment.Center,
                ) {
                    PrimaryActionButton(
                        text = stringResource(Res.string.review_save),
                        onClick = viewModel::save,
                        loading = state.saving,
                        modifier =
                            Modifier
                                .widthIn(
                                    max = ContentMaxWidth,
                                ).padding(horizontal = HomingTheme.spacing.pageMargin),
                    )
                }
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
                val value = current.value
                if (value == null) {
                    MessageContent(
                        title = stringResource(Res.string.review_missing_title),
                        body = stringResource(Res.string.review_missing_body),
                        modifier = content,
                    )
                } else {
                    Box(
                        modifier = content.consumeWindowInsets(padding).imePadding(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        ReviewForm(value, state, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewForm(
    listing: Listing,
    state: ReviewUiState,
    viewModel: ListingReviewViewModel,
) {
    val spacing = HomingTheme.spacing
    val field = @Composable { reviewField: ReviewField, label: StringResource, icon: ImageVector ->
        ReviewTextField(viewModel, listing, state, reviewField, stringResource(label), icon)
    }
    Column(
        modifier =
            Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterSm),
        verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
    ) {
        Text(
            text = stringResource(Res.string.review_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExtractionCard(
            listing = listing,
            canRetry = listing.extraction.canRetry(viewModel.now()),
            retrying = state.retrying,
            onRetry = viewModel::retryExtraction,
        )
        val sourceImage by viewModel.sourceImage.collectAsStateWithLifecycle()
        SourceCard(listing, sourceImage, onRetryImage = viewModel::loadSourceImage)
        MessageBanner(message = state.error.text(), isError = true)
        field(ReviewField.Title, Res.string.review_field_title, HomingIcons.Title)

        SectionTitle(Res.string.review_section_price)
        ChoiceRow(
            label = stringResource(Res.string.review_field_type),
            options =
                listOf(
                    ListingType.Sale to Res.string.review_type_sale,
                    ListingType.Rent to Res.string.review_type_rent,
                ),
            selected = state.listingType,
            onSelect = viewModel::setListingType,
        )
        field(ReviewField.Price, Res.string.review_field_price, HomingIcons.Money)
        field(ReviewField.CondoFee, Res.string.review_field_condo, HomingIcons.Money)
        field(ReviewField.Iptu, Res.string.review_field_iptu, HomingIcons.Money)
        ChoiceRow(
            label = null,
            options =
                listOf(
                    IptuPeriod.Monthly to Res.string.review_iptu_monthly,
                    IptuPeriod.Yearly to Res.string.review_iptu_yearly,
                ),
            selected = state.iptuPeriod,
            onSelect = viewModel::setIptuPeriod,
        )

        SectionTitle(Res.string.review_section_details)
        field(ReviewField.Area, Res.string.review_field_area, HomingIcons.Ruler)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
            Box(Modifier.weight(1f)) { field(ReviewField.Bedrooms, Res.string.review_field_bedrooms, HomingIcons.Bed) }
            Box(Modifier.weight(1f)) { field(ReviewField.Suites, Res.string.review_field_suites, HomingIcons.Bed) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
            Box(
                Modifier.weight(1f),
            ) { field(ReviewField.Bathrooms, Res.string.review_field_bathrooms, HomingIcons.Bathtub) }
            Box(Modifier.weight(1f)) { field(ReviewField.Parking, Res.string.review_field_parking, HomingIcons.Car) }
        }

        SectionTitle(Res.string.review_section_location)
        field(ReviewField.Address, Res.string.review_field_address, HomingIcons.Place)
        field(ReviewField.Neighborhood, Res.string.review_field_neighborhood, HomingIcons.Place)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
            Box(Modifier.weight(2f)) { field(ReviewField.City, Res.string.review_field_city, HomingIcons.Place) }
            Box(Modifier.weight(1f)) { field(ReviewField.State, Res.string.review_field_state, HomingIcons.Place) }
        }
        Text(
            text =
                stringResource(
                    if (listing.facts.location !=
                        null
                    ) {
                        Res.string.review_location_found
                    } else {
                        Res.string.review_location_missing
                    },
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        field(ReviewField.Description, Res.string.review_field_description, HomingIcons.Notes)
    }
}

@Composable
private fun ReviewTextField(
    viewModel: ListingReviewViewModel,
    listing: Listing,
    state: ReviewUiState,
    field: ReviewField,
    label: String,
    icon: ImageVector,
) {
    val hint =
        when (viewModel.hint(listing, field.fact)) {
            null -> null
            FactSource.Ai -> stringResource(Res.string.review_from_ai)
            else -> stringResource(Res.string.review_from_listing)
        }
    HomingTextField(
        state = viewModel.fields.getValue(field),
        onEdited = { viewModel.onEdited(field) },
        label = label,
        placeholder = "",
        leadingIcon = icon,
        error = state.errors[field],
        keyboardType =
            when (field.kind) {
                ReviewField.Kind.Text -> KeyboardType.Text
                ReviewField.Kind.Count -> KeyboardType.Number
                ReviewField.Kind.Money, ReviewField.Kind.Decimal -> KeyboardType.Decimal
            },
        imeAction = if (field == ReviewField.Description) ImeAction.Default else ImeAction.Next,
        enabled = !state.saving,
        singleLine = field != ReviewField.Description,
        autoCorrect = field.kind == ReviewField.Kind.Text,
        capitalization =
            if (field.kind ==
                ReviewField.Kind.Text
            ) {
                KeyboardCapitalization.Sentences
            } else {
                KeyboardCapitalization.None
            },
        hint = hint,
    )
}

@Composable
internal fun SectionTitle(title: StringResource) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = HomingTheme.spacing.gutterSm).semantics { heading() },
    )
}

@Composable
private fun <T> ChoiceRow(
    label: String?,
    options: List<Pair<T, StringResource>>,
    selected: T?,
    onSelect: (T?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        label?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
        Row(horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm)) {
            options.forEach { (value, text) ->
                FilterChip(
                    selected = value == selected,
                    // Tapping the selected chip clears it: the fact may simply be unknown.
                    onClick = { onSelect(if (value == selected) null else value) },
                    label = { Text(stringResource(text)) },
                )
            }
        }
    }
}

@Composable
private fun SourceCard(
    listing: Listing,
    image: SourceImage,
    onRetryImage: () -> Unit,
) {
    if (listing.source.type == SourceType.Image) {
        SourceImageCard(image, onRetryImage)
        return
    }
    val url = listing.source.url ?: return
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        Text(
            text = stringResource(Res.string.review_source),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listing.source.host?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(
            text = url,
            style = HomingTheme.extendedTypography.monoSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
        )
    }
}

@Composable
internal fun SourceImageCard(
    image: SourceImage,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        Text(
            text = stringResource(Res.string.review_source_image),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 420.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            when (image) {
                SourceImage.None, SourceImage.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.padding(HomingTheme.spacing.gutterLg))
                }

                is SourceImage.Loaded -> {
                    val bitmap = remember(image) { runCatching { image.bytes.decodeToImageBitmap() }.getOrNull() }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(Res.string.review_source_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(stringResource(Res.string.review_source_image_failed))
                    }
                }

                SourceImage.Failed -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(HomingTheme.spacing.gutterMd),
                    ) {
                        Text(
                            text = stringResource(Res.string.review_source_image_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onRetry) { Text(stringResource(Res.string.common_retry)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExtractionCard(
    listing: Listing,
    canRetry: Boolean,
    retrying: Boolean,
    onRetry: () -> Unit,
) {
    val extraction = listing.extraction
    val colors = MaterialTheme.colorScheme
    val (title, body) =
        when (extraction.status) {
            ExtractionStatus.Pending, ExtractionStatus.Processing -> {
                stringResource(Res.string.review_status_reading_title) to
                    stringResource(Res.string.review_status_reading_body)
            }

            ExtractionStatus.Done -> {
                stringResource(Res.string.review_status_done_title) to
                    stringResource(Res.string.review_status_done_body)
            }

            ExtractionStatus.Partial -> {
                stringResource(Res.string.review_status_partial_title) to
                    stringResource(Res.string.review_status_partial_body)
            }

            ExtractionStatus.Failed -> {
                stringResource(Res.string.review_status_failed_title) to
                    stringResource((extraction.error ?: ExtractionError.Internal).stringRes())
            }
        }
    Surface(
        color = if (extraction.status == ExtractionStatus.Failed) colors.errorContainer else colors.secondaryContainer,
        contentColor =
            if (extraction.status ==
                ExtractionStatus.Failed
            ) {
                colors.onErrorContainer
            } else {
                colors.onSecondaryContainer
            },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(HomingTheme.spacing.gutterMd),
            horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterMd),
        ) {
            if (extraction.isRunning) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium)
                if (canRetry) {
                    TextButton(onClick = onRetry, enabled = !retrying) {
                        Icon(HomingIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(Res.string.review_retry),
                            modifier = Modifier.padding(start = HomingTheme.spacing.gutterXs),
                        )
                    }
                }
            }
        }
    }
}

internal fun ExtractionError.stringRes(): StringResource =
    when (this) {
        ExtractionError.InvalidUrl -> Res.string.extraction_error_invalid_url
        ExtractionError.BlockedUrl -> Res.string.extraction_error_blocked_url
        ExtractionError.RobotsDisallowed -> Res.string.extraction_error_robots
        ExtractionError.LoginRequired -> Res.string.extraction_error_login
        ExtractionError.PageNotFound -> Res.string.extraction_error_not_found
        ExtractionError.HttpError -> Res.string.extraction_error_http
        ExtractionError.UnsupportedContent -> Res.string.extraction_error_unsupported
        ExtractionError.TooLarge -> Res.string.extraction_error_too_large
        ExtractionError.Timeout -> Res.string.extraction_error_timeout
        ExtractionError.Unreachable -> Res.string.extraction_error_unreachable
        ExtractionError.RateLimited -> Res.string.extraction_error_rate_limited
        ExtractionError.NothingFound -> Res.string.extraction_error_nothing_found
        ExtractionError.UnreadableImage -> Res.string.extraction_error_unreadable_image
        ExtractionError.Unavailable -> Res.string.extraction_error_unavailable
        ExtractionError.Internal -> Res.string.extraction_error_internal
    }
