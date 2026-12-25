package app.magnet.chat.ui.chat.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.magnet.chat.R
import app.magnet.chat.data.ChatAgentProfile
import app.magnet.chat.ui.theme.expressiveDefaultSpatialSpec
import app.magnet.chat.ui.theme.expressiveEffectsSpec
import app.magnet.chat.ui.theme.expressiveSpatialSpec
import app.magnet.chat.ui.theme.fastEffectsSpec
import app.magnet.chat.ui.theme.aetherGlass
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import app.magnet.chat.ui.common.AetherLogoMorph
import app.magnet.chat.ui.common.LogoMorph
import kotlinx.coroutines.launch

/** A starter either sends right away (agent prompts are complete) or fills the composer. */
private data class ChatStarter(val icon: ImageVector, val label: String, val text: String, val send: Boolean)

private data class StarterAccent(val container: Color, val content: Color, val shape: Shape)

/** The keyboard reduces the grid to a single strip, leaving room for the draft. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatEmptyState(
    agent: ChatAgentProfile?,
    agentSetup: (@Composable () -> Unit)?,
    startersVisible: Boolean,
    onSend: (String) -> Unit,
    onPrefill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val imeVisible = WindowInsets.isImeVisible
    val starters = when {
        !startersVisible -> emptyList()
        agent != null -> agent.starters.map { ChatStarter(agentIcon(agent.avatar), it, it, true) }
        else -> listOf(
            ChatStarter(Icons.Outlined.School, stringResource(R.string.chat_suggestion_explain),
                stringResource(R.string.chat_prefill_explain), false),
            ChatStarter(Icons.Outlined.Lightbulb, stringResource(R.string.chat_suggestion_ideas),
                stringResource(R.string.chat_prefill_ideas), false),
            ChatStarter(Icons.Outlined.EditNote, stringResource(R.string.chat_suggestion_draft),
                stringResource(R.string.chat_prefill_draft), false),
            ChatStarter(Icons.Outlined.Forum, stringResource(R.string.chat_suggestion_think),
                stringResource(R.string.chat_prefill_think), false),
        )
    }
    fun pick(starter: ChatStarter) {
        if (starter.send) onSend(starter.text) else onPrefill(starter.text.trimEnd() + " ")
    }
    Box(modifier.fillMaxWidth(), contentAlignment = if (imeVisible) Alignment.BottomCenter else Alignment.Center) {
        if (imeVisible) {
            if (starters.isNotEmpty()) StarterChips(starters, ::pick)
        } else {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (agent != null) AgentAvatar(agent.avatar)
                else app.magnet.chat.ui.common.AetherMark(56.dp)
                Text(agent?.name ?: stringResource(R.string.chat_empty_title),
                    style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface,
                    textAlign = TextAlign.Center)
                if (agent != null && agent.description.isNotBlank()) {
                    Text(agent.description, style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                if (agent == null && startersVisible) agentSetup?.invoke()
                if (starters.isNotEmpty()) StarterGrid(starters, ::pick)
            }
        }
    }
}

/** Alpha, rise and scale on the graphics layer only, so nothing below jumps as it enters. */
@Composable
private fun Modifier.enterRise(visible: Boolean, rise: Dp = 12.dp, fromScale: Float = 0.96f): Modifier {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, expressiveEffectsSpec(), label = "enterAlpha")
    val progress by animateFloatAsState(if (visible) 1f else 0f, expressiveSpatialSpec(), label = "enterRise")
    val risePx = with(LocalDensity.current) { rise.toPx() }
    return graphicsLayer {
        this.alpha = alpha.coerceIn(0f, 1f)
        translationY = (1f - progress) * risePx
        val scale = fromScale + (1f - fromScale) * progress
        scaleX = scale
        scaleY = scale
    }
}

