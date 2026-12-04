package com.gusgol.homing.feature.members

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.auth.CredentialValidation
import com.gusgol.homing.core.domain.search.Invitation
import com.gusgol.homing.core.domain.search.InvitationStatus
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.core.domain.search.InviteToken
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Who is in a Search and, for its owner, the invitations still waiting for an answer. */
data class MembersContent(
    val search: Search,
    val members: List<SearchMember>,
    val pendingInvitations: List<Invitation>,
    val isOwner: Boolean,
)

data class MembersActionState(
    val busy: Boolean = false,
    val error: DataError? = null,
    /** Set once the user left the Search, so the screen can close. */
    val left: Boolean = false,
)

class MembersViewModel(
    val user: AuthUser,
    private val searchId: String,
    searches: SearchRepository,
    private val memberships: MembershipRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val retries = MutableStateFlow(0)

    /** Null content: the Search is gone or no longer shared with the user. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<LoadState<MembersContent?>> =
        retryableState(retries) {
            searches.search(searchId).flatMapLatest { search ->
                if (search == null) {
                    flowOf(null)
                } else {
                    val isOwner = search.ownerId == user.uid
                    val invitations = if (isOwner) memberships.invitations(searchId) else flowOf(emptyList())
                    combine(memberships.members(searchId), invitations) { members, invites ->
                        val now = clock.now()
                        MembersContent(
                            search = search,
                            members = members,
                            pendingInvitations = invites.filter { it.status(now) == InvitationStatus.Pending },
                            isOwner = isOwner,
                        )
                    }
                }
            }
        }

    private val mutableActions = MutableStateFlow(MembersActionState())
    val actions: StateFlow<MembersActionState> = mutableActions.asStateFlow()

    fun now(): Instant = clock.now()

    fun retry() = retries.update { it + 1 }

    fun remove(uid: String) = run { memberships.removeMember(searchId, uid) }

    fun revoke(invitationId: String) = run { memberships.revoke(searchId, invitationId) }

    fun leave() =
        run(onSuccess = { mutableActions.update { it.copy(left = true) } }) {
            memberships.leave(searchId, user.uid)
        }

    fun dismissError() = mutableActions.update { it.copy(error = null) }

    private fun run(
        onSuccess: () -> Unit = {},
        block: suspend () -> Outcome<Unit>,
    ) {
        if (mutableActions.value.busy) return
        mutableActions.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val result = block()) {
                is Outcome.Success -> {
                    mutableActions.update { it.copy(busy = false) }
                    onSuccess()
                }

                is Outcome.Failure -> {
                    mutableActions.update { it.copy(busy = false, error = result.error) }
                }
            }
        }
    }
}

data class InviteUiState(
    val emailError: FieldError? = null,
    val submitting: Boolean = false,
    val error: DataError? = null,
    /** Set once the invitation exists: what to share, and with whom. */
    val created: CreatedInvite? = null,
)

data class CreatedInvite(
    val email: String,
    val link: String,
    val searchName: String,
    val inviterName: String?,
)

/** Creates an invitation and hands back the only copy of its link. */
class InviteMemberViewModel(
    private val user: AuthUser,
    private val searchId: String,
    private val searches: SearchRepository,
    private val memberships: MembershipRepository,
    private val randomBytes: (Int) -> ByteArray,
) : ViewModel() {
    val email = TextFieldState()
    private val mutableState = MutableStateFlow(InviteUiState())
    val state: StateFlow<InviteUiState> = mutableState.asStateFlow()

    fun onEmailEdited() = mutableState.update { it.copy(emailError = null, error = null) }

    fun submit() {
        if (mutableState.value.submitting) return
        val address =
            email.text
                .toString()
                .trim()
                .lowercase()
        val emailError =
            CredentialValidation.email(address)
                ?: FieldError.OwnEmail.takeIf { address == user.email?.trim()?.lowercase() }
        if (emailError != null) {
            mutableState.update { it.copy(emailError = emailError) }
            return
        }
        mutableState.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val search = runCatching { searches.search(searchId).first() }.getOrNull()
            if (search == null) {
                mutableState.update { it.copy(submitting = false, error = DataError.NotFound) }
                return@launch
            }
            val token = InviteToken.from(randomBytes(InviteToken.BYTES))
            when (val result = memberships.invite(search, user, address, token)) {
                is Outcome.Success -> {
                    mutableState.update {
                        it.copy(
                            submitting = false,
                            created =
                                CreatedInvite(
                                    email = address,
                                    link = InviteLink(searchId, token).format(),
                                    searchName = search.name,
                                    inviterName = user.displayName,
                                ),
                        )
                    }
                }

                is Outcome.Failure -> {
                    mutableState.update { it.copy(submitting = false, error = result.error) }
                }
            }
        }
    }
}

