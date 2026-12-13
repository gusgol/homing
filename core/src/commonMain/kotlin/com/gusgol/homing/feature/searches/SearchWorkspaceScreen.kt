package com.gusgol.homing.feature.searches

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.ListingSearchIcon
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.homingCardShadow
import com.gusgol.homing.core.designsystem.theme.tabularNumbers
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.ListingFilter
import com.gusgol.homing.core.domain.listing.ListingSort
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.MapPin
import com.gusgol.homing.core.domain.listing.mapProjection
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.platform.NativeListingMap
import com.gusgol.homing.platform.isListingMapAvailable
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.filter_empty
import com.gusgol.homing.resources.listings_search
import com.gusgol.homing.resources.map_close_preview
import com.gusgol.homing.resources.map_empty_body
import com.gusgol.homing.resources.map_empty_title
import com.gusgol.homing.resources.map_pin_count
import com.gusgol.homing.resources.map_show_list
import com.gusgol.homing.resources.map_unavailable_body
import com.gusgol.homing.resources.map_unavailable_title
import com.gusgol.homing.resources.map_unlocated
import com.gusgol.homing.resources.participants_count
import com.gusgol.homing.resources.search_add_listing
import com.gusgol.homing.resources.search_edit
import com.gusgol.homing.resources.search_empty_body
import com.gusgol.homing.resources.search_empty_title
import com.gusgol.homing.resources.search_error_title
import com.gusgol.homing.resources.search_listings_count
import com.gusgol.homing.resources.search_listings_error
import com.gusgol.homing.resources.search_members
import com.gusgol.homing.resources.search_missing_body
import com.gusgol.homing.resources.search_missing_title
import com.gusgol.homing.resources.search_more_options
import com.gusgol.homing.resources.search_offline
import com.gusgol.homing.resources.search_sorted_recent
import com.gusgol.homing.resources.search_view_list
import com.gusgol.homing.resources.search_view_map
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageContent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A Search workspace (D1 header) with its listings as a live list or map. Filters arrive with #12. */
@Composable
fun SearchWorkspaceScreen(
    viewModel: SearchWorkspaceViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMembers: () -> Unit,
    onAddListing: () -> Unit,
    onOpenListing: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listings by viewModel.listings.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val cities by viewModel.cities.collectAsStateWithLifecycle()
    SearchWorkspaceContent(
        state = state,
        listings = listings,
        view = view,
        filter = filter,
        cities = cities,
        onFilter = viewModel::setFilter,
        onShowMode = viewModel::show,
        onSelectPin = viewModel::selectPin,
        onBack = onBack,
        onEdit = onEdit,
        onMembers = onMembers,
        onAddListing = onAddListing,
        onOpenListing = onOpenListing,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchWorkspaceContent(
    state: LoadState<Search?>,
    listings: LoadState<ListingFeed>,
    view: WorkspaceViewState,
    onShowMode: (WorkspaceMode) -> Unit,
    onSelectPin: (String?) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMembers: () -> Unit,
    onAddListing: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRetry: () -> Unit,
    filter: ListingFilter = ListingFilter(),
    cities: List<String> = emptyList(),
    onFilter: (ListingFilter) -> Unit = {},
    modifier: Modifier = Modifier,
    mapAvailable: Boolean = isListingMapAvailable(),
    map: MapSlot = {
        pins,
        selected,
        onPinClick,
        mapModifier,
        ->
        NativeListingMap(pins, selected, onPinClick, mapModifier)
    },
) {
    val search = (state as? LoadState.Ready)?.value
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = {
            // An empty Search has its own call to action in the middle of the screen.
            val empty = (listings as? LoadState.Ready)?.value?.listings?.isEmpty() == true
            val previewOpen = view.mode == WorkspaceMode.Map && view.selectedPin != null
            if (search != null && !empty && !previewOpen) {
                ExtendedFloatingActionButton(
                    onClick = onAddListing,
                    icon = { Icon(HomingIcons.Add, contentDescription = null) },
                    text = { Text(stringResource(Res.string.search_add_listing)) },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(HomingIcons.ArrowBack, contentDescription = stringResource(Res.string.common_back))
                    }
                },
                title = {
                    if (search != null) {
                        Column {
                            Text(
                                text = search.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val participants =
                                pluralStringResource(
                                    Res.plurals.participants_count,
                                    search.memberIds.size,
                                    search.memberIds.size,
                                )
                            val count = (listings as? LoadState.Ready)?.value?.listings?.size
                            val homes = count?.let { pluralStringResource(Res.plurals.search_listings_count, it, it) }
                            Text(
                                text = listOfNotNull(homes, participants).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (search != null) {
                        SearchMenu(onEdit = onEdit, onMembers = onMembers)
                    }
                },
            )
        },
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        when (state) {
            LoadState.Loading -> {
                LoadingContent(content)
            }

            is LoadState.Failed -> {
                ErrorContent(stringResource(Res.string.search_error_title), state.error, onRetry, content)
            }

            is LoadState.Ready -> {
                if (search == null) {
                    MessageContent(
                        title = stringResource(Res.string.search_missing_title),
                        body = stringResource(Res.string.search_missing_body),
                        modifier = content,
                    )
                } else {
                    ListingsContent(
                        listings = listings,
                        filter = filter,
                        cities = cities,
                        onFilter = onFilter,
                        view = view,
                        onShowMode = onShowMode,
                        onSelectPin = onSelectPin,
                        onOpenListing = onOpenListing,
                        onAddListing = onAddListing,
                        onRetry = onRetry,
                        mapAvailable = mapAvailable,
                        map = map,
                        modifier = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchMenu(
    onEdit: () -> Unit,
    onMembers: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(HomingIcons.MoreVert, contentDescription = stringResource(Res.string.search_more_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.search_edit)) },
            leadingIcon = { Icon(HomingIcons.Edit, contentDescription = null) },
            onClick = {
                expanded = false
                onEdit()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.search_members)) },
            leadingIcon = { Icon(HomingIcons.Group, contentDescription = null) },
            onClick = {
                expanded = false
                onMembers()
            },
        )
    }
}

/** Draws the native map; a parameter so UI tests can stand in a fake for the platform map. */
internal typealias MapSlot = @Composable (
    pins: List<MapPin>,
    selectedKey: String?,
    onPinClick: (String) -> Unit,
    modifier: Modifier,
) -> Unit

@Composable
private fun ListingsContent(
    listings: LoadState<ListingFeed>,
    filter: ListingFilter,
    cities: List<String>,
    onFilter: (ListingFilter) -> Unit,
    view: WorkspaceViewState,
    onShowMode: (WorkspaceMode) -> Unit,
    onSelectPin: (String?) -> Unit,
    onOpenListing: (String) -> Unit,
    onAddListing: () -> Unit,
    onRetry: () -> Unit,
    mapAvailable: Boolean,
    map: MapSlot,
    modifier: Modifier,
) {
    when (listings) {
        LoadState.Loading -> {
            LoadingContent(modifier)
        }

        is LoadState.Failed -> {
            Column(modifier) {
                FilterControls(filter, cities, onFilter)
                ErrorContent(
                    stringResource(Res.string.search_listings_error),
                    listings.error,
                    onRetry,
                    Modifier.fillMaxSize(),
                )
            }
        }

        is LoadState.Ready -> {
            val feed = listings.value
            Column(modifier) {
                if (feed.fromCache) OfflineNotice()
                val showToolbar = feed.listings.isNotEmpty() || filter != ListingFilter()
                if (showToolbar) ListingSearchField(filter.query) { onFilter(filter.copy(query = it)) }
                FilterControls(filter, cities, onFilter)
                if (showToolbar) ModeSwitch(view.mode, onShowMode)
                if (feed.listings.isEmpty() && filter != ListingFilter()) {
                    Text(
                        stringResource(Res.string.filter_empty),
                        modifier = Modifier.padding(HomingTheme.spacing.pageMargin),
                    )
                } else if (feed.listings.isEmpty()) {
                    MessageContent(
                        title = stringResource(Res.string.search_empty_title),
                        body = stringResource(Res.string.search_empty_body),
                        icon = HomingIcons.Home,
                        modifier = Modifier.fillMaxSize(),
                        action = {
                            Button(onClick = onAddListing) {
                                Icon(HomingIcons.Add, contentDescription = null)
                                Spacer(Modifier.width(HomingTheme.spacing.gutterXs))
                                Text(stringResource(Res.string.search_add_listing))
                            }
                        },
                    )
                } else {
                    when (view.mode) {
                        WorkspaceMode.List -> {
                            ListingList(feed, onOpenListing)
                        }

                        WorkspaceMode.Map -> {
                            MapContent(
                                feed = feed,
                                selectedKey = view.selectedPin,
                                onSelectPin = onSelectPin,
                                onOpenListing = onOpenListing,
                                onShowList = { onShowMode(WorkspaceMode.List) },
                                mapAvailable = mapAvailable,
                                map = map,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListingSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    val label = stringResource(Res.string.listings_search)
    val typography = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = typography.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutterMd)
                .semantics { contentDescription = label },
        decorationBox = { field ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .background(colors.surfaceContainer, CircleShape)
                        .padding(horizontal = spacing.gutterMd, vertical = spacing.gutterSm),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ListingSearchIcon()
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            label,
                            style = typography,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            }
        },
    )
}

@Composable
private fun ModeSwitch(
    mode: WorkspaceMode,
    onShowMode: (WorkspaceMode) -> Unit,
) {
    PrimaryTabRow(
        selectedTabIndex = mode.ordinal,
        containerColor = MaterialTheme.colorScheme.surface,
        divider = {},
    ) {
        WorkspaceMode.entries.forEach { option ->
            Tab(
                selected = option == mode,
                onClick = { onShowMode(option) },
                text = {
                    Text(
                        stringResource(
                            when (option) {
                                WorkspaceMode.List -> Res.string.search_view_list
                                WorkspaceMode.Map -> Res.string.search_view_map
                            },
                        ),
                    )
                },
            )
        }
    }
}

/** The same listings as the list, placed by their stated coordinates (see mapProjection). */
@Composable
private fun MapContent(
    feed: ListingFeed,
    selectedKey: String?,
    onSelectPin: (String?) -> Unit,
    onOpenListing: (String) -> Unit,
    onShowList: () -> Unit,
    mapAvailable: Boolean,
    map: MapSlot,
) {
    val projection = remember(feed.listings) { mapProjection(feed.listings) }
    val showList: @Composable () -> Unit = {
        Button(onClick = onShowList) { Text(stringResource(Res.string.map_show_list)) }
    }
    when {
        !mapAvailable -> {
            MessageContent(
                title = stringResource(Res.string.map_unavailable_title),
                body = stringResource(Res.string.map_unavailable_body),
                modifier = Modifier.fillMaxSize(),
                action = showList,
            )
        }

        projection.pins.isEmpty() -> {
            MessageContent(
                title = stringResource(Res.string.map_empty_title),
                body = stringResource(Res.string.map_empty_body),
                modifier = Modifier.fillMaxSize(),
                action = showList,
            )
        }

        else -> {
            // A selection whose listings were deleted or moved simply closes.
            val selected = projection.pin(selectedKey)
            Box(Modifier.fillMaxSize()) {
                map(
                    projection.pins,
                    selected?.key,
                    { onSelectPin(it) },
                    Modifier.fillMaxSize().testTag(SearchWorkspaceTags.MAP),
                )
                if (projection.unlocated.isNotEmpty()) {
                    UnlocatedNote(projection.unlocated.size, onShowList, Modifier.align(Alignment.TopCenter))
                }
                if (selected != null) {
                    PinPreview(
                        pin = selected,
                        onOpenListing = onOpenListing,
                        onClose = { onSelectPin(null) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlocatedNote(
    count: Int,
    onShowList: () -> Unit,
    modifier: Modifier,
) {
    val spacing = HomingTheme.spacing
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.padding(spacing.gutterSm).homingCardShadow(MaterialTheme.shapes.extraLarge),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = spacing.gutterMd),
        ) {
            Text(
                pluralStringResource(Res.plurals.map_unlocated, count, count),
                style = MaterialTheme.typography.labelLarge,
            )
            TextButton(onClick = onShowList) { Text(stringResource(Res.string.map_show_list)) }
        }
    }
}

/** The listings at the selected marker; each opens its detail. */
@Composable
private fun PinPreview(
    pin: MapPin,
    onOpenListing: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val spacing = HomingTheme.spacing
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(spacing.gutterSm)
                .homingCardShadow(MaterialTheme.shapes.extraLarge)
                .testTag(SearchWorkspaceTags.PIN_PREVIEW),
    ) {
        Column(
            modifier = Modifier.padding(spacing.gutterSm).heightIn(max = PreviewMaxHeight),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterXs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(Res.plurals.map_pin_count, pin.listings.size, pin.listings.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = spacing.gutterXs),
                )
                IconButton(onClick = onClose) {
                    Icon(HomingIcons.Close, contentDescription = stringResource(Res.string.map_close_preview))
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.gutterXs)) {
                items(pin.listings, key = { it.id }) { listing ->
                    CompactListingRow(listing, onClick = { onOpenListing(listing.id) })
                }
            }
        }
    }
}

private val PreviewMaxHeight = 280.dp

@Composable
private fun ListingList(
    feed: ListingFeed,
    onOpenListing: (String) -> Unit,
) {
    val spacing = HomingTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(SearchWorkspaceTags.LIST),
        contentPadding =
            PaddingValues(
                start = spacing.pageMargin,
                end = spacing.pageMargin,
                top = spacing.gutterSm,
                // Room for the floating button.
                bottom = spacing.section * 2,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.cardGap),
    ) {
        items(feed.listings, key = { it.id }, contentType = { "listing" }) { listing ->
            ListingCard(listing, onClick = { onOpenListing(listing.id) }, modifier = Modifier.animateItem())
        }
    }
}

/** Shown once the list has only come from this device's cache for a while (see SearchWorkspaceViewModel). */
@Composable
private fun OfflineNotice() {
    val spacing = HomingTheme.spacing
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterXs)
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
            modifier = Modifier.padding(spacing.gutterSm),
        ) {
            Icon(HomingIcons.CloudOff, contentDescription = null)
            Text(stringResource(Res.string.search_offline), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

internal object SearchWorkspaceTags {
    const val LIST = "search_listing_list"
    const val MAP = "search_listing_map"
    const val PIN_PREVIEW = "search_pin_preview"
}
