package com.gusgol.homing.feature.searches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.MediaCard
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.homingCardShadow
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.participants_count
import com.gusgol.homing.resources.searches_create
import com.gusgol.homing.resources.searches_empty_body
import com.gusgol.homing.resources.searches_empty_title
import com.gusgol.homing.resources.searches_error_title
import com.gusgol.homing.resources.searches_greeting_afternoon
import com.gusgol.homing.resources.searches_greeting_afternoon_plain
import com.gusgol.homing.resources.searches_greeting_evening
import com.gusgol.homing.resources.searches_greeting_evening_plain
import com.gusgol.homing.resources.searches_greeting_morning
import com.gusgol.homing.resources.searches_greeting_morning_plain
import com.gusgol.homing.resources.searches_invite_prompt
import com.gusgol.homing.resources.searches_open_invite
import com.gusgol.homing.resources.searches_subtitle
import com.gusgol.homing.resources.searches_title
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.updatedAgo
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/** Readable column on tablets (spec: centered max width at >= 600dp). */
private val ContentMaxWidth = 640.dp

/** B1 "Suas buscas". */
@Composable
fun SearchesScreen(
    viewModel: SearchesViewModel,
    onOpenSearch: (String) -> Unit,
    onCreateSearch: () -> Unit,
    onOpenInvite: () -> Unit,
    modifier: Modifier = Modifier,
    clock: Clock = Clock.System,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SearchesContent(
        state = state,
        displayName = viewModel.user.displayName,
        now = remember(state) { clock.now() },
        onOpenSearch = onOpenSearch,
        onCreateSearch = onCreateSearch,
        onOpenInvite = onOpenInvite,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
internal fun SearchesContent(
    state: LoadState<List<Search>>,
    displayName: String?,
    now: Instant,
    onOpenSearch: (String) -> Unit,
    onCreateSearch: () -> Unit,
    onOpenInvite: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HomingTheme.spacing
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (state is LoadState.Ready) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PrimaryActionButton(
                        text = stringResource(Res.string.searches_create),
                        onClick = onCreateSearch,
                        modifier =
                            Modifier
                                .widthIn(
                                    max = ContentMaxWidth,
                                ).padding(horizontal = spacing.pageMargin, vertical = spacing.gutterMd),
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxSize()) {
                SearchesHeader(displayName = displayName, now = now, onOpenInvite = onOpenInvite)
                when (state) {
                    LoadState.Loading -> {
                        LoadingContent()
                    }

                    is LoadState.Failed -> {
                        ErrorContent(stringResource(Res.string.searches_error_title), state.error, onRetry)
                    }

                    is LoadState.Ready -> {
                        if (state.value.isEmpty()) {
                            MessageContent(
                                title = stringResource(Res.string.searches_empty_title),
                                body = stringResource(Res.string.searches_empty_body),
                                icon = HomingIcons.Home,
                            )
                        } else {
                            LazyColumn(
                                contentPadding =
                                    PaddingValues(
                                        start = spacing.pageMargin,
                                        end = spacing.pageMargin,
                                        top = spacing.gutterSm,
                                        bottom = spacing.gutterMd,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(spacing.cardGap),
                            ) {
                                items(state.value, key = { it.id }) { search ->
                                    SearchCard(search = search, now = now, onClick = { onOpenSearch(search.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchesHeader(
    displayName: String?,
    now: Instant,
    onOpenInvite: () -> Unit,
) {
    val spacing = HomingTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.pageMargin, vertical = spacing.gutterMd),
        horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.gutterXs)) {
            Text(
                greeting(displayName, now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.searches_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(Res.string.searches_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedIconButton(onClick = onOpenInvite) {
            Icon(HomingIcons.Mail, contentDescription = stringResource(Res.string.searches_open_invite))
        }
    }
}

/** "Bom dia, Ana" by local time of day; first name only, as in the design. */
@Composable
private fun greeting(
    displayName: String?,
    now: Instant,
): String {
    val hour = now.toLocalDateTime(TimeZone.currentSystemDefault()).hour
    val firstName = displayName?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
    return when {
        hour in 5..11 -> {
            if (firstName == null) {
                stringResource(Res.string.searches_greeting_morning_plain)
            } else {
                stringResource(Res.string.searches_greeting_morning, firstName)
            }
        }

        hour in 12..17 -> {
            if (firstName == null) {
                stringResource(Res.string.searches_greeting_afternoon_plain)
            } else {
                stringResource(Res.string.searches_greeting_afternoon, firstName)
            }
        }

        else -> {
            if (firstName == null) {
                stringResource(Res.string.searches_greeting_evening_plain)
            } else {
                stringResource(Res.string.searches_greeting_evening, firstName)
            }
        }
    }
}

/**
 * A Search card (B1). The cover is a tonal panel until listings exist; listing photos, counts, and
 * status chips join it in later issues.
 */
@Composable
private fun SearchCard(
    search: Search,
    now: Instant,
    onClick: () -> Unit,
) {
    val spacing = HomingTheme.spacing
    MediaCard(
        onClick = onClick,
        media = {
            UpdatedBadge(
                text = updatedAgo(search.updatedAt, now),
                modifier = Modifier.align(Alignment.TopStart).padding(spacing.gutterSm),
            )
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.gutterMd),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterXs),
        ) {
            Text(
                text = search.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            search.description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = spacing.gutterSm),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.gutterXs),
                modifier = Modifier.padding(top = spacing.gutterSm),
            ) {
                Icon(
                    HomingIcons.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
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
    }
}

@Composable
private fun UpdatedBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
            modifier =
                Modifier.padding(
                    horizontal = HomingTheme.spacing.gutterSm,
                    vertical = HomingTheme.spacing.gutterXs,
                ),
        ) {
            Icon(HomingIcons.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}
