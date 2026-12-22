package com.example.ludo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import ludo.engine.*
import java.text.DateFormat
import java.util.Date

private fun label(name: String, bot: Difficulty?, levels: Boolean) = if (bot == null) name else if (levels) "$name (${bot.name.lowercase()} bot)" else "$name (bot)"

@Composable
/** [subtitle] names the game; [botLevels] = false where bots have no difficulty (Snakes & Ladders). */
fun LeaderboardScreen(records: List<GameRecord>, onClear: () -> Unit, subtitle: String = "Ludo", botLevels: Boolean = true, onOther: (() -> Unit)? = null, onBack: () -> Unit) {
    var includeBots by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val stats = remember(records, includeBots) { leaderboard(records, includeBots) }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        containerColor = Ludo.colors.raised,
        shape = LudoShapes.large,
        title = { Text("Clear history?") },
        text = { Text("This deletes all ${records.size} finished games from this device. It can't be undone.") },
        confirmButton = { TextButton({ confirmClear = false; onClear() }, Modifier.heightIn(min = 48.dp)) { Text("Clear") } },
        dismissButton = { TextButton({ confirmClear = false }, Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )

    val c = Ludo.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Local Leaderboard", onBack)
        // the design's game tabs; each game keeps its own board (and its own banner)
        if (onOther != null) Segmented(listOf("Ludo" to "Ludo", "Snakes & Ladders" to "Snakes & Ladders"), subtitle, height = 46.dp) { if (it != subtitle) onOther() }
        if (records.isEmpty()) {
            Text("No $subtitle games yet. Finish one and the results show up here.", Modifier.fillMaxWidth().padding(vertical = 24.dp),
                style = display(16, c.textMuted), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            return@Column
        }
        SwitchRow("Include bots", includeBots) { includeBots = it }
        if (stats.isEmpty()) Text("No human players yet.", color = c.textMuted)
        else Podium(stats.take(3), botLevels)
        // the person with the most games on this device
        leaderboard(records, false).maxByOrNull { it.games }?.let { me ->
            Column(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Color(0x800A0C32))
                    .border(1.dp, androidx.compose.ui.graphics.Color(0xFF4A5AD0), androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Your Stats", style = display(18, c.text))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(avatarOf(me), c.roundRim, 50.dp)
                    Column(Modifier.weight(1f)) {
                        Text(me.name, style = display(17, c.text))
                        Text("${me.wins} Wins • ${me.games} Games", style = display(15, c.text))
                    }
                    Icon(LudoIcons.Star, null, Modifier.size(28.dp), tint = c.accent)
                }
            }
        }
        Column(Modifier.padding(horizontal = 6.dp)) {
            stats.drop(3).forEachIndexed { k, s ->
                Row(
                    Modifier.fillMaxWidth().height(58.dp).drawBehind { drawRect(androidx.compose.ui.graphics.Color(0x337888FF), androidx.compose.ui.geometry.Offset(0f, size.height - 1f), androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("${k + 4}", Modifier.width(18.dp), style = display(16, c.text))
                    Avatar(avatarOf(s), c.roundRim, 44.dp)
                    Text(label(s.name, s.bot, botLevels), Modifier.weight(1f), style = display(16, c.text), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text("${s.wins} Wins • ${s.games} Games", style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color(0xFFC9D0F5))
                }
            }
        }
        Text("Recent games", style = display(17, c.text))
        val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
        records.take(10).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(fmt.format(Date(r.time)), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                Text(style = MaterialTheme.typography.bodyMedium, color = c.text, text = r.players.sortedBy { it.rank }.joinToString("  ") { "${it.rank}. ${it.name}${if (it.bot != null) " (bot)" else ""}" })
            }
        }
        TextButton({ confirmClear = true }, Modifier.heightIn(min = 48.dp)) { Text("Clear history", color = c.red) }
    }
}

private fun avatarOf(s: PlayerStats) = avatarFor(Math.floorMod(s.name.lowercase().hashCode(), 5) + 1, s.bot != null)

/** The top three on blocks of silver, gold and bronze, winner in the middle, as in the design. */
@Composable
private fun Podium(top: List<PlayerStats>, botLevels: Boolean) {
    val c = Ludo.colors
    val order = listOfNotNull(top.getOrNull(1)?.let { 1 to it }, top.getOrNull(0)?.let { 0 to it }, top.getOrNull(2)?.let { 2 to it })
    Row(
        Modifier.fillMaxWidth().drawBehind { // soft light rays behind the podium
            val o = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * .7f)
            for (k in 0 until 18) rotate(k * 20f, o) {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(o.x, o.y); lineTo(o.x - size.width * .1f, -size.height); lineTo(o.x + size.width * .1f, -size.height); close() },
                    androidx.compose.ui.graphics.Color.White.copy(alpha = .05f))
            }
        }.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom,
    ) {
        order.forEach { (rank, s) ->
            val (top, bottom) = when (rank) {
                0 -> androidx.compose.ui.graphics.Color(0xFFFFE07A) to androidx.compose.ui.graphics.Color(0xFFE8A800)
                1 -> androidx.compose.ui.graphics.Color(0xFFEEF1F8) to androidx.compose.ui.graphics.Color(0xFFB5BDD2)
                else -> androidx.compose.ui.graphics.Color(0xFFF0B27A) to androidx.compose.ui.graphics.Color(0xFFC0753A)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (rank == 0) Icon(LudoIcons.Crown, null, Modifier.size(28.dp), tint = c.accent)
                Avatar(avatarOf(s), if (rank == 0) c.accent else top, if (rank == 0) 94.dp else 72.dp)
                Column(
                    Modifier.offset(y = (-6).dp).fillMaxWidth().height(listOf(186, 140, 116)[rank].dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(top, bottom))),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.padding(top = 4.dp).size(38.dp).background(bottom, CircleShape).border(2.dp, androidx.compose.ui.graphics.Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${rank + 1}", style = display(24, androidx.compose.ui.graphics.Color.White))
                    }
                    Text(s.name, Modifier.padding(horizontal = 4.dp), style = display(19, c.onMedal), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(if (s.wins == 1) "1 Win" else "${s.wins} Wins", style = display(13, c.onMedal.copy(alpha = .75f)))
                }
            }
        }
    }
}
