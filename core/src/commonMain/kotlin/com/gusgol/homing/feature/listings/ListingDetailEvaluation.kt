package com.gusgol.homing.feature.listings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.listing.Rating
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.evaluation_comment_placeholder
import com.gusgol.homing.resources.evaluation_comments
import com.gusgol.homing.resources.evaluation_delete
import com.gusgol.homing.resources.evaluation_empty
import com.gusgol.homing.resources.evaluation_invalid
import com.gusgol.homing.resources.evaluation_member_rating
import com.gusgol.homing.resources.evaluation_personal
import com.gusgol.homing.resources.evaluation_policy
import com.gusgol.homing.resources.evaluation_rating
import com.gusgol.homing.resources.evaluation_retry
import com.gusgol.homing.resources.evaluation_send
import com.gusgol.homing.resources.evaluation_stars
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.text
import com.gusgol.homing.ui.components.timeAgo
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

@Composable
internal fun ListingDetailEvaluation(viewModel: ListingEvaluationViewModel) {
    val evaluation by viewModel.evaluation.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = evaluation) {
        LoadState.Loading -> {
            LoadingContent(Modifier.fillMaxWidth())
        }

        is LoadState.Failed -> {
            TextButton(onClick = viewModel::retry) { Text(stringResource(Res.string.evaluation_retry)) }
        }

        is LoadState.Ready -> {
            val value = current.value
            Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterLg)) {
                PersonalRating(value, viewModel::rate)
                Discussion(value.comments, state, viewModel)
            }
        }
    }
}

@Composable
private fun PersonalRating(
    evaluation: ListingEvaluation,
    onRate: (Int) -> Unit,
) {
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    ListingDetailCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListingDetailHeading(Res.string.evaluation_rating, Modifier.weight(1f))
            Text(
                stringResource(Res.string.evaluation_personal),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
        Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            (Rating.MIN_STARS..Rating.MAX_STARS).forEach { stars ->
                val label = stringResource(Res.string.evaluation_stars, stars)
                val filled = stars <= (evaluation.myStars ?: 0)
                IconButton(
                    onClick = { onRate(stars) },
                    modifier =
                        Modifier.weight(1f).semantics {
                            contentDescription = label
                            selected = stars == evaluation.myStars
                            role = Role.RadioButton
                        },
                ) {
                    Text(
                        if (filled) "★" else "☆",
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (filled) HomingTheme.extendedColors.accentWarm else colors.onSurfaceVariant,
                    )
                }
            }
        }
        if (evaluation.others.isNotEmpty()) {
            HorizontalDivider(color = colors.outlineVariant)
            evaluation.others.forEach { rating ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ParticipantAvatar(rating.person, Modifier.size(24.dp))
                    Text(
                        stringResource(Res.string.evaluation_member_rating, name(rating.person), rating.stars),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Discussion(
    comments: List<CommentItem>,
    state: ListingEvaluationUiState,
    viewModel: ListingEvaluationViewModel,
) {
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    val inputLabel = stringResource(Res.string.evaluation_comment_placeholder)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
        ListingDetailHeading(Res.string.evaluation_comments)
        if (comments.isEmpty()) {
            Text(
                stringResource(Res.string.evaluation_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        comments.forEach { item -> CommentCard(item, viewModel.now()) { viewModel.deleteComment(item) } }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                state = viewModel.draft,
                enabled = !state.sending,
                modifier = Modifier.weight(1f).semantics { contentDescription = inputLabel },
                placeholder = { Text(inputLabel) },
                isError = state.invalidComment,
                shape = MaterialTheme.shapes.extraLarge,
            )
            FilledIconButton(onClick = viewModel::sendComment, enabled = !state.sending) {
                Icon(HomingIcons.Send, contentDescription = stringResource(Res.string.evaluation_send))
            }
        }
        if (state.invalidComment) {
            Text(stringResource(Res.string.evaluation_invalid), color = colors.error)
        }
        MessageBanner(message = state.error.text(), isError = true)
        Text(
            stringResource(Res.string.evaluation_policy),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun CommentCard(
    item: CommentItem,
    now: Instant,
    onDelete: () -> Unit,
) {
    val spacing = HomingTheme.spacing
    val colors = MaterialTheme.colorScheme
    ListingDetailCard {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
            ParticipantAvatar(item.author, Modifier.size(32.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.gutterXs),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
                    Text(name(item.author), style = MaterialTheme.typography.labelLarge)
                    Text(
                        timeAgo(item.comment.createdAt, now),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(item.comment.text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                if (item.canDelete) {
                    TextButton(onClick = onDelete) { Text(stringResource(Res.string.evaluation_delete)) }
                }
            }
        }
    }
}

@Composable
private fun ParticipantAvatar(
    person: Person,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val initial = (person as? Person.Member)?.name?.firstOrNull()?.uppercase()
    Surface(
        modifier = modifier.clearAndSetSemantics {},
        shape = CircleShape,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (initial != null) {
                Text(initial, style = MaterialTheme.typography.labelMedium)
            } else {
                Icon(HomingIcons.Person, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}
