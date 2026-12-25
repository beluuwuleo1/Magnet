package app.magnet.chat.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.magnet.chat.R

@Composable
internal fun LiquidNavigationDock(
    isChat: Boolean,
    isDot: Boolean,
    onChat: () -> Unit,
    onCode: () -> Unit,
    onDot: () -> Unit,
    onMore: (() -> Unit)?,
) {
    val inHub = onMore == null
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DockItem(stringResource(R.string.conversation_chat), Icons.Filled.Home,
            !inHub && isChat, onChat, Modifier.weight(1f))
        DockItem(stringResource(R.string.conversation_code), Icons.Outlined.Code,
            !inHub && !isChat && !isDot, onCode, Modifier.weight(1f))
        DockItem("Aether", null, !inHub && isDot, onDot, Modifier.weight(1f))
        DockItem(stringResource(R.string.work_more), Icons.Outlined.Widgets,
            inHub, onMore, Modifier.weight(1f))
    }
}

@Composable
private fun DockItem(label: String, icon: ImageVector?, active: Boolean, action: (() -> Unit)?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && !app.magnet.chat.ui.theme.LocalLiteEffects.current) .93f else 1f,
        spring(dampingRatio = .8f, stiffness = 650f), label = "dock press",
    )
    val fill by animateColorAsState(if (active) colors.secondaryContainer else Color.Transparent, label = "dock selection")
    val shape = RoundedCornerShape(18.dp)
    val tint = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant
    Column(
        modifier.heightIn(min = 56.dp).clip(shape).background(fill)
            .then(if (active) Modifier.border(BorderStroke(1.dp, colors.outlineVariant), shape) else Modifier)
            .semantics(mergeDescendants = true) { selected = active }
            .then(if (action != null) Modifier.clickable(interactionSource = interaction,
                indication = androidx.compose.material3.ripple(), role = Role.Tab, onClick = action) else Modifier)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        val glyph = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        if (icon == null) app.magnet.chat.ui.common.AetherMark(22.dp, glyph)
        else Icon(icon, null, glyph, tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
