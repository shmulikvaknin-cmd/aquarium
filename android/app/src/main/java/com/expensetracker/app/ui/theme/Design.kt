package com.expensetracker.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * The app's visual language: a softly lit background, frosted "glass" cards, a few vivid gradients
 * for the cards that matter most, colourful tags and gentle press and check animations.
 * Display only: nothing here reads or changes data.
 */
object Gradients {
    /** "הבא בתור": indigo to electric blue. White text passes 4.5:1 on both ends. */
    val hero = Brush.linearGradient(listOf(Color(0xFF4338CA), Color(0xFF6D28D9), Color(0xFF2563EB)))
    /** The week's spending. */
    val emerald = Brush.linearGradient(listOf(Color(0xFF047857), Color(0xFF0F766E)))
    /** The month's spending. */
    val sapphire = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF4338CA)))
    /** Comparison with the previous month. */
    val violet = Brush.linearGradient(listOf(Color(0xFF7E22CE), Color(0xFFBE185D)))
    /** The "+" button and the send button: warm coral. */
    val coral = Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFEA580C)))
    /** The assistant: violet to magenta. */
    val assistant = Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFDB2777)))
    /** The selected tab in the bottom dock. */
    val tab = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9)))
}

/** A colour for tags and icons, in a light and a dark shade so text on its tint stays readable. */
data class Accent(val light: Color, val dark: Color, val name: String = "") {
    @Composable fun color(): Color = if (LocalDarkTheme.current) dark else light
}

object Accents {
    val personal = Accent(Color(0xFF6D28D9), Color(0xFFA78BFA), "אישי")
    val home = Accent(Color(0xFF047857), Color(0xFF34D399), "בית")
    val calendar = Accent(Color(0xFFB45309), Color(0xFFFBBF24), "יומן")
    val important = Accent(Color(0xFFE11D48), Color(0xFFFB7185), "חשוב")
    val work = Accent(Color(0xFF4338CA), Color(0xFF818CF8), "עבודה")
    val magenta = Accent(Color(0xFFBE185D), Color(0xFFF472B6), "עוזר")
    val mail = Accent(Color(0xFF1D4ED8), Color(0xFF93C5FD), "Gmail")
    val local = Accent(Color(0xFF475569), Color(0xFFCBD5E1), "מקומי")
    val food = Accent(Color(0xFFC2410C), Color(0xFFFDBA74))
    val car = Accent(Color(0xFF1D4ED8), Color(0xFF93C5FD))
    val fun_ = Accent(Color(0xFF7E22CE), Color(0xFFD8B4FE))
    val health = Accent(Color(0xFFBE123C), Color(0xFFFDA4AF))
    val shopping = Accent(Color(0xFFA16207), Color(0xFFFDE047))
    val other = Accent(Color(0xFF475569), Color(0xFFCBD5E1))
}

/** The lit background behind every screen: a calm base with three soft blobs of colour. */
@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val dark = LocalDarkTheme.current
    val base = MaterialTheme.colorScheme.background
    val strength = if (dark) 0.22f else 0.16f
    Box(
        modifier
            .fillMaxSize()
            .background(base)
            .drawBehind {
                val r = max(size.width, size.height) * 0.6f
                fun glow(color: Color, center: Offset) = drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = strength), Color.Transparent), center, r), r, center,
                )
                // Violet light at the top, teal and coral in the lower corners.
                glow(Color(0xFF7C3AED), Offset(size.width * 0.75f, 0f))
                glow(Color(0xFF14B8A6), Offset(0f, size.height * 0.85f))
                glow(Color(0xFFF43F5E), Offset(size.width, size.height * 0.75f))
            },
        content = content,
    )
}

/** Shrinks a little while pressed (like active:scale-95) and springs back. */
@Composable
fun Modifier.pressable(onClick: (() -> Unit)?, label: String? = null, role: Role? = null): Modifier {
    if (onClick == null) return this
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 700f), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), onClickLabel = label, role = role, onClick = onClick)
}

private val CardShape = RoundedCornerShape(24.dp)

/**
 * How much of the bottom a screen's list should leave free for the floating dock, when the list
 * scrolls behind the dock instead of stopping above it. Zero on screens that end above the dock.
 */
val LocalDockInset = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** Dark card colour (#151C2C) and its fine edge (white at 10%). */
val CardDark = Color(0xFF151C2C)
val EdgeDark = Color(0x1AFFFFFF)

/** A frosted glass card: translucent, a thin bright edge and a soft coloured shadow. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = CardShape,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (dark) 0.dp else 10.dp, shape, ambientColor = Color(0x226366F1), spotColor = Color(0x226366F1))
            .clip(shape)
            .background(if (dark) CardDark else Color(0xC7FFFFFF))
            .border(
                BorderStroke(1.dp, if (dark) SolidColor(Color(0x1AFFFFFF)) else Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x66CBD5E1)))),
                shape,
            )
            .pressable(onClick)
            .padding(contentPadding),
    ) {
        // Text on the card follows the theme: bright on the dark card, dark on the light one.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) { content() }
    }
}

/** A vivid card with a gradient and white text, for the few things that should stand out. */
@Composable
fun GradientCard(
    brush: Brush,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    glow: Color = Color(0x556366F1),
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, CardShape, ambientColor = glow, spotColor = glow)
            .clip(CardShape)
            .background(brush)
            .pressable(onClick)
            .padding(contentPadding),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) {
            content()
        }
    }
}

