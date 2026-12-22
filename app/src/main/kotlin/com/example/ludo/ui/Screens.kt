package com.example.ludo.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ludo.engine.Color
import androidx.compose.ui.graphics.Color as UiColor
import androidx.compose.ui.res.painterResource
import com.example.ludo.R
import ludo.engine.Seat
import kotlin.math.sin
import kotlin.random.Random

/** The four-colored app mark: a tilted board quartered into the player colors. */
@Composable
fun LogoMark(modifier: Modifier = Modifier, dim: androidx.compose.ui.unit.Dp = 132.dp) {
    val r = dim * .26f
    val inner = dim * .18f
    val small = dim * .08f
    Box(
        modifier.size(dim).graphicsLayer { rotationZ = -6f }.shadow(18.dp, RoundedCornerShape(r)).clip(RoundedCornerShape(r))
            .background(Ludo.colors.boardCell).padding(dim * .06f)
            .semantics { contentDescription = "Ludo" },
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(dim * .045f)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dim * .045f)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.BLUE.ui, RoundedCornerShape(inner, small, small, small)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(dim * .17f).shadow(3.dp, CircleShape).background(Ludo.colors.boardCell, CircleShape))
                }
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.RED.ui, RoundedCornerShape(small, inner, small, small)))
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dim * .045f)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.YELLOW.ui, RoundedCornerShape(small, small, small, inner)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.GREEN.ui, RoundedCornerShape(small, small, inner, small)))
            }
        }
    }
}

@Composable
fun HomeScreen(canContinue: Boolean, onContinue: () -> Unit, onNew: () -> Unit, onSix: () -> Unit, onSnakes: () -> Unit, onHowTo: () -> Unit, onLeaderboard: () -> Unit, onSettings: () -> Unit) {
    val c = Ludo.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(LudoIcons.Crown, null, Modifier.size(18.dp), tint = c.accent)
            Spacer(Modifier.width(6.dp))
            Text("VIHAGAMES", Modifier.weight(1f), style = display(14, c.text))
            IconSquare(LudoIcons.Settings, "Settings", onSettings)
        }
        androidx.compose.foundation.Image(
            painterResource(R.drawable.art_logo_home), "Ludo Classic, board game",
            Modifier.widthIn(max = 320.dp).fillMaxWidth(.82f).aspectRatio(600f / 423f),
        )
        androidx.compose.foundation.Image(painterResource(R.drawable.art_home_board), null, Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(560f / 269f))
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Play", onNew, Modifier.widthIn(max = 290.dp), icon = LudoIcons.Play, height = 72.dp)
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeCard("Snakes &\nLadders", UiColor(0xFFA65CF0), UiColor(0xFF6A2BC4), UiColor(0xFFC99BFF), onSnakes, Modifier.weight(1f)) {
                androidx.compose.foundation.Image(painterResource(R.drawable.art_ic_snake), null, Modifier.size(56.dp, 62.dp).clip(RoundedCornerShape(12.dp)))
            }
            if (canContinue) HomeCard("Continue\nGame", UiColor(0xFF3D7BFF), UiColor(0xFF1F45C4), UiColor(0xFF8FB0FF), onContinue, Modifier.weight(1f)) {
                androidx.compose.foundation.Image(painterResource(R.drawable.art_ic_continue), null, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
            } else HomeCard("How to\nPlay", UiColor(0xFF3D7BFF), UiColor(0xFF1F45C4), UiColor(0xFF8FB0FF), onHowTo, Modifier.weight(1f)) {
                Box(Modifier.size(56.dp).background(UiColor(0xFF1A3AA8), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(LudoIcons.Book, null, Modifier.size(30.dp), tint = c.accentLight)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HomeCard("Ludo for 6", UiColor(0xFFFF9A3D), UiColor(0xFFE0560A), UiColor(0xFFFFC58A), onSix, Modifier.fillMaxWidth(), height = 64.dp, sub = "5–6 players") { SixMark() }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.width(240.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(UiColor(0x8C0A0C32))
                    .clickable(role = Role.Button, onClick = onLeaderboard).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(LudoIcons.Trophy, null, Modifier.size(22.dp), tint = c.accent)
                Text("Local Leaderboard", Modifier.weight(1f), style = display(16, c.text))
                Icon(LudoIcons.Chevron, null, Modifier.size(18.dp), tint = c.text)
            }
            if (canContinue) IconSquare(LudoIcons.Book, "How to play", onHowTo)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LudoIcons.Crown, null, Modifier.size(16.dp), tint = c.accent)
            Spacer(Modifier.width(6.dp))
            Text("VIHAGAMES", style = display(13, c.textMuted))
        }
    }
}

