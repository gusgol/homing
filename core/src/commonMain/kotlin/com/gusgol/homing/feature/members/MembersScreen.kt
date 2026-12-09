package com.gusgol.homing.feature.members

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.component.SecondaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.designsystem.theme.homingCardShadow
import com.gusgol.homing.core.domain.search.Invitation
import com.gusgol.homing.core.domain.search.MemberRole
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_back
import com.gusgol.homing.resources.common_cancel
import com.gusgol.homing.resources.members_error_title
import com.gusgol.homing.resources.members_invite
import com.gusgol.homing.resources.members_invite_cancel
import com.gusgol.homing.resources.members_invite_expires
import com.gusgol.homing.resources.members_invite_expires_today
import com.gusgol.homing.resources.members_leave
import com.gusgol.homing.resources.members_leave_body
import com.gusgol.homing.resources.members_leave_confirm
import com.gusgol.homing.resources.members_leave_title
import com.gusgol.homing.resources.members_member_hint
import com.gusgol.homing.resources.members_owner_hint
import com.gusgol.homing.resources.members_remove
import com.gusgol.homing.resources.members_remove_body
import com.gusgol.homing.resources.members_remove_confirm
import com.gusgol.homing.resources.members_remove_title
import com.gusgol.homing.resources.members_role_member
import com.gusgol.homing.resources.members_role_owner
import com.gusgol.homing.resources.members_section_invites
import com.gusgol.homing.resources.members_section_people
import com.gusgol.homing.resources.members_title
import com.gusgol.homing.resources.members_unnamed
import com.gusgol.homing.resources.members_you
import com.gusgol.homing.resources.search_missing_body
import com.gusgol.homing.resources.search_missing_title
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.ErrorContent
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.text
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private val ContentMaxWidth = 640.dp

