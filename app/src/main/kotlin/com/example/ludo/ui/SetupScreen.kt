package com.example.ludo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ludo.SetupConfig
import ludo.engine.*

@Composable
fun HouseRules(r: Rules, onChange: (Rules) -> Unit) {
    val red = androidx.compose.ui.graphics.Color(0xFFE8333A)
    SwitchRow("Leave Yard on Any Roll", r.anyRollToLeave, "Off: you need a 6 to bring a token out", LudoIcons.Dice, divider = true) { onChange(r.copy(anyRollToLeave = it)) }
    SwitchRow("Blockades", r.blockades, "Two tokens on a square block passing", LudoIcons.Shield, red, divider = true) { onChange(r.copy(blockades = it)) }
    SwitchRow("Capture before Home", r.mustCaptureToEnterHome, "Capture once before entering the home column", LudoIcons.Star, Ludo.colors.accent, divider = true) { onChange(r.copy(mustCaptureToEnterHome = it)) }
    SwitchRow("Start with One Token Out", r.startWithOneOut, "Each player starts with a token on the board", LudoIcons.Go, androidx.compose.ui.graphics.Color(0xFF1FAE4B), divider = true) { onChange(r.copy(startWithOneOut = it)) }
    SwitchRow("1 or 6 to Exit", r.oneOrSixToLeave, "Leave the yard with a 1 or a 6", LudoIcons.Dice, divider = true) { onChange(r.copy(oneOrSixToLeave = it)) }
}

private fun hint(bot: Difficulty?) = when (bot) {
    null -> "Plays on this device"
    Difficulty.EASY -> "Easy: random moves"
    Difficulty.MEDIUM -> "Medium: captures and dodges danger"
    Difficulty.HARD -> "Hard: weighs risk and plans ahead"
}

/** A big raised choice button; the chosen one is yellow with a red tick badge, as in the design. */
@Composable
private fun Choice(selected: Boolean, onClick: () -> Unit, modifier: Modifier, height: androidx.compose.ui.unit.Dp, badge: Boolean = false, content: @Composable () -> Unit) {
    val c = Ludo.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Box(modifier.height(height)) {
        Box(
            Modifier.fillMaxSize().then(
                if (selected) Modifier.lip(shape, c.accentLip).clip(shape).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.accentLight, c.accent))).border(2.dp, c.accentRim, shape)
                else Modifier.card(shape),
            ).selectable(selected, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides if (selected) c.onAccent else c.text) { content() } }
        if (selected && badge) Box(
            Modifier.align(Alignment.TopEnd).offset(6.dp, (-8).dp).size(24.dp).background(androidx.compose.ui.graphics.Color(0xFFE8333A), CircleShape)
                .border(2.dp, androidx.compose.ui.graphics.Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(LudoIcons.Check, null, Modifier.size(14.dp), tint = androidx.compose.ui.graphics.Color.White) }
    }
}

