package com.gusgol.homing.feature.auth

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.gusgol.homing.core.domain.auth.AuthError
import org.jetbrains.compose.resources.stringResource

/** "Question? Action" footer link. */
@Composable
internal fun AuthFooterLink(
    prompt: String,
    action: String,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onClick) { Text(action, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
internal fun AuthError?.text(): String? = this?.let { stringResource(it.message()) }
