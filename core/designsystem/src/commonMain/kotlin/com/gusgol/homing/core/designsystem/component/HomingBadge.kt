package com.gusgol.homing.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.gusgol.homing.core.designsystem.theme.HomingTheme

@Composable
fun HomingBadge(
    label: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(shape = CircleShape, color = containerColor, modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier =
                Modifier.padding(
                    horizontal = HomingTheme.spacing.gutterSm,
                    vertical = HomingTheme.spacing.gutterXs,
                ),
        )
    }
}