/** A colored menu card from the design: picture, two-line label and a small yellow arrow badge. */
@Composable
private fun HomeCard(
    label: String, top: UiColor, bottom: UiColor, rim: UiColor, onClick: () -> Unit, modifier: Modifier,
    height: androidx.compose.ui.unit.Dp = 80.dp, sub: String? = null, picture: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier.height(height).lip(shape, androidx.compose.ui.graphics.lerp(bottom, UiColor.Black, .45f), 5.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom))).border(2.dp, rim, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            picture()
            Text(label, style = display(17, UiColor.White))
            if (sub != null) Text(sub, style = display(13, UiColor.White.copy(alpha = .85f)))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(bottom = 8.dp).size(22.dp).lip(CircleShape, Ludo.colors.accentLip, 2.dp)
                .background(Ludo.colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(LudoIcons.Chevron, null, Modifier.size(14.dp), tint = Ludo.colors.onAccent) }
    }
}

/** Six player colors around a hexagon: the "Ludo for 6" picture. */
@Composable
private fun SixMark() {
    Canvas(Modifier.size(44.dp)) {
        val r = size.minDimension / 2
        val ctr = Offset(r, r)
        val hexPath = androidx.compose.ui.graphics.Path().apply {
            for (k in 0 until 6) {
                val a = Math.toRadians(-90.0 + 60 * k)
                val p = Offset(ctr.x + r * .92f * kotlin.math.cos(a).toFloat(), ctr.y + r * .92f * kotlin.math.sin(a).toFloat())
                if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(hexPath, androidx.compose.ui.graphics.Color(0xFF1C2C88))
        drawPath(hexPath, Ludo.colors.accentLight, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        Color.entries.forEachIndexed { k, col ->
            val a = Math.toRadians(-60.0 + 60 * k)
            val p = Offset(ctr.x + r * .58f * kotlin.math.cos(a).toFloat(), ctr.y + r * .58f * kotlin.math.sin(a).toFloat())
            drawCircle(androidx.compose.ui.graphics.Color.White, r * .27f, p)
            drawCircle(col.ui, r * .21f, p)
        }
    }
}

@Composable
fun HowToPlayScreen(onBack: () -> Unit) {
    val rules = listOf(
        "Goal" to "Move all four of your tokens around the board and into the home triangle. The game goes on until only one player is left, and everyone is ranked by finishing order.",
        "Leaving the yard" to "A token leaves the yard only on a 6 and lands on your start square.",
        "Extra rolls" to "You roll again after a 6, after a capture, and when a token reaches home. Three 6s in a row lose your turn.",
        "Capturing" to "Landing on an opponent's token sends it back to its yard, unless it stands on a safe square (the four start squares and the four stars).",
        "Getting home" to "After a full lap your token turns into its home column. You need the exact roll to reach home.",
        "No moves" to "If no move is possible the turn passes automatically.",
        "House rules" to "Blockades, must-capture-to-enter-home, start with one token out, and 1-or-6-to-leave can be switched on in Settings or when you start a game.",
    )
    val c = Ludo.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("How to play", onBack)
        Spacer(Modifier.height(4.dp))
        rules.forEachIndexed { i, (h, t) ->
            Row(Modifier.fillMaxWidth().card().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val color = Color.entries[(i + 3) % 4] // cycle Blue, Red, Green, Yellow
                Box(Modifier.size(32.dp).background(color.ui, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = color.on)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(h, style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(t, style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                }
            }
        }
        Text(
            "Tap the dice to roll, then tap a glowing token to move it.",
            Modifier.fillMaxWidth().background(c.accent.copy(alpha = .12f), LudoShapes.medium).border(1.dp, c.accent.copy(alpha = .4f), LudoShapes.medium).padding(16.dp),
            style = MaterialTheme.typography.bodyMedium, color = c.text,
        )
    }
}

@Composable
fun ResultsScreen(ranking: List<Pair<Seat, Color>>, onAgain: () -> Unit, onLeaderboard: () -> Unit, onHome: () -> Unit) {
    val c = Ludo.colors
    val white = androidx.compose.ui.graphics.Color.White
    Box(Modifier.fillMaxSize()) {
        Confetti(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // gold medal with a crown, in a soft glow
            Box(Modifier.size(120.dp).background(Brush.radialGradient(listOf(c.accent.copy(alpha = .35f), c.accent.copy(alpha = 0f))), CircleShape), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(84.dp).lip(CircleShape, androidx.compose.ui.graphics.Color(0xFF6B4A08), 6.dp)
                        .background(Brush.radialGradient(0f to androidx.compose.ui.graphics.Color(0xFFFFF3C0), .55f to androidx.compose.ui.graphics.Color(0xFFF2B630), 1f to androidx.compose.ui.graphics.Color(0xFFA8760C)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(LudoIcons.Crown, "Winner", Modifier.size(44.dp), tint = white) }
            }
            ranking.firstOrNull()?.let { (winner, _) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${winner.name} wins!", style = display(34, c.text), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text("All four tokens home", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                }
            }
            // podium steps in each finisher's colour: 2nd, 1st, 3rd
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                for (i in listOf(1, 0, 2)) {
                    val (seat, color) = ranking.getOrNull(i) ?: continue
                    Column(
                        Modifier.weight(1f).height(listOf(170, 120, 90)[i].dp).lip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp, 14.dp, 4.dp, 4.dp), androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f), 8.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp, 14.dp, 4.dp, 4.dp))
                            .background(Brush.verticalGradient(listOf(color.light, color.dark))).padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("${i + 1}", style = display(listOf(28, 22, 20)[i], white))
                        Text(if (seat.bot != null) "Bot · ${color.label}" else seat.name, style = MaterialTheme.typography.labelMedium, color = white, maxLines = 1)
                    }
                }
            }
            ranking.drop(3).forEachIndexed { k, (seat, color) ->
                Row(
                    Modifier.fillMaxWidth().clip(LudoShapes.medium).background(androidx.compose.ui.graphics.Color(0xFF151D42)).border(1.dp, androidx.compose.ui.graphics.Color(0xFF26326A), LudoShapes.medium)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("${k + 4}", style = display(15, c.textMuted))
                    Text(if (seat.bot != null) "Bot · ${color.label}" else seat.name, style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
            }
            Spacer(Modifier.weight(1f))
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            Box(
                Modifier.fillMaxWidth().height(52.dp).lip(shape, androidx.compose.ui.graphics.Color(0xFF0F5A35), 5.dp).clip(shape)
                    .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF45D08B), androidx.compose.ui.graphics.Color(0xFF1E9459))))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAgain),
                contentAlignment = Alignment.Center,
            ) { Text("Play again", style = display(17, white)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((label, go) in listOf("Leaderboard" to onLeaderboard, "Home" to onHome)) Box(
                    Modifier.weight(1f).height(52.dp).lip(shape, androidx.compose.ui.graphics.Color(0xFF0A0F26), 4.dp).clip(shape)
                        .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF22306A), androidx.compose.ui.graphics.Color(0xFF17204A))))
                        .border(1.dp, androidx.compose.ui.graphics.Color(0xFF2C3A72), shape)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = go),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = display(17, c.text)) }
            }
        }
    }
}

private class Piece(val x: Float, val phase: Float, val speed: Float, val color: androidx.compose.ui.graphics.Color, val rot: Float, val round: Boolean)

@Composable
private fun Confetti(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "t")
    val pieces = remember {
        val colors = Color.entries.map { it.ui } + androidx.compose.ui.graphics.Color.White
        List(60) { Piece(Random.nextFloat(), Random.nextFloat(), 1f + Random.nextInt(2), colors.random(), Random.nextFloat() * 360, Random.nextInt(4) == 0) }
    }
    Canvas(modifier) {
        val s = density
        pieces.forEach { p ->
            val y = ((p.phase + t * p.speed) % 1f) * size.height
            val x = p.x * size.width + sin((t * p.speed * 6.28f * 2) + p.phase * 6) * 12 * s
            if (p.round) drawCircle(p.color.copy(alpha = .85f), 3.5f * s, Offset(x, y))
            else rotate(p.rot + t * 360 * p.speed, Offset(x, y)) { drawRect(p.color.copy(alpha = .85f), Offset(x, y), Size(4f * s, 8f * s)) }
        }
    }
}
