package app.magnet.chat.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import app.magnet.chat.R

/** Same untinted artwork as the adaptive launcher icon. */
@Composable
fun AetherMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).background(
            Brush.linearGradient(listOf(Color(0xFF192949), Color(0xFF090E21))),
            RoundedCornerShape(size * 0.28f),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.aether_logo), contentDescription = null,
            modifier = Modifier.size(size * .82f))
    }
}
