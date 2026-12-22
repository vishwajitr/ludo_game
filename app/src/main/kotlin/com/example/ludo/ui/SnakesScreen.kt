package com.example.ludo.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ludo.Sfx
import com.example.ludo.SoundFx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ludo.engine.Difficulty
import ludo.engine.GameRecord
import ludo.engine.RecordPlayer
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import ludo.engine.Color as PlayerColor

/** Snakes & Ladders rules on a 1..100 board; position 0 is off the board, before square 1. */
object SnakesRules {
    /** Ladders go up, snakes go down. No target is itself a start, so one jump is all there is. */
    val jumps = mapOf(
        3 to 22, 8 to 30, 20 to 41, 28 to 55, 46 to 66, 58 to 77, 71 to 92,
        16 to 6, 37 to 18, 49 to 11, 63 to 44, 74 to 53, 88 to 67, 95 to 56, 99 to 78,
    )

    /** Square reached by walking [roll] steps; overshooting 100 means you stay put (exact roll to finish). */
    fun walk(pos: Int, roll: Int) = if (pos + roll > 100) pos else pos + roll
    fun jump(sq: Int) = jumps[sq] ?: sq

    /** (row from top, column) of square 1..100; rows snake back and forth from the bottom-left. */
    fun cell(sq: Int): Pair<Int, Int> {
        val i = sq - 1
        val r = i / 10
        return (9 - r) to (if (r % 2 == 0) i % 10 else 9 - i % 10)
    }

    /** Seat indexes in finishing order: the winner, then everyone else by how far they got. */
    fun ranking(pos: List<Int>, winner: Int) = listOf(winner) + pos.indices.filter { it != winner }.sortedByDescending { pos[it] }
}

/** Setup choices; kept by the app so they survive a visit to the leaderboard. */
data class SnakesConfig(val count: Int = 2, val vsBot: Boolean = true, val names: List<String> = List(4) { "" }) {
    fun isBot(i: Int) = vsBot && i > 0
    fun name(i: Int) = if (isBot(i)) (if (count > 2) "Computer $i" else "Computer") else names[i].trim().ifEmpty { "Player ${i + 1}" }
}

private val COLORS = listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.YELLOW)

@Composable
fun SnakesScreen(
    cfg: SnakesConfig, onCfg: ((SnakesConfig) -> SnakesConfig) -> Unit,
    fx: SoundFx?, haptics: Boolean, onRecord: (GameRecord) -> Unit, onLeaderboard: () -> Unit, onHome: () -> Unit,
) {
    var game by rememberSaveable { mutableIntStateOf(0) } // 0 = setup; bumping it starts a fresh game
    if (game == 0) SnakesSetup(cfg, onCfg, { game = 1 }, onLeaderboard, onHome)
    else key(game) { SnakesGame(cfg, fx, haptics, onRecord, onAgain = { game++ }, onLeaderboard, onHome) }
}

@Composable
private fun SnakesSetup(cfg: SnakesConfig, onCfg: ((SnakesConfig) -> SnakesConfig) -> Unit, onStart: () -> Unit, onLeaderboard: () -> Unit, onBack: () -> Unit) {
    val pal = Ludo.colors
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenHeader("Snakes & Ladders", onBack, "Race from 1 to 100") {
                IconSquare(LudoIcons.Trophy, "Snakes & Ladders leaderboard", onLeaderboard, dim = 52.dp)
            }
            // a posed moment of play: tokens mid-race, the first player's token lit
            SnakesBoard(listOf(34, 57, 12, 81).take(cfg.count), active = 0, Modifier.fillMaxWidth(.8f).align(Alignment.CenterHorizontally))
            Text(
                "Ladders lift you, snakes drop you. A 6 rolls again. Land exactly on 100 to win.",
                Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = pal.textMuted, textAlign = TextAlign.Center,
            )
            Section("Players") {
                Segmented(listOf("2 Players" to 2, "3 Players" to 3, "4 Players" to 4), cfg.count, Modifier.padding(vertical = 8.dp), height = 52.dp) { n -> onCfg { it.copy(count = n) } }
                SwitchRow("Play against the computer", cfg.vsBot, "Everyone but the first player is a bot") { v -> onCfg { it.copy(vsBot = v) } }
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(cfg.count) { i ->
                        val c = COLORS[i]
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Avatar(avatarFor(i, cfg.isBot(i)), c.ui, 48.dp, contentDescription = "${c.label} player")
                            if (cfg.isBot(i)) Text(cfg.name(i), Modifier.weight(1f).heightIn(min = 56.dp).wrapContentHeight(), style = display(17, pal.text))
                            else OutlinedTextField(
                                cfg.names[i], { v -> onCfg { it.copy(names = it.names.toMutableList().also { l -> l[i] = v.take(12) }) } }, Modifier.weight(1f),
                                singleLine = true, label = { Text("Player ${i + 1}") },
                                textStyle = MaterialTheme.typography.titleMedium, shape = LudoShapes.small,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = c.ui, unfocusedBorderColor = pal.outline,
                                    focusedLabelColor = c.ui, unfocusedLabelColor = pal.textMuted, cursorColor = c.ui,
                                    focusedTextColor = pal.text, unfocusedTextColor = pal.text,
                                ),
                            )
                        }
                    }
                }
            }
        }
        PrimaryButton("Start Game", onStart, Modifier.padding(horizontal = 40.dp, vertical = 14.dp), icon = LudoIcons.Play)
    }
}

