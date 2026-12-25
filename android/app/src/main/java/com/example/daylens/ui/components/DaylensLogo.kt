package com.example.daylens.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import com.example.daylens.R

@Composable
fun DaylensLogo(modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    Image(
        painter = painterResource(if (dark) R.drawable.daylens_logo_dark else R.drawable.daylens_logo),
        contentDescription = null,
        modifier = modifier
    )
}
