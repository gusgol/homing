package com.gusgol.homing.feature.searches

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.participants_count
import com.gusgol.homing.resources.search_edit
import com.gusgol.homing.resources.search_empty_body
import com.gusgol.homing.resources.search_empty_title
import com.gusgol.homing.resources.search_error_title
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

/** A Search workspace (D1 header). Listings, list/map, and filters arrive with issues #6–#12. */
@Composable
fun SearchWorkspaceScreen(
    viewModel: SearchWorkspaceViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMembers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SearchWorkspaceContent(
        state = state,
        onBack = onBack,
        onEdit = onEdit,
        onMembers = onMembers,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchWorkspaceContent(
    state: LoadState<Search?>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMembers: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val search = (state as? LoadState.Ready)?.value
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
                    MessageContent(
                        title = stringResource(Res.string.search_empty_title),
                        body = stringResource(Res.string.search_empty_body),
                        icon = HomingIcons.Home,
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