/** A small rounded tag in its own colour: "אישי", "בית", "יומן", "חשוב"... */
@Composable
fun TagBadge(text: String, accent: Accent, modifier: Modifier = Modifier) {
    val c = accent.color()
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = c,
        maxLines = 1,
        modifier = modifier
            .background(c.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(1.dp, c.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** A link shaped as a pill with a small arrow: "לכל המשימות", "לכל ההוצאות". */
@Composable
fun LinkPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.10f))
            .pressable(onClick, role = Role.Button)
            .padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = c)
        // Mirrored in RTL, so it points left: forward in Hebrew.
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = c, modifier = Modifier.size(16.dp))
    }
}

/** A round icon on a tint of its colour, for list rows. */
@Composable
fun IconCircle(icon: ImageVector, accent: Accent, size: Dp = 40.dp) {
    val c = accent.color()
    Box(
        Modifier.size(size).background(Brush.linearGradient(listOf(c.copy(alpha = 0.22f), c.copy(alpha = 0.10f))), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = c, modifier = Modifier.size(size * 0.52f)) }
}

/**
 * A round check: a coloured ring that fills with a pop and a check mark when checked.
 * Exposed to accessibility (and tests) as a checkbox.
 */
@Composable
fun CircleCheck(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondary) {
    val fill by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "checkFill")
    val ring by animateColorAsState(color, tween(200), label = "checkRing")
    Box(
        modifier
            .size(48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(26.dp)
                .background(if (LocalDarkTheme.current) Color(0xFF0B0F19) else Color.White, CircleShape)
                .border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { scaleX = fill; scaleY = fill; alpha = fill.coerceIn(0f, 1f) }
                    .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.75f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** A number card with a gradient: a label, a large amount with even-width digits, a detail and an icon. */
@Composable
fun KpiCard(label: String, value: String, detail: String?, brush: Brush, icon: ImageVector, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    GradientCard(brush, modifier, onClick = onClick, glow = Color(0x33000000), contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.92f), modifier = Modifier.weight(1f))
            Box(Modifier.size(32.dp).background(Color.White.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f), maxLines = 2)
        }
    }
}

/** "חושב…" / "טוען…": three gradient dots that rise in turn, for real waits (such as reading the calendar). */
@Composable
fun ThinkingIndicator(text: String, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "thinking")
    val phase by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "phase")
    Row(modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
            repeat(3) { i ->
                val d = ((phase - i + 3) % 3).let { if (it < 1f) it else 0f }
                val lift = kotlin.math.sin(d * Math.PI).toFloat()
                Box(
                    Modifier.size(9.dp)
                        .graphicsLayer { translationY = -lift * 9f; scaleX = 0.8f + 0.3f * lift; scaleY = 0.8f + 0.3f * lift }
                        .background(Gradients.assistant, CircleShape),
                )
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A round icon filled with a vivid gradient of its colour and a white icon: bold and easy to scan. */
@Composable
fun SolidIconCircle(icon: ImageVector, accent: Accent, size: Dp = 40.dp) {
    val glow = accent.light.copy(alpha = 0.6f)
    Box(
        Modifier.size(size)
            .shadow(8.dp, CircleShape, ambientColor = glow, spotColor = glow)
            .background(Brush.linearGradient(listOf(accent.dark, accent.light)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f)) }
}

/** A filled button with a vivid gradient, bold white text and a soft glow ("+ חדשה"). */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, brush: Brush = Gradients.tab, icon: ImageVector? = null) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .shadow(10.dp, shape, ambientColor = Color(0x996366F1), spotColor = Color(0x996366F1))
            .clip(shape)
            .background(brush)
            .pressable(onClick, role = Role.Button)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

/** A filter pill: a vivid gradient when selected, a faint dark pill with a fine edge otherwise. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, brush: Brush = Gradients.tab) {
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(50)
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = when {
            selected -> Color.White
            dark -> Color(0xFFCBD5E1)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .then(if (selected) Modifier.shadow(8.dp, shape, ambientColor = Color(0x886366F1), spotColor = Color(0x886366F1)) else Modifier)
            .clip(shape)
            .background(if (selected) brush else SolidColor(if (dark) Color(0x0DFFFFFF) else Color(0xB3FFFFFF)))
            .border(1.dp, if (selected) Color.Transparent else if (dark) EdgeDark else Color(0x3364748B), shape)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
