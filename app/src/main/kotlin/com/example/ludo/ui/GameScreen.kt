package com.example.ludo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ludo.Sfx
import com.example.ludo.SoundFx
import com.example.ludo.game.GameViewModel
import kotlinx.coroutines.delay
import ludo.engine.*

@Composable
fun GameScreen(
    vm: GameViewModel,
    haptics: Boolean,
    onQuit: () -> Unit,
    onRestart: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    fx: SoundFx? = null,
    colorblind: Boolean = false,
    sound: Boolean = true,
    music: Boolean = true,
    onSoundChange: (Boolean) -> Unit = {},
    onMusicChange: (Boolean) -> Unit = {},
) {
    var showPause by rememberSaveable { mutableStateOf(false) }
    fun pause(p: Boolean) { showPause = p; vm.setPaused(p) }
    BackHandler { pause(true) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    fun colorOf(player: Int) = vm.state.value.game.players[player].color

    LaunchedEffect(ui.game.phase) { if (ui.game.phase == Phase.GAME_OVER) { delay(1200); onFinished() } }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is GameEvent.Captured -> { fx?.play(Sfx.CAPTURE, colorOf(e.by)); if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                is GameEvent.ReachedHome -> fx?.play(Sfx.HOME, colorOf(e.player))
                is GameEvent.GameOver -> fx?.play(Sfx.WIN)
                else -> {}
            }
        }
    }
    LaunchedEffect(vm) { vm.hops.collect { fx?.play(Sfx.STEP, colorOf(it)) } }
    LaunchedEffect(ui.rolling) { if (ui.rolling) fx?.play(Sfx.ROLL, colorOf(ui.game.current)) }

    if (showPause) AlertDialog(
        onDismissRequest = { pause(false) },
        containerColor = Ludo.colors.raised,
        shape = LudoShapes.large,
        title = { Text("Paused", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                Text("Progress is saved after every move.", color = Ludo.colors.textMuted)
                SwitchRow("Sound effects", sound, onChange = onSoundChange)
                SwitchRow("Music", music, onChange = onMusicChange)
            }
        },
        confirmButton = { TextButton({ pause(false) }, Modifier.heightIn(min = 48.dp)) { Text("Resume") } },
        dismissButton = {
            Row {
                TextButton({ showPause = false; onRestart() }, Modifier.heightIn(min = 48.dp)) { Text("Restart") }
                TextButton({ showPause = false; onQuit() }, Modifier.heightIn(min = 48.dp)) { Text("Quit") }
            }
        },
    )

    val g = ui.game
    val color = g.players[g.current].color
    val seat = vm.seats[g.current]
    // board shows `shown` positions, which lag the engine state while a move animates
    val board = g.copy(players = g.players.mapIndexed { i, p -> p.copy(tokens = ui.shown[i]) })
    val c = Ludo.colors
    val humanTurn = seat.bot == null && g.phase != Phase.GAME_OVER
    val six = g.board == Board.HEX

    val canRoll = !ui.busy && g.phase == Phase.ROLLING && seat.bot == null
    fun roll() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.onRoll() }
    val dice = @Composable { dim: androidx.compose.ui.unit.Dp ->
        DiceView(value = ui.diceValue, rolling = ui.rolling, tint = color.ui, rollMs = vm.rollMs, dim = dim, enabled = canRoll) { roll() }
    }
    val plaque = @Composable { i: Int, m: Modifier ->
        Plaque(
            index = i, seat = vm.seats[i], color = g.players[i].color, home = ui.shown[i].count { it == g.board.home },
            active = i == g.current && g.phase != Phase.GAME_OVER, modifier = m, compact = six,
        )
    }
    /** The plaque for whoever sits in board corner [corner] (0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left). */
    val corner = @Composable { k: Int, m: Modifier ->
        val i = g.players.indexOfFirst { BoardGeometry.seat(it.color) == k }
        if (i < 0) Spacer(m) else plaque(i, m)
    }
    /** Plaques in the order the yards sit along the board's top or bottom edge; the 4-player bottom row holds the dice, as in the design. */
    val plaqueRow = @Composable { top: Boolean ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (six) for (i in if (top) listOf(4, 5, 0) else listOf(3, 2, 1)) plaque(i, Modifier.weight(1f))
            else if (top) { corner(0, Modifier.weight(1f)); Spacer(Modifier.weight(1f)); corner(1, Modifier.weight(1f)) }
            else { corner(3, Modifier.weight(1f)); Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { dice(72.dp) }; corner(2, Modifier.weight(1f)) }
        }
    }
    val status = ui.message ?: when {
        g.phase == Phase.GAME_OVER -> "Game over: " + g.winners.joinToString(" > ") { vm.seats[it].name }
        !humanTurn -> "${seat.name} is playing…"
        g.phase == Phase.CHOOSING_MOVE -> "${seat.name}: tap a glowing token"
        else -> "${seat.name}'s turn"
    }
    val turnPill = @Composable {
        Row(
            Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xB30A0C32)).border(2.dp, color.ui, CircleShape)
                .padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(10.dp).background(color.ui, CircleShape))
            Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, // TalkBack announces turn changes
                style = display(16, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val rollLabel = when {
        canRoll -> "Roll Dice"
        humanTurn && g.phase == Phase.CHOOSING_MOVE -> "Move a token"
        else -> "Wait…"
    }
    val bottomBar = @Composable { m: Modifier ->
        ControlBar(m, { pause(true) }, rollLabel, canRoll, ::roll, if (six) ({ dice(56.dp) }) else null) {
            IconSquare(if (sound) LudoIcons.SoundOn else LudoIcons.SoundOff, if (sound) "Mute sound" else "Unmute sound", { onSoundChange(!sound) }, dim = 58.dp)
        }
    }
    val boardView = @Composable { m: Modifier ->
        BoardCanvas(board, m, ui.movable, ui.flash, vm.hopMs, colorblind, vm::onTokenTap)
    }

    BoxWithConstraints(modifier.fillMaxSize().tableBackground()) {
        RoomBackdrop(if (six) 230.dp else 260.dp)
        if (maxWidth > maxHeight) { // landscape: board on the left, players and controls beside it
            Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                boardView(Modifier.fillMaxHeight())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    turnPill()
                    plaqueRow(true)
                    plaqueRow(false)
                    bottomBar(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)))
                }
            }
        } else {
            val tall = maxHeight > 700.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (tall) 10.dp else 6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    turnPill()
                    if (tall) androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(com.example.ludo.R.drawable.art_logo_game), "Ludo",
                        Modifier.height(if (six) 52.dp else 66.dp).aspectRatio(480f / 273f),
                    )
                    plaqueRow(true)
                    // as wide as the screen when there is room; otherwise it shrinks (no fillMaxWidth: that would stop it shrinking and overlap the plaques)
                    boardView(Modifier.weight(1f, fill = false))
                    plaqueRow(false)
                }
                bottomBar(Modifier)
            }
        }
    }
}

