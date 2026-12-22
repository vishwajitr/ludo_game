package com.example.ludo.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Bold rounded display text, the design's headline style. */
fun display(size: Int, color: Color = Color.Unspecified) =
    TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = (size * 1.1f).sp, color = color)

/** Screen background: deep royal blue, lighter towards the top. */
fun Modifier.ludoBackground(): Modifier = drawBehind {
    val c = Ludo.colors
    drawRect(c.ground)
    drawRect(Brush.radialGradient(0f to c.groundGlow, .55f to lerpColor(c.groundGlow, c.ground, .6f), 1f to c.ground,
        center = Offset(size.width / 2, size.height * .18f), radius = size.maxDimension * .75f))
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** A solid edge drawn [depth] below the element, so it looks raised like the design's cards and buttons. */
fun Modifier.lip(shape: Shape, color: Color, depth: Dp = 4.dp): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(top = depth.toPx()) { drawOutline(outline, color) }
}

/** A raised blue card: gradient fill, light border and a dark edge underneath. */
fun Modifier.card(shape: Shape = LudoShapes.medium): Modifier {
    val c = Ludo.colors
    return lip(shape, c.lip).clip(shape).background(Brush.verticalGradient(listOf(c.surface, c.surfaceDeep))).border(2.dp, c.outline, shape)
}

/** Round glossy blue button: back, pause, sound, settings. */
@Composable
fun IconSquare(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, dim: Dp = Dimens.iconButton, label: String? = null) {
    val c = Ludo.colors
    Box(
        modifier.size(dim).lip(CircleShape, c.roundLip).clip(CircleShape)
            .background(Brush.radialGradient(0f to c.roundTop, .72f to c.roundBottom, center = Offset.Unspecified))
            .border(3.dp, c.roundRim, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (label == null) Icon(icon, contentDescription, Modifier.size(dim * .46f), tint = Color.White)
        else Column(horizontalAlignment = Alignment.CenterHorizontally) { // the design's labelled game buttons
            Icon(icon, contentDescription, Modifier.size(dim * .38f), tint = Color.White)
            Text(label, style = display(12, Color.White))
        }
    }
}

/** The design's small dark round button (sound, settings on the game screen). */
@Composable
fun DarkRound(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp).lip(CircleShape, Color(0xFF0B1040), 3.dp).clip(CircleShape)
            .background(Brush.radialGradient(0f to Color(0xFF2C3B96), .72f to Color(0xFF141B58), center = Offset.Unspecified))
            .border(3.dp, Color(0xFF2B3A8C), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, Modifier.size(24.dp), tint = Color.White) }
}

/** The one main action on a screen: glossy yellow with a light rim and an amber edge. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, height: Dp = 62.dp, enabled: Boolean = true) {
    val c = Ludo.colors
    val shape = RoundedCornerShape(height * .32f)
    Row(
        modifier.fillMaxWidth().height(height)
            .lip(shape, c.accentLip, 6.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(c.accentLight, c.accent)))
            .border(3.dp, c.accentRim, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(height * .36f), tint = c.onAccent); Spacer(Modifier.width(10.dp)) }
        Text(text, style = display((height.value * .4f).toInt(), c.onAccent), maxLines = 1)
    }
}

/** Secondary action: a raised blue card. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 54.dp).card().clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = display(18, Ludo.colors.text)) }
}

/** Round back button, the title in a blue pill, and an optional round button on the right. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    val c = Ludo.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconSquare(LudoIcons.Back, "Back", onBack, dim = 52.dp)
            val pill = RoundedCornerShape(50)
            Box(
                Modifier.weight(1f).height(46.dp).lip(pill, c.roundLip).clip(pill)
                    .background(Brush.verticalGradient(listOf(Color(0xFF3D6CF0), Color(0xFF2140B8)))).border(3.dp, c.roundRim, pill),
                contentAlignment = Alignment.Center,
            ) { Text(title, style = display(20, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (trailing != null) trailing() else Spacer(Modifier.width(52.dp))
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
    }
}

/** Heading above a group, centred like the design's "Players" / "Seats". */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth(), style = display(19, Ludo.colors.text), textAlign = TextAlign.Center)
}

/** A titled card that groups related controls. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 6.dp), content = content)
    }
}

/** Whole row toggles; 48dp minimum touch target. */
@Composable
fun SwitchRow(label: String, checked: Boolean, hint: String? = null, icon: ImageVector? = null, iconTint: Color = Color.White, divider: Boolean = false, onChange: (Boolean) -> Unit) {
    val c = Ludo.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .then(if (divider) Modifier.drawBehind { drawRect(Color(0x337888FF), Offset(0f, size.height - 1.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(26.dp), tint = iconTint); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = display(16, c.text))
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Switch(
            checked, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.switchOn, checkedThumbColor = Color.White, checkedBorderColor = c.roundRim,
                uncheckedTrackColor = c.track, uncheckedThumbColor = Color.White, uncheckedBorderColor = c.track,
            ),
        )
    }
}

/**
 * Row of raised buttons; the selected one is yellow (or filled with [accent] when a player color is given).
 */
@Composable
fun <T> Segmented(
    options: List<Pair<String, T>>,
    selected: T,
    modifier: Modifier = Modifier,
    accent: Color = Ludo.colors.accent,
    height: Dp = 46.dp,
    textSize: Int = 15,
    onSelect: (T) -> Unit,
) {
    val c = Ludo.colors
    val tinted = accent != c.accent
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (label, v) ->
            val on = selected == v
            val look = when {
                !on -> Modifier.card(shape)
                tinted -> Modifier.lip(shape, androidx.compose.ui.graphics.lerp(accent, Color.Black, .4f)).clip(shape)
                    .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(accent, Color.White, .25f), accent))).border(2.dp, Color.White.copy(alpha = .7f), shape)
                else -> Modifier.lip(shape, c.accentLip).clip(shape).background(Brush.verticalGradient(listOf(c.accentLight, c.accent))).border(2.dp, c.accentRim, shape)
            }
            Box(
                Modifier.weight(1f).height(height).then(look).selectable(on, role = Role.RadioButton) { onSelect(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = display(textSize, when { !on -> Color.White; !tinted -> c.onAccent; accent.luminance() > .45f -> Color(0xFF141B33); else -> Color.White }),
                )
            }
        }
    }
}

/** Round avatar picture with a colored ring. */
@Composable
fun Avatar(@DrawableRes res: Int, ring: Color, dim: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Image(
        painterResource(res), contentDescription,
        modifier.size(dim).lip(CircleShape, Color.Black.copy(alpha = .35f), 3.dp).clip(CircleShape).border(dim / 16, ring, CircleShape),
        contentScale = ContentScale.Crop,
    )
}

/** Avatar picture for seat [i]: the robot for computer players, otherwise one of the design's kids. */
fun avatarFor(i: Int, bot: Boolean): Int = if (bot) com.example.ludo.R.drawable.av_bot else listOf(
    com.example.ludo.R.drawable.av_you, com.example.ludo.R.drawable.av_girl, com.example.ludo.R.drawable.av_rahul,
    com.example.ludo.R.drawable.av_priya, com.example.ludo.R.drawable.av_amit, com.example.ludo.R.drawable.av_boy,
)[i % 6]
