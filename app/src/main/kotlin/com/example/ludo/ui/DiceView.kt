package com.example.ludo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ludo.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

// art_dice.webp: a ray-traced dice, 6 columns of square cells. Row 0 is the dice at rest showing 1..6;
// the 18 cells after it are one full tumble, 20 degrees apart.
private const val COLUMNS = 6
private const val TUMBLE = 18

@Composable
fun DiceView(value: Int, rolling: Boolean, enabled: Boolean, modifier: Modifier = Modifier, rollMs: Int = 600, dim: Dp = 52.dp, onClick: () -> Unit) {
    val sheet = ImageBitmap.imageResource(R.drawable.art_dice)
    val roll = remember { Animatable(0f) }
    LaunchedEffect(rolling) { roll.snapTo(0f); if (rolling) roll.animateTo(1f, tween(rollMs, easing = LinearOutSlowInEasing)) }
    val label = if (value == 0) "Dice. Tap to roll" else "Dice, rolled $value" + if (enabled) ". Tap to roll" else ""
    Canvas(
        modifier.size(dim) // >= 48dp touch target
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        val w = size.width
        val t = roll.value
        // warm glow on the table, stronger when it can be rolled
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB938).copy(alpha = if (enabled) .6f else .25f), Color.Transparent), center, w * .72f), w * .72f)
        val cell = if (rolling) COLUMNS + (t * 1.5f * TUMBLE).toInt() % TUMBLE else value.coerceIn(1, 6) - 1
        val lift = if (rolling) abs(cos(t * 2.5f * PI.toFloat())) * (1 - t) * w * .3f else 0f // two bounces, dying down
        val px = sheet.width / COLUMNS
        val out = (w * 1.3f).toInt() // the picture has room around the cube for its shadow
        drawImage(
            sheet, IntOffset(cell % COLUMNS * px, cell / COLUMNS * px), IntSize(px, px),
            IntOffset(((w - out) / 2).toInt(), ((w - out) / 2 - lift).toInt()), IntSize(out, out), filterQuality = FilterQuality.Medium,
        )
    }
}
