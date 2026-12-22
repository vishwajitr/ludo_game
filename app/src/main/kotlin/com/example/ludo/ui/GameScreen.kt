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
    var showRules by rememberSaveable { mutableStateOf(false) }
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

    if (showRules) AlertDialog(
        onDismissRequest = { showRules = false },
        containerColor = Ludo.colors.raised,
        shape = LudoShapes.large,
        title = { Text("How to play", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Text(
                "Roll the dice, then tap a glowing token to move it.\n\n" +
                    "Bring tokens out of the yard with a 6 (house rules can change this). A 6 rolls again.\n\n" +
                    "Land on an opponent to send it home. Star squares are safe.\n\n" +
                    "Get all four tokens to the centre to win; you need the exact roll.",
                color = Ludo.colors.text,
            )
        },
        confirmButton = { TextButton({ showRules = false }, Modifier.heightIn(min = 48.dp)) { Text("Got it") } },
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
        DiceView(value = ui.diceValue, rolling = ui.rolling, rollMs = vm.rollMs, dim = dim, enabled = canRoll) { roll() }
    }
    val plaque = @Composable { i: Int, m: Modifier, side: Int ->
        Plaque(
            index = i, seat = vm.seats[i], color = g.players[i].color, home = ui.shown[i].count { it == g.board.home },
            active = i == g.current && g.phase != Phase.GAME_OVER, modifier = m, compact = six, side = side,
        )
    }
    /** The plaque for whoever sits in board corner [k] (0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left). */
    val corner = @Composable { k: Int, side: Int ->
        val i = g.players.indexOfFirst { BoardGeometry.seat(it.color) == k }
        if (i < 0) Spacer(Modifier.width(96.dp)) else plaque(i, if (side == 0) Modifier.width(96.dp) else Modifier, side)
    }
    // as in the design: players beside the board's top corners, the bottom ones either side of the dice
    val topRow = @Composable {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            if (six) { plaque(4, Modifier, -1); Spacer(Modifier.weight(1f)); plaque(5, Modifier.width(80.dp), 0); Spacer(Modifier.weight(1f)); plaque(0, Modifier, 1) }
            else { corner(0, -1); Spacer(Modifier.weight(1f)); corner(1, 1) }
        }
    }
    val bottomRow = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (six) { plaque(3, Modifier.width(84.dp), 0); plaque(2, Modifier.width(84.dp), 0); dice(88.dp); plaque(1, Modifier.width(84.dp), 0) }
            else { corner(3, 0); dice(104.dp); corner(2, 0) }
        }
    }
    val shortStatus = ui.message ?: when {
        g.phase == Phase.GAME_OVER -> "Game over"
        !humanTurn -> "Playing…"
        g.phase == Phase.CHOOSING_MOVE -> "Tap a token"
        else -> "Your turn"
    }
    // top bar: whoever is playing now, then sound and the menu
    val topBar = @Composable {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Plaque(g.current, seat, color, ui.shown[g.current].count { it == g.board.home }, active = false,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, side = -1, note = shortStatus, wide = true)
            DarkRound(if (sound) LudoIcons.SoundOn else LudoIcons.SoundOff, if (sound) "Mute sound" else "Unmute sound", { onSoundChange(!sound) })
            DarkRound(LudoIcons.Settings, "Game menu", { pause(true) })
        }
    }
    val rollLabel = when {
        canRoll -> "Roll Dice"
        humanTurn && g.phase == Phase.CHOOSING_MOVE -> "Move a token"
        else -> "Wait…"
    }
    val bottomBar = @Composable { m: Modifier ->
        ControlBar(m, { pause(true) }, rollLabel, canRoll, ::roll, null) {
            IconSquare(LudoIcons.Book, "How to play", { showRules = true }, dim = 64.dp, label = "Rules")
        }
    }
    val boardView = @Composable { m: Modifier ->
        BoardCanvas(board, m, ui.movable, ui.flash, vm.hopMs, colorblind, vm::onTokenTap)
    }

    BoxWithConstraints(modifier.fillMaxSize().tableBackground()) {
        RoomBackdrop(maxHeight * .35f)
        if (maxWidth > maxHeight) { // landscape: board on the left, players and controls beside it
            Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                boardView(Modifier.fillMaxHeight())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    topBar()
                    topRow()
                    bottomRow()
                    bottomBar(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)))
                }
            }
        } else {
            val tall = maxHeight > 740.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    topBar()
                    if (tall) androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(com.example.ludo.R.drawable.art_logo_game), "Ludo",
                        Modifier.height(if (six) 90.dp else 118.dp).aspectRatio(480f / 273f),
                    )
                    topRow()
                    // as wide as the screen when there is room; otherwise it shrinks (no fillMaxWidth: that would stop it shrinking)
                    boardView(Modifier.weight(1f, fill = false))
                    bottomRow()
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
            .drawBehind { drawRect(androidx.compose.ui.graphics.Color(0x40FFC88C), size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx())) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        IconSquare(LudoIcons.Flag, "Leave game", onLeave, dim = 64.dp, label = "Leave")
        dice?.invoke()
        PrimaryButton(label, onRoll, Modifier.weight(1f).alpha(if (enabled) 1f else .7f), height = 66.dp, enabled = enabled)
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