sealed interface JoinState {
    data object Loading : JoinState

    /** Missing, tampered, or addressed to another account (the rules hide those). */
    data object Invalid : JoinState

    data object Expired : JoinState

    data object Revoked : JoinState

    data object Used : JoinState

    data class WrongAccount(
        val email: String,
    ) : JoinState

    data class Ready(
        val invitation: Invitation,
        val joining: Boolean = false,
        val error: DataError? = null,
    ) : JoinState

    data class Joined(
        val searchId: String,
    ) : JoinState

    data class Failed(
        val error: DataError,
    ) : JoinState
}

/** Opens an invite link and joins its Search. */
class JoinSearchViewModel(
    private val user: AuthUser,
    private val link: InviteLink,
    private val memberships: MembershipRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val mutableState = MutableStateFlow<JoinState>(JoinState.Loading)
    val state: StateFlow<JoinState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        mutableState.value = JoinState.Loading
        viewModelScope.launch {
            mutableState.value =
                when (val result = memberships.invitation(link)) {
                    is Outcome.Failure -> JoinState.Failed(result.error)
                    is Outcome.Success -> result.value?.let(::stateOf) ?: JoinState.Invalid
                }
        }
    }

    private fun stateOf(invitation: Invitation): JoinState =
        when (invitation.status(clock.now())) {
            InvitationStatus.Accepted -> {
                if (invitation.acceptedBy == user.uid) JoinState.Joined(invitation.searchId) else JoinState.Used
            }

            InvitationStatus.Revoked -> {
                JoinState.Revoked
            }

            InvitationStatus.Expired -> {
                JoinState.Expired
            }

            InvitationStatus.Pending -> {
                // The owner can read their own invitations; only the invited account can accept.
                if (invitation.email != user.email?.trim()?.lowercase()) {
                    JoinState.WrongAccount(invitation.email)
                } else {
                    JoinState.Ready(invitation)
                }
            }
        }

    fun accept() {
        val ready = mutableState.value as? JoinState.Ready ?: return
        if (ready.joining) return
        mutableState.value = ready.copy(joining = true, error = null)
        viewModelScope.launch {
            mutableState.value =
                when (val result = memberships.accept(ready.invitation, user)) {
                    is Outcome.Success -> JoinState.Joined(ready.invitation.searchId)
                    is Outcome.Failure -> ready.copy(joining = false, error = result.error)
                }
        }
    }
}

data class OpenInviteUiState(
    val error: FieldError? = null,
    val link: InviteLink? = null,
)

/** Pasting an invite link, for messengers that don't open `homing://` links. */
class OpenInviteViewModel : ViewModel() {
    val text = TextFieldState()
    private val mutableState = MutableStateFlow(OpenInviteUiState())
    val state: StateFlow<OpenInviteUiState> = mutableState.asStateFlow()

    fun onEdited() = mutableState.update { it.copy(error = null) }

    fun submit() {
        val input = text.text.toString()
        val link = InviteLink.parse(input)
        mutableState.value =
            when {
                input.isBlank() -> OpenInviteUiState(error = FieldError.Required)
                link == null -> OpenInviteUiState(error = FieldError.InvalidInviteLink)
                else -> OpenInviteUiState(link = link)
            }
    }

    fun consumed() = mutableState.update { it.copy(link = null) }
}