/**
 * The cookie hero. Chat and Code show the AH monogram, which morphs into
 * sparkles (Chat) or "</>" (Code) and back: once after the entrance, then every
 * [LOGO_LOOP_MS]. A tap turns the cookie and replays the morph right away.
 * A chat agent keeps its own avatar instead.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChatHeroMark(icon: ImageVector?, morph: LogoMorph, visible: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val spin by animateFloatAsState(if (visible) 0f else -90f, expressiveDefaultSpatialSpec(), label = "heroSpin")
    val grow by animateFloatAsState(if (visible) 1f else 0.5f, expressiveDefaultSpatialSpec(), label = "heroGrow")
    val alpha by animateFloatAsState(if (visible) 1f else 0f, expressiveEffectsSpec(), label = "heroAlpha")
    val turn = remember { Animatable(0f) }
    val progress = remember(morph) { Animatable(0f) }
    var plays by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val showLogo = icon == null
    // Each tap bumps [plays], which cancels the running cycle and starts a fresh one
    // from wherever the glyph is, so rapid taps never stack or jump.
    LaunchedEffect(morph, plays, visible, showLogo) {
        if (!visible || !showLogo) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        if (plays == 0) delay(LOGO_FIRST_DELAY_MS)
        progress.animateTo(1f, tween(LOGO_MORPH_MS, easing = FastOutSlowInEasing))
        delay(LOGO_HOLD_MS)
        progress.animateTo(0f, tween(LOGO_MORPH_MS, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .size(64.dp)
            .graphicsLayer {
                rotationZ = spin + turn.value
                scaleX = grow
                scaleY = grow
                this.alpha = alpha.coerceIn(0f, 1f)
            }
            .clip(shape)
            .background(scheme.primaryContainer, shape)
            .then(
                if (showLogo) Modifier.clickable(
                    interactionSource = null,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.chat_logo_replay),
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    // Nine-sided cookie: any multiple of 40 degrees lands back on the same outline.
                    scope.launch { turn.animateTo(turn.targetValue + 120f, expressiveDefaultSpatialSpec()) }
                    plays++
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = icon, animationSpec = expressiveEffectsSpec(), label = "heroIcon") { current ->
            // Counter-rotate so the glyph stays upright while the cookie turns.
            val upright = Modifier.graphicsLayer { rotationZ = -(spin + turn.value) }
            if (current == null) {
                AetherLogoMorph(
                    morph = morph,
                    color = scheme.onPrimaryContainer,
                    progress = { progress.value },
                    modifier = Modifier.size(40.dp).then(upright),
                )
            } else {
                Icon(current, null, Modifier.size(36.dp).then(upright), tint = scheme.onPrimaryContainer)
            }
        }
    }
}

private const val LOGO_FIRST_DELAY_MS = 600L
private const val LOGO_MORPH_MS = 650
private const val LOGO_HOLD_MS = 1400L
private const val LOGO_LOOP_MS = 10_000L

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun starterAccent(index: Int): StarterAccent {
    val scheme = MaterialTheme.colorScheme
    val shape = when (index % 4) {
        0 -> MaterialShapes.Cookie4Sided
        1 -> MaterialShapes.Sunny
        2 -> MaterialShapes.Clover4Leaf
        else -> MaterialShapes.Cookie6Sided
    }.toShape()
    return when (index % 3) {
        0 -> StarterAccent(scheme.primaryContainer, scheme.onPrimaryContainer, shape)
        1 -> StarterAccent(scheme.tertiaryContainer, scheme.onTertiaryContainer, shape)
        else -> StarterAccent(scheme.secondaryContainer, scheme.onSecondaryContainer, shape)
    }
}

@Composable
private fun StarterGrid(starters: List<ChatStarter>, onTap: (ChatStarter) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val columns = if (LocalDensity.current.fontScale > 1.25f) 1 else 2
        starters.chunked(columns).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { column, starter ->
                    val index = row * columns + column
                    StarterCard(
                        starter, starterAccent(index),
                        Modifier.weight(1f).fillMaxHeight(),
                    ) { onTap(starter) }
                }
            }
        }
    }
}

/** Press squeezes the card and tightens its corners, the Expressive shape-morph response. */
@Composable
private fun StarterCard(starter: ChatStarter, accent: StarterAccent, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, expressiveSpatialSpec(), label = "starterScale")
    val corner by animateDpAsState(if (pressed) 12.dp else 16.dp, expressiveSpatialSpec(), label = "starterCorner")
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .aetherGlass(scheme.surfaceContainerLow, shape)
            .then(Modifier.border(1.dp, scheme.outlineVariant, shape))
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            }
            .heightIn(min = 92.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(32.dp).background(accent.container, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(starter.icon, null, Modifier.size(20.dp), tint = accent.content)
        }
        Text(starter.label, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Keyboard is up: one row of compact chips so the headline keeps its room. */
@Composable
private fun StarterChips(starters: List<ChatStarter>, onTap: (ChatStarter) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        starters.forEachIndexed { index, starter ->
            val accent = starterAccent(index)
            val shape = RoundedCornerShape(50)
            Row(
                Modifier
                    .clip(shape)
                    .aetherGlass(scheme.surfaceContainerHigh, shape)
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onTap(starter)
                    }
                    .heightIn(min = 44.dp)
                    .padding(start = 6.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).background(accent.container, accent.shape), contentAlignment = Alignment.Center) {
                    Icon(starter.icon, null, Modifier.size(16.dp), tint = accent.content)
                }
                Spacer(Modifier.width(8.dp))
                Text(starter.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