/** The room picture behind the table, fading into the wood. */
@Composable
internal fun RoomBackdrop(height: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.example.ludo.R.drawable.art_room), null,
        Modifier.fillMaxWidth().height(height).drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(.55f to androidx.compose.ui.graphics.Color.Transparent, 1f to androidx.compose.ui.graphics.Color(0xFF9A5E30)))
        },
        contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter,
    )
}

/** The wooden bar at the bottom of a game: leave, optional dice, the big roll button, and one more round button. */
@Composable
internal fun ControlBar(
    modifier: Modifier, onLeave: () -> Unit, label: String, enabled: Boolean, onRoll: () -> Unit,
    dice: (@Composable () -> Unit)?, trailing: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF8C522A), androidx.compose.ui.graphics.Color(0xFF6A3A18))))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconSquare(LudoIcons.Flag, "Leave game", onLeave, dim = 58.dp)
        dice?.invoke()
        PrimaryButton(label, onRoll, Modifier.weight(1f).alpha(if (enabled) 1f else .7f), height = 60.dp, enabled = enabled)
        trailing()
    }
}

/** The design's game backdrop: a wooden table. */
internal fun Modifier.tableBackground(): Modifier = drawBehind {
    val wood = androidx.compose.ui.graphics.Color(0xFF7A4520)
    drawRect(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF9A5E30), wood, androidx.compose.ui.graphics.Color(0xFF5E3316))))
    // wood grain: faint vertical planks
    val plank = 34.dp.toPx()
    var x = 0f
    while (x < size.width) { drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = .07f), Offset(x, 0f), androidx.compose.ui.geometry.Size(1.5f, size.height)); x += plank }
}

/** A player's plaque: avatar with a colored ring over a name plate showing tokens home; the current player's plate glows. */
@Composable
internal fun Plaque(index: Int, seat: Seat, color: Color, home: Int, active: Boolean, modifier: Modifier, compact: Boolean = false, square: Int? = null) {
    val c = Ludo.colors
    val ui = color.ui
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    Column(
        modifier.widthIn(max = 130.dp).alpha(if (active) 1f else .88f)
            .semantics(mergeDescendants = true) { contentDescription = seat.name + (if (seat.bot != null) ", computer" else "") +
                (if (square != null) (if (square == 0) ", not started" else ", square $square") else ", $home of 4 tokens home") + if (active) ", playing now" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(avatarFor(index, seat.bot != null), if (active) c.accentLight else ui, if (compact) 44.dp else 56.dp,
            Modifier.offset(y = 6.dp).zIndex(1f).then(if (active) Modifier.shadow(14.dp, CircleShape, ambientColor = c.accentLight, spotColor = c.accentLight) else Modifier))
        Column(
            Modifier.padding(bottom = 3.dp).fillMaxWidth().lip(shape, androidx.compose.ui.graphics.lerp(ui, androidx.compose.ui.graphics.Color.Black, .5f), 3.dp).clip(shape)
                .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(ui, androidx.compose.ui.graphics.Color.White, .15f), color.dark)))
                .border(if (active) 3.dp else 2.dp, if (active) c.accentLight else color.light, shape),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(seat.name, Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp), style = display(if (compact) 13 else 15, color.on), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (square != null) Text( // Snakes & Ladders: the square reached
                if (square == 0) "Start" else "Square $square",
                Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f)).padding(vertical = 2.dp),
                style = display(13, androidx.compose.ui.graphics.Color.White), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            ) else
            // 4 token dots on a dark strip, lit as each one reaches home
            Row(
                Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f)).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            ) {
                repeat(4) { k ->
                    val done = k < home
                    Box(Modifier.size(if (compact) 9.dp else 11.dp)
                        .then(if (done) Modifier.background(color.light, CircleShape) else Modifier)
                        .border(1.5.dp, if (done) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.White.copy(alpha = .4f), CircleShape))
                }
            }
        }
    }
}