/** Members of a Search; the owner also sees pending invitations and can invite or remove people. */
@Composable
fun MembersScreen(
    viewModel: MembersViewModel,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions by viewModel.actions.collectAsStateWithLifecycle()
    LaunchedEffect(actions.left) { if (actions.left) onLeft() }
    MembersContent(
        state = state,
        actions = actions,
        currentUid = viewModel.user.uid,
        now = remember(state) { viewModel.now() },
        onBack = onBack,
        onInvite = onInvite,
        onRemove = viewModel::remove,
        onRevoke = viewModel::revoke,
        onLeave = viewModel::leave,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MembersContent(
    state: LoadState<MembersContent?>,
    actions: MembersActionState,
    currentUid: String,
    now: Instant,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onRemove: (String) -> Unit,
    onRevoke: (String) -> Unit,
    onLeave: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmRemove by remember { mutableStateOf<SearchMember?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    val content = (state as? LoadState.Ready)?.value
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
                    Column {
                        Text(stringResource(Res.string.members_title), style = MaterialTheme.typography.titleLarge)
                        content?.let {
                            Text(
                                text = it.search.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val fill = Modifier.fillMaxSize().padding(padding)
        when (state) {
            LoadState.Loading -> {
                LoadingContent(fill)
            }

            is LoadState.Failed -> {
                ErrorContent(stringResource(Res.string.members_error_title), state.error, onRetry, fill)
            }

            is LoadState.Ready -> {
                if (content == null) {
                    MessageContent(
                        title = stringResource(Res.string.search_missing_title),
                        body = stringResource(Res.string.search_missing_body),
                        modifier = fill,
                    )
                } else {
                    Box(modifier = fill, contentAlignment = Alignment.TopCenter) {
                        MembersList(
                            content = content,
                            actions = actions,
                            currentUid = currentUid,
                            now = now,
                            onInvite = onInvite,
                            onRemove = { confirmRemove = it },
                            onRevoke = onRevoke,
                            onLeave = { confirmLeave = true },
                            modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    confirmRemove?.let { member ->
        val name = member.displayName ?: stringResource(Res.string.members_unnamed)
        ConfirmDialog(
            title = stringResource(Res.string.members_remove_title, name),
            body = stringResource(Res.string.members_remove_body, name),
            confirm = stringResource(Res.string.members_remove_confirm),
            onConfirm = {
                confirmRemove = null
                onRemove(member.uid)
            },
            onDismiss = { confirmRemove = null },
        )
    }
    if (confirmLeave) {
        ConfirmDialog(
            title = stringResource(Res.string.members_leave_title),
            body = stringResource(Res.string.members_leave_body),
            confirm = stringResource(Res.string.members_leave_confirm),
            onConfirm = {
                confirmLeave = false
                onLeave()
            },
            onDismiss = { confirmLeave = false },
        )
    }
}

@Composable
private fun MembersList(
    content: MembersContent,
    actions: MembersActionState,
    currentUid: String,
    now: Instant,
    onInvite: () -> Unit,
    onRemove: (SearchMember) -> Unit,
    onRevoke: (String) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HomingTheme.spacing
    LazyColumn(
        modifier = modifier,
        contentPadding =
            PaddingValues(
                start = spacing.pageMargin,
                end = spacing.pageMargin,
                top = spacing.gutterSm,
                bottom = spacing.section,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
    ) {
        item { MessageBanner(message = actions.error.text(), isError = true) }
        section(Res.string.members_section_people) {
            content.members.forEachIndexed { index, member ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                MemberRow(
                    member = member,
                    isYou = member.uid == currentUid,
                    canRemove = content.isOwner && member.role != MemberRole.Owner,
                    enabled = !actions.busy,
                    onRemove = { onRemove(member) },
                )
            }
        }
        if (content.isOwner && content.pendingInvitations.isNotEmpty()) {
            section(Res.string.members_section_invites) {
                content.pendingInvitations.forEachIndexed { index, invitation ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    InvitationRow(
                        invitation = invitation,
                        now = now,
                        enabled = !actions.busy,
                        onRevoke = { onRevoke(invitation.id) },
                    )
                }
            }
        }
        item {
            Text(
                text =
                    stringResource(
                        if (content.isOwner) Res.string.members_owner_hint else Res.string.members_member_hint,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            if (content.isOwner) {
                PrimaryActionButton(text = stringResource(Res.string.members_invite), onClick = onInvite)
            } else {
                SecondaryActionButton(text = stringResource(Res.string.members_leave), onClick = onLeave)
            }
        }
    }
}

private fun LazyListScope.section(
    title: StringResource,
    rows: @Composable () -> Unit,
) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            val shape = MaterialTheme.shapes.large
            Card(
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().homingCardShadow(shape),
            ) { rows() }
        }
    }
}

@Composable
private fun MemberRow(
    member: SearchMember,
    isYou: Boolean,
    canRemove: Boolean,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val name = member.displayName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.members_unnamed)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterMd),
        modifier = Modifier.fillMaxWidth().padding(HomingTheme.spacing.gutterMd),
    ) {
        Avatar(
            initial =
                member.displayName
                    ?.trim()
                    ?.firstOrNull()
                    ?.uppercaseChar(),
            icon = HomingIcons.Person,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isYou) stringResource(Res.string.members_you, name) else name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        if (member.role ==
                            MemberRole.Owner
                        ) {
                            Res.string.members_role_owner
                        } else {
                            Res.string.members_role_member
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canRemove) {
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(HomingIcons.Close, contentDescription = stringResource(Res.string.members_remove, name))
            }
        }
    }
}

@Composable
private fun InvitationRow(
    invitation: Invitation,
    now: Instant,
    enabled: Boolean,
    onRevoke: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterMd),
        modifier = Modifier.fillMaxWidth().padding(HomingTheme.spacing.gutterMd),
    ) {
        Avatar(initial = null, icon = HomingIcons.Mail)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = invitation.email,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = expiresText(invitation, now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRevoke, enabled = enabled) {
            Icon(
                HomingIcons.Close,
                contentDescription = stringResource(Res.string.members_invite_cancel, invitation.email),
            )
        }
    }
}

@Composable
private fun expiresText(
    invitation: Invitation,
    now: Instant,
): String {
    // A new invitation shows its full lifetime until the server timestamp arrives.
    val left = invitation.expiresAt?.let { it - now } ?: Invitation.INVITATION_TTL
    // Round up, so a fresh invitation reads "7 days" rather than "6".
    val days = kotlin.math.ceil(left / 1.days).toInt()
    return if (left < 1.days) {
        stringResource(Res.string.members_invite_expires_today)
    } else {
        pluralStringResource(Res.plurals.members_invite_expires, days, days)
    }
}

@Composable
private fun Avatar(
    initial: Char?,
    icon: ImageVector,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (initial != null) {
                Text(initial.toString(), style = MaterialTheme.typography.titleMedium)
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel), style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
