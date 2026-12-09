package com.gusgol.homing.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.component.SecondaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.profile_sign_out
import com.gusgol.homing.resources.profile_title
import org.jetbrains.compose.resources.stringResource

/** "Perfil" tab: who is signed in, and sign-out. Account settings and deletion come with issue #13. */
@Composable
fun ProfileScreen(
    user: AuthUser,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HomingTheme.spacing
    Box(modifier = modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterMd),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
        ) {
            Text(
                text = stringResource(Res.string.profile_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.gutterMd),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(spacing.gutterXs),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.padding(bottom = spacing.gutterSm),
                    ) {
                        Icon(
                            HomingIcons.Person,
                            contentDescription = null,
                            modifier = Modifier.padding(spacing.gutterSm).size(28.dp),
                        )
                    }
                    user.displayName?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    user.email?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            SecondaryActionButton(text = stringResource(Res.string.profile_sign_out), onClick = onSignOut)
        }
    }
}
