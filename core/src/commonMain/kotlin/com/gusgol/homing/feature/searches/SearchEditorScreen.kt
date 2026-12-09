package com.gusgol.homing.feature.searches

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.search_editor_create
import com.gusgol.homing.resources.search_editor_description_label
import com.gusgol.homing.resources.search_editor_description_placeholder
import com.gusgol.homing.resources.search_editor_edit_body
import com.gusgol.homing.resources.search_editor_edit_title
import com.gusgol.homing.resources.search_editor_name_label
import com.gusgol.homing.resources.search_editor_name_placeholder
import com.gusgol.homing.resources.search_editor_new_body
import com.gusgol.homing.resources.search_editor_new_title
import com.gusgol.homing.resources.search_editor_save
import com.gusgol.homing.resources.search_missing_body
import com.gusgol.homing.resources.search_missing_title
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.LoadingContent
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.MessageContent
import com.gusgol.homing.ui.components.text
import org.jetbrains.compose.resources.stringResource

/** Create a Search or edit its name and description. [onSaved] receives the Search id. */
@Composable
fun SearchEditorScreen(
    viewModel: SearchEditorViewModel,
    onBack: () -> Unit,
    onSaved: (searchId: String, created: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedSearchId) { state.savedSearchId?.let { onSaved(it, state.isNew) } }
    FormScaffold(
        title =
            stringResource(
                if (state.isNew) Res.string.search_editor_new_title else Res.string.search_editor_edit_title,
            ),
        body =
            stringResource(
                if (state.isNew) Res.string.search_editor_new_body else Res.string.search_editor_edit_body,
            ),
        onBack = onBack,
        footer = {},
        modifier = modifier,
    ) {
        when {
            state.loading -> {
                LoadingContent()
            }

            state.missing -> {
                MessageContent(
                    title = stringResource(Res.string.search_missing_title),
                    body = stringResource(Res.string.search_missing_body),
                )
            }

            else -> {
                MessageBanner(message = state.error.text(), isError = true)
                HomingTextField(
                    state = viewModel.name,
                    onEdited = viewModel::onNameEdited,
                    label = stringResource(Res.string.search_editor_name_label),
                    placeholder = stringResource(Res.string.search_editor_name_placeholder),
                    leadingIcon = HomingIcons.Home,
                    error = state.nameError,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    enabled = !state.submitting,
                    autoCorrect = true,
                    capitalization = KeyboardCapitalization.Sentences,
                )
                HomingTextField(
                    state = viewModel.description,
                    onEdited = viewModel::onDescriptionEdited,
                    label = stringResource(Res.string.search_editor_description_label),
                    placeholder = stringResource(Res.string.search_editor_description_placeholder),
                    leadingIcon = HomingIcons.Edit,
                    error = state.descriptionError,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                    enabled = !state.submitting,
                    singleLine = false,
                    autoCorrect = true,
                    capitalization = KeyboardCapitalization.Sentences,
                )
                PrimaryActionButton(
                    text =
                        stringResource(
                            if (state.isNew) Res.string.search_editor_create else Res.string.search_editor_save,
                        ),
                    onClick = viewModel::submit,
                    loading = state.submitting,
                )
            }
        }
    }
}
