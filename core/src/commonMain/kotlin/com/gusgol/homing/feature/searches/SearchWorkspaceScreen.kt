package com.gusgol.homing.feature.searches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.tabularNumbers
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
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
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageContent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A Search workspace (D1 header) with its live list of listings. The map and filters arrive with #10 and #12. */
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
    SearchWorkspaceContent(
        state = state,
        listings = listings,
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
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMembers: () -> Unit,
    onAddListing: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val search = (state as? LoadState.Ready)?.value
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = {
            // An empty Search has its own call to action in the middle of the screen.
            val empty = (listings as? LoadState.Ready)?.value?.listings?.isEmpty() == true
            if (search != null && !empty) {
                ExtendedFloatingActionButton(
                    onClick = onAddListing,
                    icon = { Icon(HomingIcons.Add, contentDescription = null) },
                    text = { Text(stringResource(Res.string.search_add_listing)) },
                    shape = CircleShape,
                )
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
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
                            Text(
                                text =
                                    pluralStringResource(
                                        Res.plurals.participants_count,
                                        search.memberIds.size,
                                        search.memberIds.size,
                                    ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (search != null) {
                        IconButton(onClick = onMembers) {
                            Icon(HomingIcons.Group, contentDescription = stringResource(Res.string.search_members))
                        }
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
                    ListingsContent(listings, onOpenListing, onAddListing, onRetry, content)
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

@Composable
private fun ListingsContent(
    listings: LoadState<ListingFeed>,
    onOpenListing: (String) -> Unit,
    onAddListing: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    when (listings) {
        LoadState.Loading -> {
            LoadingContent(modifier)
        }

        is LoadState.Failed -> {
            ErrorContent(stringResource(Res.string.search_listings_error), listings.error, onRetry, modifier)
        }

        is LoadState.Ready -> {
            val feed = listings.value
            Column(modifier) {
                if (feed.fromCache) OfflineNotice()
                if (feed.listings.isEmpty()) {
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
                    ListingList(feed, onOpenListing)
                }
            }
        }
    }
}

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
        item(key = "summary", contentType = "summary") {
            Text(
                text =
                    pluralStringResource(Res.plurals.search_listings_count, feed.listings.size, feed.listings.size) +
                        " · " + stringResource(Res.string.search_sorted_recent),
                style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
}
