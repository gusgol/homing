package com.gusgol.homing.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.resources.Res
import com.gusgol.homing.core.designsystem.resources.listing_search_mark
import org.jetbrains.compose.resources.painterResource

@Composable
fun ListingSearchIcon() {
    Icon(
        painter = painterResource(Res.drawable.listing_search_mark),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(20.dp),
    )
}
