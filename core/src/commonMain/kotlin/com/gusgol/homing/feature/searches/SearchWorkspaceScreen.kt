package com.gusgol.homing.feature.searches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.participants_count
import com.gusgol.homing.resources.search_add_listing
import com.gusgol.homing.resources.search_edit
import com.gusgol.homing.resources.search_empty_body
import com.gusgol.homing.resources.search_empty_title
import com.gusgol.homing.resources.search_error_title
import com.gusgol.homing.resources.search_listings_error
import com.gusgol.homing.resources.search_members
import com.gusgol.homing.resources.search_missing_body
import com.gusgol.homing.resources.search_missing_title
import com.gusgol.homing.resources.search_more_options
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageContent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A Search workspace (D1 header) with its listings. List/map views and filters arrive with #9–#12. */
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
    listings: LoadState<List<Listing>>,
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
            if (search != null) {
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
                    ListingsContent(listings, onOpenListing, onRetry, content)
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
    listings: LoadState<List<Listing>>,
    onOpenListing: (String) -> Unit,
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
            if (listings.value.isEmpty()) {
                MessageContent(
                    title = stringResource(Res.string.search_empty_title),
                    body = stringResource(Res.string.search_empty_body),
                    icon = HomingIcons.Home,
                    modifier = modifier,
                )
            } else {
                val spacing = HomingTheme.spacing
                LazyColumn(
                    modifier = modifier,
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
                    items(listings.value, key = { it.id }) { listing ->
                        ListingCard(listing, onClick = { onOpenListing(listing.id) })
                    }
                }
            }
        }
    }
}
