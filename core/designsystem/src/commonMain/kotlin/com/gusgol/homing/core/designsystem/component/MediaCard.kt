package com.gusgol.homing.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.theme.homingCardShadow

@Composable
fun MediaCard(
    onClick: () -> Unit,
    media: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().homingCardShadow(shape),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(
                        max = 200.dp,
                    ).aspectRatio(1.9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                content = media,
            )
            content()
        }
    }
}