@Composable
fun SetupScreen(cfg: SetupConfig, onChange: (SetupConfig) -> Unit, onStart: () -> Unit, onBack: () -> Unit) {
    val colors = defaultColors(cfg.count)
    val pal = Ludo.colors
    val seats = cfg.seats.take(cfg.count)
    fun set(i: Int, s: Seat) = onChange(cfg.copy(seats = cfg.seats.toMutableList().also { it[i] = s }))
    // one difficulty for every computer player, as in the design
    val level = seats.mapNotNull { it.bot }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: Difficulty.MEDIUM
    var editing by rememberSaveable { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.screenPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ScreenHeader("Game Setup", onBack) { IconSquare(LudoIcons.Home, "Home", onBack, dim = 48.dp) }
            SectionLabel("Players")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (n in listOf(2, 3, 4, 6)) Choice(cfg.count == n, { onChange(cfg.copy(count = n)) }, Modifier.weight(1f), 72.dp, badge = true) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", style = display(24, androidx.compose.material3.LocalContentColor.current))
                        Text("Players", style = display(15, androidx.compose.material3.LocalContentColor.current))
                    }
                }
            }
            SectionLabel("Seats")
            val perRow = if (cfg.count == 6 || cfg.count == 3) 3 else 4
            seats.indices.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val gap = perRow - row.size // short rows stay centred, tiles keep their size
                    repeat(gap / 2) { Spacer(Modifier.weight(1f)) }
                    row.forEach { i ->
                        val seat = seats[i]
                        val me = i == 0 && seat.bot == null // the device owner's seat is lit, as in the design
                        val ink = if (me) androidx.compose.ui.graphics.Color(0xFF1F45C4) else pal.text
                        val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                        Column(
                            Modifier.weight(1f).then(
                                if (me) Modifier.lip(shape, pal.lip).clip(shape)
                                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFFF4F8FF), androidx.compose.ui.graphics.Color(0xFFC9DCFF))))
                                    .border(2.dp, androidx.compose.ui.graphics.Color.White, shape)
                                else Modifier.card(shape),
                            ).padding(vertical = 12.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(seat.name, style = display(15, ink), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Avatar(avatarFor(i, seat.bot != null), colors[i].ui, if (cfg.count == 6) 60.dp else 64.dp, contentDescription = "${colors[i].label} seat")
                            // tap to switch between a person and the computer
                            Row(
                                Modifier.heightIn(min = 40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Switch to " + if (seat.bot == null) "computer" else "human") {
                                    set(i, if (seat.bot == null) seat.copy(bot = level, name = if (seat.name.startsWith("Player")) "Computer" else seat.name)
                                        else seat.copy(bot = null, name = if (seat.name == "Computer") "Player ${i + 1}" else seat.name))
                                }.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(Modifier.size(10.dp).background(colors[i].ui, CircleShape))
                                Text((if (seat.bot == null) "Human" else "Bot") + " ⌄", style = display(13, if (me) pal.surfaceDeep else pal.text))
                            }
                        }
                    }
                    repeat(gap - gap / 2) { Spacer(Modifier.weight(1f)) }
                }
            }
            SectionLabel("Bot Difficulty")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((label, d) in listOf("Easy" to Difficulty.EASY, "Medium" to Difficulty.MEDIUM, "Hard" to Difficulty.HARD)) {
                    Choice(level == d, { onChange(cfg.copy(seats = cfg.seats.map { if (it.bot != null) it.copy(bot = d) else it })) }, Modifier.weight(1f), 54.dp) {
                        Text(label + if (level == d) " ✓" else "", style = display(17, androidx.compose.material3.LocalContentColor.current))
                    }
                }
            }
            Text(hint(level), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = pal.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("Player Names", style = display(19, pal.text))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (cfg.count >= 4) Arrangement.SpaceBetween else Arrangement.spacedBy(14.dp)) {
                seats.forEachIndexed { i, seat ->
                    Row(
                        Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Color(0x8C0A0C32))
                            .clickable(role = Role.Button, onClickLabel = "Edit name for ${seat.name}") { editing = i }.padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Avatar(avatarFor(i, seat.bot != null), colors[i].ui, if (cfg.count == 6) 36.dp else 46.dp)
                        Icon(LudoIcons.Pencil, null, Modifier.size(14.dp), tint = pal.text)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 50.dp, vertical = 14.dp)) {
            PrimaryButton("Start Game", onStart, icon = LudoIcons.Play)
        }
    }
    if (editing in seats.indices) {
        var name by rememberSaveable(editing) { mutableStateOf(seats[editing].name) }
        AlertDialog(
            onDismissRequest = { editing = -1 },
            containerColor = pal.raised, shape = LudoShapes.large,
            title = { Text("${colors[editing].label} player", style = display(20, pal.text)) },
            text = {
                OutlinedTextField(
                    name, { name = it.take(12) }, singleLine = true, label = { Text("Name") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = pal.text, unfocusedTextColor = pal.text, focusedBorderColor = colors[editing].ui, cursorColor = colors[editing].ui),
                )
            },
            confirmButton = { TextButton({ set(editing, seats[editing].copy(name = name.trim().ifEmpty { seats[editing].name })); editing = -1 }, Modifier.heightIn(min = 48.dp)) { Text("Save") } },
            dismissButton = { TextButton({ editing = -1 }, Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
        )
    }
}