@Composable
private fun SnakesGame(
    cfg: SnakesConfig, fx: SoundFx?, haptics: Boolean, onRecord: (GameRecord) -> Unit,
    onAgain: () -> Unit, onLeaderboard: () -> Unit, onHome: () -> Unit,
) {
    val count = cfg.count
    var pos by rememberSaveable { mutableStateOf(List(count) { 0 }) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    var dice by rememberSaveable { mutableIntStateOf(0) }
    var winner by rememberSaveable { mutableIntStateOf(-1) }
    var message by rememberSaveable { mutableStateOf("") }
    var rolling by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val names = List(count, cfg::name)
    fun set(p: Int, sq: Int) { pos = pos.toMutableList().also { it[p] = sq } }

    fun play() {
        if (busy || winner >= 0) return
        busy = true
        scope.launch {
            try {
                val p = turn
                val color = COLORS[p]
                message = ""
                fx?.play(Sfx.ROLL, color); rolling = true; delay(600)
                val r = Random.nextInt(1, 7)
                dice = r; rolling = false
                val to = SnakesRules.walk(pos[p], r)
                if (to == pos[p]) message = "${names[p]} needs exactly ${100 - pos[p]}"
                for (s in pos[p] + 1..to) { delay(170); set(p, s); fx?.play(Sfx.STEP, color) }
                val j = SnakesRules.jump(to)
                if (j != to) {
                    delay(250)
                    message = if (j > to) "Ladder! ${names[p]} climbs to $j" else "Snake! ${names[p]} slides to $j"
                    fx?.play(if (j > to) Sfx.HOME else Sfx.CAPTURE, color)
                    if (haptics && j < to) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    set(p, j); delay(450)
                }
                when {
                    j == 100 -> {
                        winner = p; fx?.play(Sfx.WIN, color)
                        val order = SnakesRules.ranking(pos, p)
                        onRecord(GameRecord(System.currentTimeMillis(), order.mapIndexed { rank, i ->
                            // ponytail: bots have no skill levels here; MEDIUM just marks "bot" in the shared record format
                            RecordPlayer(names[i], if (cfg.isBot(i)) Difficulty.MEDIUM else null, rank + 1)
                        }))
                    }
                    r == 6 -> message = message.ifEmpty { "Rolled a 6, roll again" }
                    else -> turn = (p + 1) % count
                }
            } finally { busy = false }
        }
    }
    LaunchedEffect(turn, busy, winner) { if (!busy && winner < 0 && cfg.isBot(turn)) { delay(700); play() } }

    val c = Ludo.colors
    val color = COLORS[if (winner >= 0) winner else turn]
    val canRoll = !busy && winner < 0 && !cfg.isBot(turn)
    fun roll() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress); play() }
    val status = when {
        winner >= 0 -> "${names[winner]} wins!"
        message.isNotEmpty() -> message
        cfg.isBot(turn) -> "${names[turn]} is rolling…"
        else -> "${names[turn]}'s turn"
    }
    // plaques in the design's style: 2 players in one row; 3-4 split above and below the board
    val plaque = @Composable { i: Int, m: Modifier ->
        Plaque(i, ludo.engine.Seat(names[i], if (cfg.isBot(i)) Difficulty.MEDIUM else null), COLORS[i], 0,
            active = i == (if (winner >= 0) winner else turn), modifier = m, square = pos[i])
    }
    BoxWithConstraints(Modifier.fillMaxSize().tableBackground()) {
        RoomBackdrop(250.dp)
        val tall = maxHeight > 700.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (tall) 10.dp else 6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.clip(CircleShape).background(Color(0xB30A0C32)).border(2.dp, color.ui, CircleShape).padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(10.dp).background(color.ui, CircleShape))
                    Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = display(16, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (tall) Text("Snakes & Ladders", style = display(26, c.accentLight).copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF5A2E00), Offset(0f, 4f), 2f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pos.indices.take(2).forEach { plaque(it, Modifier.weight(1f)) }
                }
                // shrinks on short screens so the controls stay visible (no fillMaxWidth: it would stop the board shrinking)
                SnakesBoard(pos, if (winner >= 0) -1 else turn, Modifier.weight(1f, fill = false))
                if (count > 2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pos.indices.drop(2).forEach { plaque(it, Modifier.weight(1f)) }
                    if (count == 3) Spacer(Modifier.weight(1f))
                }
            }
            if (winner >= 0) Column(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF8C522A), Color(0xFF6A3A18)))).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(LudoIcons.Trophy, null, Modifier.size(32.dp), tint = c.accent)
                    Text("${names[winner]} reached 100", style = display(18, c.text))
                }
                PrimaryButton("Play again", onAgain, height = 58.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("Leaderboard", onLeaderboard, Modifier.weight(1f))
                    SecondaryButton("Home", onHome, Modifier.weight(1f))
                }
            } else ControlBar(Modifier, onHome, if (canRoll) "Roll Dice" else "Wait…", canRoll, ::roll, {
                DiceView(dice, rolling, enabled = canRoll, dim = 56.dp) { roll() }
            }) { IconSquare(LudoIcons.Trophy, "Snakes & Ladders leaderboard", onLeaderboard, dim = 64.dp, label = "Ranks") }
        }
    }
}

