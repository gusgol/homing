package com.gusgol.homing.feature.listings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.listing.CapturedImage
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.platform.rememberImagePicker
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.capture_body
import com.gusgol.homing.resources.capture_choose_search
import com.gusgol.homing.resources.capture_image_description
import com.gusgol.homing.resources.capture_image_label
import com.gusgol.homing.resources.capture_image_preparing
import com.gusgol.homing.resources.capture_image_remove
import com.gusgol.homing.resources.capture_image_too_large
import com.gusgol.homing.resources.capture_image_unreadable
import com.gusgol.homing.resources.capture_link_label
import com.gusgol.homing.resources.capture_link_placeholder
import com.gusgol.homing.resources.capture_no_searches
import com.gusgol.homing.resources.capture_or
import com.gusgol.homing.resources.capture_pick_image
import com.gusgol.homing.resources.capture_save
import com.gusgol.homing.resources.capture_search_required
import com.gusgol.homing.resources.capture_title
import com.gusgol.homing.resources.common_retry
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.text
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/** Paste a listing link or choose an image (or receive either from the share sheet) and pick the Search. */
@Composable
fun CaptureScreen(
    viewModel: CaptureViewModel,
    onBack: () -> Unit,
    onSaved: (SavedCapture) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val searches by viewModel.searches.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { state.saved?.let(onSaved) }
    val pickImage = rememberImagePicker(viewModel::onImagePicked)
    CaptureContent(
        link = viewModel.link,
        state = state,
        searches = if (viewModel.choosesSearch) searches else null,
        onLinkEdited = viewModel::onLinkEdited,
        onPickImage = pickImage,
        onRemoveImage = viewModel::removeImage,
        onSelect = viewModel::select,
        onRetry = viewModel::retry,
        onSubmit = viewModel::submit,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun CaptureContent(
    link: TextFieldState,
    state: CaptureUiState,
    searches: LoadState<List<Search>>?,
    onLinkEdited: () -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormScaffold(
        title = stringResource(Res.string.capture_title),
        body = stringResource(Res.string.capture_body),
        onBack = onBack,
        footer = {
            PrimaryActionButton(
                text = stringResource(Res.string.capture_save),
                onClick = onSubmit,
                loading = state.submitting,
                modifier = Modifier.padding(horizontal = HomingTheme.spacing.pageMargin),
            )
        },
        modifier = modifier,
    ) {
        MessageBanner(message = state.error.text(), isError = true)
        val image = state.image
        if (image != null) {
            ImagePreview(image, enabled = !state.submitting, onRemove = onRemoveImage)
        } else {
            HomingTextField(
                state = link,
                onEdited = onLinkEdited,
                label = stringResource(Res.string.capture_link_label),
                placeholder = stringResource(Res.string.capture_link_placeholder),
                leadingIcon = HomingIcons.Link,
                error = state.linkError,
                keyboardType = KeyboardType.Uri,
                imeAction = if (searches == null) ImeAction.Done else ImeAction.Next,
                onImeAction = if (searches == null) onSubmit else null,
                enabled = !state.submitting,
            )
            Text(
                text = stringResource(Res.string.capture_or),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            OutlinedButton(
                onClick = onPickImage,
                enabled = !state.submitting && !state.preparingImage,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                if (state.preparingImage) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(HomingTheme.spacing.gutterSm))
                    Text(
                        stringResource(Res.string.capture_image_preparing),
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Icon(HomingIcons.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(HomingTheme.spacing.gutterSm))
                    Text(stringResource(Res.string.capture_pick_image), style = MaterialTheme.typography.labelLarge)
                }
            }
            state.imageProblem?.let { problem ->
                MessageBanner(
                    message =
                        stringResource(
                            when (problem) {
                                ImageProblem.Unreadable -> Res.string.capture_image_unreadable
                                ImageProblem.TooLarge -> Res.string.capture_image_too_large
                            },
                        ),
                    isError = true,
                )
            }
        }
        if (searches != null) {
            SearchChooser(searches, state.selectedSearchId, state.searchError != null, onSelect, onRetry)
        }
    }
}

@Composable
private fun ImagePreview(
    image: CapturedImage,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val bitmap = remember(image) { runCatching { image.bytes.decodeToImageBitmap() }.getOrNull() }
    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm)) {
        Text(
            text = stringResource(Res.string.capture_image_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(Res.string.capture_image_description),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        TextButton(onClick = onRemove, enabled = enabled, modifier = Modifier.align(Alignment.End)) {
            Icon(HomingIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(HomingTheme.spacing.gutterXs))
            Text(stringResource(Res.string.capture_image_remove))
        }
    }
}

@Composable
private fun SearchChooser(
    searches: LoadState<List<Search>>,
    selectedId: String?,
    showRequired: Boolean,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val spacing = HomingTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
        Text(
            text = stringResource(Res.string.capture_choose_search),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.semantics { heading() },
        )
        when (searches) {
            LoadState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            is LoadState.Failed -> {
                MessageBanner(message = searches.error.text(), isError = true)
                TextButton(onClick = onRetry) { Text(stringResource(Res.string.common_retry)) }
            }

            is LoadState.Ready -> {
                if (searches.value.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.capture_no_searches),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(spacing.gutterSm),
                ) {
                    val onlyOne = searches.value.singleOrNull()?.id
                    searches.value.forEach { search ->
                        SearchOption(
                            search,
                            selected = search.id == (selectedId ?: onlyOne),
                            onSelect = { onSelect(search.id) },
                        )
                    }
                }
                if (showRequired) {
                    Text(
                        text = stringResource(Res.string.capture_search_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchOption(
    search: Search,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.secondaryContainer else colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.padding(
                    horizontal = HomingTheme.spacing.gutterSm,
                    vertical = HomingTheme.spacing.gutterXs,
                ),
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(HomingTheme.spacing.gutterSm))
            Text(
                text = search.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
