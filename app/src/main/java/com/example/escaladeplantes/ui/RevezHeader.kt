package com.example.escaladeplantes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.R
import com.example.escaladeplantes.ui.theme.LocalBrandPalette
import com.example.escaladeplantes.ui.theme.Space

@Composable
internal fun RevezHeader(
    showSymbol: Boolean,
    actions: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.Sm)
    ) {
        if (showSymbol) {
            RevezSymbol(size = 28.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                stringResource(R.string.brand_slogan),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        actions()
    }
}

@Composable
internal fun RevezSymbol(size: Dp, symbol: Int = LocalBrandPalette.current.symbol) {
    Image(
        painter = painterResource(symbol),
        contentDescription = null,
        modifier = Modifier.size(size)
    )
}
