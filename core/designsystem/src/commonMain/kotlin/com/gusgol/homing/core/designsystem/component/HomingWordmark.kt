package com.gusgol.homing.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.resources.Res
import com.gusgol.homing.core.designsystem.resources.homing_mark
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import org.jetbrains.compose.resources.painterResource

/** Home glyph plus "Homing", as in the Stitch headers. */
@Composable
fun HomingWordmark(
    name: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
    ) {
        Icon(
            painter = painterResource(Res.drawable.homing_mark),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
