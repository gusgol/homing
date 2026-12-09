package com.gusgol.homing.feature.members

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.component.SecondaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.platform.rememberTextSharing
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.invite_body
import com.gusgol.homing.resources.invite_copied
import com.gusgol.homing.resources.invite_copy
import com.gusgol.homing.resources.invite_create
import com.gusgol.homing.resources.invite_done
import com.gusgol.homing.resources.invite_email_label
import com.gusgol.homing.resources.invite_email_placeholder
import com.gusgol.homing.resources.invite_ready_body
import com.gusgol.homing.resources.invite_ready_title
import com.gusgol.homing.resources.invite_share
import com.gusgol.homing.resources.invite_share_message
import com.gusgol.homing.resources.invite_share_message_anonymous
import com.gusgol.homing.resources.invite_title
import com.gusgol.homing.resources.join_accept
import com.gusgol.homing.resources.join_back
import com.gusgol.homing.resources.join_body
import com.gusgol.homing.resources.join_decline
import com.gusgol.homing.resources.join_error_title
import com.gusgol.homing.resources.join_expired_body
import com.gusgol.homing.resources.join_expired_title
import com.gusgol.homing.resources.join_invalid_body
import com.gusgol.homing.resources.join_invalid_title
import com.gusgol.homing.resources.join_revoked_body
import com.gusgol.homing.resources.join_revoked_title
import com.gusgol.homing.resources.join_search_label
import com.gusgol.homing.resources.join_title
import com.gusgol.homing.resources.join_title_anonymous
import com.gusgol.homing.resources.join_used_body
import com.gusgol.homing.resources.join_used_title
import com.gusgol.homing.resources.join_wrong_account_body
import com.gusgol.homing.resources.join_wrong_account_title
import com.gusgol.homing.resources.open_invite_body
import com.gusgol.homing.resources.open_invite_continue
import com.gusgol.homing.resources.open_invite_label
import com.gusgol.homing.resources.open_invite_placeholder
import com.gusgol.homing.resources.open_invite_title
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.HomingWordmark
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.text
import org.jetbrains.compose.resources.stringResource

/** Owner invites someone by email, then shares the link. The link is shown only here, once. */
@Composable
fun InviteMemberScreen(
    viewModel: InviteMemberViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val created = state.created
    if (created != null) {
        InviteReady(invite = created, onDone = onBack, modifier = modifier)
        return
    }
    FormScaffold(
        title = stringResource(Res.string.invite_title),
        body = stringResource(Res.string.invite_body),
        onBack = onBack,
        footer = {},
        modifier = modifier,
    ) {
        MessageBanner(message = state.error.text(), isError = true)
        HomingTextField(
            state = viewModel.email,
            onEdited = viewModel::onEmailEdited,
            label = stringResource(Res.string.invite_email_label),
            placeholder = stringResource(Res.string.invite_email_placeholder),
            leadingIcon = HomingIcons.Mail,
            error = state.emailError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Send,
            contentType = ContentType.EmailAddress,
            onImeAction = viewModel::submit,
            enabled = !state.submitting,
        )
        PrimaryActionButton(
            text = stringResource(Res.string.invite_create),
            onClick = viewModel::submit,
            loading = state.submitting,
        )
    }
}