/**
 * A player's plaque in the design's style. [side] 0: avatar above the plate; -1: avatar left of it; 1: avatar right of it.
 * The strip under the name shows [note], the Snakes & Ladders [square], or 4 dots lit as tokens reach home.
 */
@Composable
internal fun Plaque(
    index: Int, seat: Seat, color: Color, home: Int, active: Boolean, modifier: Modifier,
    compact: Boolean = false, square: Int? = null, side: Int = 0, note: String? = null, wide: Boolean = false,
) {
    val c = Ludo.colors
    val ui = color.ui
    val dim = if (side != 0) (if (compact) 58.dp else 66.dp) else if (compact) 54.dp else 68.dp
    val white = androidx.compose.ui.graphics.Color.White
    val strip = Modifier.background(androidx.compose.ui.graphics.Color(0x8C28141E))
    val plate = Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(ui, white, .15f), color.dark))
    val name = @Composable { m: Modifier -> Text(seat.name, m, style = display(if (compact) 14 else 15, white), maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val info = @Composable { m: Modifier, align: Alignment.Horizontal ->
        when {
            note != null || square != null -> Text(
                note ?: if (square == 0) "Start" else "Square $square", m.then(strip).padding(vertical = 3.dp, horizontal = 10.dp),
                textAlign = if (side == 0) androidx.compose.ui.text.style.TextAlign.Center else null,
                style = display(14, white), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            else -> Row(m.then(strip).padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, align)) {
                repeat(4) { k ->
                    val done = k < home
                    Box(Modifier.size(if (compact) 9.dp else 10.dp)
                        .then(if (done) Modifier.background(color.light, CircleShape) else Modifier)
                        .border(1.5.dp, if (done) white else white.copy(alpha = .45f), CircleShape))
                }
            }
        }
    }
    // the player now in play wears a gold ring inside a ring of their colour
    val avatar = @Composable { m: Modifier ->
        Avatar(avatarFor(index, seat.bot != null), if (active) androidx.compose.ui.graphics.Color(0xFFFFD21A) else ui, dim,
            m.zIndex(1f).then(if (active) Modifier.border(3.dp, ui, CircleShape).padding(3.dp) else Modifier))
    }
    val sem = Modifier.semantics(mergeDescendants = true) {
        contentDescription = seat.name + (if (seat.bot != null) ", computer" else "") + when {
            note != null -> ", $note"
            square != null -> if (square == 0) ", not started" else ", square $square"
            else -> ", $home of 4 tokens home"
        } + if (active) ", playing now" else ""
    }
    if (side == 0) Column(modifier.widthIn(max = 130.dp).then(sem), horizontalAlignment = Alignment.CenterHorizontally) {
        avatar(Modifier)
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        Column(
            Modifier.offset(y = (-8).dp).fillMaxWidth().lip(shape, androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f), 3.dp).clip(shape)
                .background(plate).border(2.dp, if (active) c.accentLight else color.light, shape),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            name(Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 3.dp))
            info(Modifier.fillMaxWidth(), Alignment.CenterHorizontally)
        }
    } else Box(modifier.then(sem), contentAlignment = if (side < 0) Alignment.CenterStart else Alignment.CenterEnd) {
        val r = 12.dp
        val shape = if (side < 0) androidx.compose.foundation.shape.RoundedCornerShape(topEnd = r, bottomEnd = r)
            else androidx.compose.foundation.shape.RoundedCornerShape(topStart = r, bottomStart = r)
        val inner = dim - 12.dp // the plate tucks under the avatar
        Column(
            Modifier.padding(start = if (side < 0) inner else 0.dp, end = if (side > 0) inner else 0.dp)
                .width(IntrinsicSize.Max).widthIn(min = 80.dp, max = if (wide) 170.dp else 120.dp)
                .lip(shape, androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f), 3.dp).clip(shape).background(plate),
            horizontalAlignment = if (side < 0) Alignment.Start else Alignment.End,
        ) {
            name(Modifier.padding(start = if (side < 0) 18.dp else 12.dp, end = if (side > 0) 18.dp else 12.dp, top = 5.dp, bottom = 3.dp))
            info(Modifier.fillMaxWidth().padding(), if (side < 0) Alignment.Start else Alignment.End)
        }
        avatar(Modifier)
    }
}