private val SNAKE_COLORS = listOf(Color(0xFF2EB872), Color(0xFFE5484D), Color(0xFF8E5CE6), Color(0xFFF08C2E))
private val WOOD = Color(0xFFB7793F)
private val WOOD_LIGHT = Color(0xFFE2A86A)
private val SHADOW = Color.Black.copy(alpha = .2f)
// the row band colours, bottom row first, so the climb reads as stripes
private val ROW_HUES = listOf(PlayerColor.RED, PlayerColor.YELLOW, PlayerColor.GREEN, PlayerColor.BLUE)

private fun Offset.unit() = this / getDistance()
private fun center(sq: Int) = SnakesRules.cell(sq).let { (r, col) -> Offset(col + .5f, r + .5f) } // in cell units

/** The framed board: static art in a cached layer, tokens animating above it; [active] token pulses (-1 for none). */
@Composable
private fun SnakesBoard(pos: List<Int>, active: Int, modifier: Modifier) {
    val c = Ludo.colors
    Box(
        modifier.aspectRatio(1f)
            .shadow(20.dp, RoundedCornerShape(20.dp))
            .background(lerp(c.boardFrameBottom, Color.Black, .45f), RoundedCornerShape(20.dp)) // the board's side edge
            .padding(bottom = 6.dp)
            .background(Brush.verticalGradient(listOf(lerp(c.boardFrameTop, Color.White, .12f), c.boardFrameBottom)), RoundedCornerShape(20.dp))
            .padding(7.dp)
            .semantics { contentDescription = "Snakes and ladders board" },
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp))) {
            BoardArt(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)) // kept as one picture
            Tokens(pos, active, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun BoardArt(modifier: Modifier) {
    val c = Ludo.colors
    val measurer = rememberTextMeasurer()
    val numStyle = MaterialTheme.typography.labelSmall.copy(color = c.dicePip.copy(alpha = .55f), fontSize = 9.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    val goalStyle = numStyle.copy(color = c.onAccent, fontSize = 11.sp)
    Canvas(modifier) {
        val cs = size.width / 10
        for (sq in 1..100) {
            val (r, col) = SnakesRules.cell(sq)
            val hue = ROW_HUES[(9 - r) % 4].ui
            val fill = when {
                sq == 100 -> c.accent
                (r + col) % 2 == 0 -> lerp(c.boardCell, hue, .08f)
                else -> lerp(c.boardCell, hue, .3f)
            }
            drawRect(fill, Offset(col * cs, r * cs), Size(cs, cs))
            drawText(measurer, "$sq", Offset(col * cs + cs * .07f, r * cs + cs * .03f), if (sq == 100) goalStyle else numStyle)
        }
        val ladders = SnakesRules.jumps.filter { it.value > it.key }
        val snakes = SnakesRules.jumps.filter { it.value < it.key }
        ladders.forEach { (from, to) -> ladder(center(from) * cs, center(to) * cs, cs) }
        snakes.entries.forEachIndexed { k, (from, to) -> snake(center(from) * cs, center(to) * cs, cs, SNAKE_COLORS[k % SNAKE_COLORS.size]) }
    }
}

private fun DrawScope.ladder(a: Offset, b: Offset, cs: Float) {
    val d = b - a
    val w = Offset(-d.y, d.x).unit() * (cs * .2f)
    val sh = Offset(cs * .05f, cs * .07f)
    val rungs = (d.getDistance() / (cs * .42f)).toInt()
    val rungAt = (1 until rungs).map { a + d * (it / rungs.toFloat()) }
    // flat shadow first, then rungs under the rails, then a light edge on each rail
    rungAt.forEach { drawLine(SHADOW, it + w + sh, it - w + sh, cs * .06f, StrokeCap.Round) }
    for (s in listOf(w, -w)) drawLine(SHADOW, a + s + sh, b + s + sh, cs * .09f, StrokeCap.Round)
    rungAt.forEach { drawLine(WOOD, it + w, it - w, cs * .06f, StrokeCap.Round) }
    for (s in listOf(w, -w)) {
        drawLine(WOOD, a + s, b + s, cs * .09f, StrokeCap.Round)
        drawLine(WOOD_LIGHT, a + s, b + s, cs * .03f, StrokeCap.Round)
    }
}

/** A wiggling snake, head at [a], tapering to its tail at [b], banded like a real one. */
private fun DrawScope.snake(a: Offset, b: Offset, cs: Float, col: Color) {
    val d = b - a
    val n = Offset(-d.y, d.x).unit()
    val dark = lerp(col, Color.Black, .3f)
    val light = lerp(col, Color.White, .4f)
    val sh = Offset(cs * .05f, cs * .07f)
    val steps = 48
    fun body(t: Float) = a + d * t + n * (sin(t * PI.toFloat() * 3) * cs * .3f * (1 - t * .5f))
    fun width(t: Float) = cs * (.24f - .18f * t)
    for (k in 0 until steps) { val t = k / steps.toFloat(); drawLine(SHADOW, body(t) + sh, body(t + 1f / steps) + sh, width(t), StrokeCap.Round) }
    for (k in 0 until steps) { val t = k / steps.toFloat(); drawLine(if ((k / 4) % 2 == 0) col else dark, body(t), body(t + 1f / steps), width(t), StrokeCap.Round) }
    for (k in 0 until steps) { val t = k / steps.toFloat(); drawLine(light.copy(alpha = .55f), body(t), body(t + 1f / steps), width(t) * .25f, StrokeCap.Round) }
    // head faces away from the body, with a forked tongue and eyes on top
    val f = (a - body(.05f)).unit()
    val side = Offset(-f.y, f.x)
    val head = a + f * (cs * .04f)
    val tip = head + f * (cs * .36f)
    drawLine(Color(0xFFD7263D), head + f * (cs * .18f), tip, cs * .03f, StrokeCap.Round)
    drawLine(Color(0xFFD7263D), tip, tip + (f + side * .7f).unit() * (cs * .07f), cs * .03f, StrokeCap.Round)
    drawLine(Color(0xFFD7263D), tip, tip + (f - side * .7f).unit() * (cs * .07f), cs * .03f, StrokeCap.Round)
    drawCircle(SHADOW, cs * .21f, head + sh)
    drawCircle(col, cs * .21f, head)
    drawCircle(light.copy(alpha = .5f), cs * .08f, head - f * (cs * .06f))
    for (s in listOf(side, -side)) {
        drawCircle(Color.White, cs * .065f, head + f * (cs * .06f) + s * (cs * .1f))
        drawCircle(Color(0xFF141B33), cs * .032f, head + f * (cs * .08f) + s * (cs * .1f))
    }
}

@Composable
private fun Tokens(pos: List<Int>, active: Int, modifier: Modifier) {
    // tokens glide between squares; off-board tokens wait just left of square 1, outside the clip
    val at = pos.mapIndexed { i, sq ->
        key(i) { animateOffsetAsState(if (sq == 0) Offset(-.5f, 9.5f) else center(sq), tween(300, easing = FastOutSlowInEasing), label = "token").value }
    }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(1100)), label = "p")
    val spread = listOf(Offset(-1f, -1f), Offset(1f, -1f), Offset(-1f, 1f), Offset(1f, 1f))
    Canvas(modifier) {
        val cs = size.width / 10
        // the active token is drawn last so it sits on top of anyone sharing its square
        (at.indices.filter { it != active } + listOfNotNull(active.takeIf { it in at.indices })).forEach { i ->
            val color = COLORS[i]
            val p = at[i] * cs + spread[i] * (cs * .15f)
            if (i == active) drawCircle(color.ui.copy(alpha = (1 - pulse) * .7f), cs * (.24f + .2f * pulse), p, style = Stroke(cs * .05f))
            drawCircle(Color.Black.copy(alpha = .28f), cs * .22f, p + Offset(cs * .03f, cs * .05f))
            drawCircle(color.dark, cs * .22f, p)
            drawCircle(Brush.radialGradient(listOf(color.light, color.ui), p - Offset(cs * .06f, cs * .06f), cs * .2f), cs * .17f, p)
            drawCircle(Color.White.copy(alpha = .7f), cs * .05f, p - Offset(cs * .06f, cs * .06f))
        }
    }
}