@Composable
private fun InviteReady(
    invite: CreatedInvite,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sharing = rememberTextSharing()
    var copied by remember { mutableStateOf(false) }
    val message =
        invite.inviterName?.takeIf { it.isNotBlank() }?.let {
            stringResource(Res.string.invite_share_message, it, invite.searchName, invite.link)
        } ?: stringResource(Res.string.invite_share_message_anonymous, invite.searchName, invite.link)
    CenteredPanel(modifier = modifier) {
        TonalIcon(HomingIcons.Link)
        Title(stringResource(Res.string.invite_ready_title))
        Body(stringResource(Res.string.invite_ready_body, invite.email))
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = invite.link,
                style = HomingTheme.extendedTypography.monoSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(HomingTheme.spacing.gutterMd),
            )
        }
        PrimaryActionButton(text = stringResource(Res.string.invite_share), onClick = { sharing.share(message) })
        SecondaryActionButton(
            text = stringResource(if (copied) Res.string.invite_copied else Res.string.invite_copy),
            onClick = {
                sharing.copy(invite.link)
                copied = true
            },
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(onClick = onDone) {
            Text(stringResource(Res.string.invite_done), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Opens an invitation from a link and lets the invited account join. */
@Composable
fun JoinSearchScreen(
    viewModel: JoinSearchViewModel,
    onJoined: (searchId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) { (state as? JoinState.Joined)?.let { onJoined(it.searchId) } }
    val fill = modifier.fillMaxSize()
    val back = @Composable {
        SecondaryActionButton(
            text = stringResource(Res.string.join_back),
            onClick = onClose,
            modifier = Modifier.widthIn(min = 240.dp),
        )
    }
    Scaffold(modifier = fill, containerColor = MaterialTheme.colorScheme.surface) { padding ->
        val content = Modifier.fillMaxSize().padding(padding)
        when (val current = state) {
            JoinState.Loading, is JoinState.Joined -> {
                LoadingContent(content)
            }

            is JoinState.Failed -> {
                ErrorContent(stringResource(Res.string.join_error_title), current.error, viewModel::retry, content)
            }

            JoinState.Invalid -> {
                MessageContent(
                    title = stringResource(Res.string.join_invalid_title),
                    body = stringResource(Res.string.join_invalid_body),
                    icon = HomingIcons.Link,
                    action = back,
                    modifier = content,
                )
            }

            JoinState.Expired -> {
                MessageContent(
                    title = stringResource(Res.string.join_expired_title),
                    body = stringResource(Res.string.join_expired_body),
                    icon = HomingIcons.Schedule,
                    action = back,
                    modifier = content,
                )
            }

            JoinState.Revoked -> {
                MessageContent(
                    title = stringResource(Res.string.join_revoked_title),
                    body = stringResource(Res.string.join_revoked_body),
                    icon = HomingIcons.Close,
                    action = back,
                    modifier = content,
                )
            }

            JoinState.Used -> {
                MessageContent(
                    title = stringResource(Res.string.join_used_title),
                    body = stringResource(Res.string.join_used_body),
                    icon = HomingIcons.Link,
                    action = back,
                    modifier = content,
                )
            }

            is JoinState.WrongAccount -> {
                MessageContent(
                    title = stringResource(Res.string.join_wrong_account_title),
                    body = stringResource(Res.string.join_wrong_account_body, current.email),
                    icon = HomingIcons.Mail,
                    action = back,
                    modifier = content,
                )
            }

            is JoinState.Ready -> {
                CenteredPanel(modifier = content) {
                    HomingWordmark()
                    TonalIcon(HomingIcons.Group)
                    Title(
                        current.invitation.invitedByName?.takeIf { it.isNotBlank() }?.let {
                            stringResource(Res.string.join_title, it)
                        } ?: stringResource(Res.string.join_title_anonymous),
                    )
                    Text(
                        text = stringResource(Res.string.join_search_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = current.invitation.searchName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Body(stringResource(Res.string.join_body))
                    MessageBanner(message = current.error.text(), isError = true)
                    PrimaryActionButton(
                        text = stringResource(Res.string.join_accept),
                        onClick = viewModel::accept,
                        loading = current.joining,
                    )
                    SecondaryActionButton(text = stringResource(Res.string.join_decline), onClick = onClose)
                }
            }
        }
    }
}

/** Paste an invite link (messengers often don't open `homing://` links). */
@Composable
fun OpenInviteScreen(
    viewModel: OpenInviteViewModel,
    onBack: () -> Unit,
    onOpen: (InviteLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.link) {
        state.link?.let {
            viewModel.consumed()
            onOpen(it)
        }
    }
    FormScaffold(
        title = stringResource(Res.string.open_invite_title),
        body = stringResource(Res.string.open_invite_body),
        onBack = onBack,
        footer = {},
        modifier = modifier,
    ) {
        HomingTextField(
            state = viewModel.text,
            onEdited = viewModel::onEdited,
            label = stringResource(Res.string.open_invite_label),
            placeholder = stringResource(Res.string.open_invite_placeholder),
            leadingIcon = HomingIcons.Link,
            error = state.error,
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
            onImeAction = viewModel::submit,
        )
        PrimaryActionButton(text = stringResource(Res.string.open_invite_continue), onClick = viewModel::submit)
    }
}

@Composable
private fun CenteredPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val spacing = HomingTheme.spacing
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterXl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
        ) { content() }
    }
}

@Composable
private fun TonalIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(HomingTheme.spacing.gutterMd).size(28.dp))
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Body(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
