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
import androidx.compose.ui.unit.dp
import ludo.engine.*
import java.text.DateFormat
import java.util.Date

private fun label(name: String, bot: Difficulty?, levels: Boolean) = if (bot == null) name else if (levels) "$name (${bot.name.lowercase()} bot)" else "$name (bot)"

@Composable
/** [subtitle] names the game; [botLevels] = false where bots have no difficulty (Snakes & Ladders). */
fun LeaderboardScreen(records: List<GameRecord>, onClear: () -> Unit, subtitle: String = "Ludo", botLevels: Boolean = true, onBack: () -> Unit) {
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

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenHeader("Local Leaderboard", onBack, "$subtitle games on this device")
            if (records.isEmpty()) {
                Section("No games yet") { Text("Finish a game and the results will show up here.", Modifier.padding(vertical = 8.dp), color = Ludo.colors.textMuted) }
            } else {
                Section("Standings") {
                    SwitchRow("Include bots", includeBots) { includeBots = it }
                    if (stats.isEmpty()) Text("No human players yet.", Modifier.padding(bottom = 8.dp), color = Ludo.colors.textMuted)
                    if (stats.isNotEmpty()) Podium(stats.take(3), botLevels)
                    stats.drop(3).forEachIndexed { k, s ->
                        val i = k + 3
                        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", Modifier.width(28.dp), style = display(17, Ludo.colors.text))
                            Avatar(avatarOf(s), Ludo.colors.roundRim, 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(label(s.name, s.bot, botLevels), style = display(16, Ludo.colors.text), maxLines = 1)
                                Text("${s.winPercent}% wins", style = MaterialTheme.typography.bodySmall, color = Ludo.colors.textMuted)
                            }
                            Text("${s.wins} Wins • ${s.games} Games", style = display(14, Ludo.colors.textMuted))
                        }
                    }
                }
                Section("Recent games") {
                    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
                    records.take(10).forEach { r ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(fmt.format(Date(r.time)), style = MaterialTheme.typography.bodySmall, color = Ludo.colors.textMuted)
                            Text(style = MaterialTheme.typography.bodyMedium, color = Ludo.colors.text, text = r.players.sortedBy { it.rank }.joinToString("  ") { "${it.rank}. ${it.name}${if (it.bot != null) " (bot)" else ""}" })
                        }
                    }
                }
                TextButton({ confirmClear = true }, Modifier.heightIn(min = 48.dp)) { Text("Clear history", color = Ludo.colors.red) }
            }
        }
    }
}

private fun avatarOf(s: PlayerStats) = avatarFor(Math.floorMod(s.name.lowercase().hashCode(), 5) + 1, s.bot != null)

/** The top three on blocks of silver, gold and bronze, winner in the middle, as in the design. */
@Composable
private fun Podium(top: List<PlayerStats>, botLevels: Boolean) {
    val c = Ludo.colors
    val order = listOfNotNull(top.getOrNull(1)?.let { 1 to it }, top.getOrNull(0)?.let { 0 to it }, top.getOrNull(2)?.let { 2 to it })
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        order.forEach { (rank, s) ->
            val (top, bottom) = when (rank) {
                0 -> androidx.compose.ui.graphics.Color(0xFFFFE07A) to androidx.compose.ui.graphics.Color(0xFFE8A800)
                1 -> androidx.compose.ui.graphics.Color(0xFFEEF1F8) to androidx.compose.ui.graphics.Color(0xFFB5BDD2)
                else -> androidx.compose.ui.graphics.Color(0xFFF0B27A) to androidx.compose.ui.graphics.Color(0xFFC0753A)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (rank == 0) Icon(LudoIcons.Crown, null, Modifier.size(28.dp), tint = c.accent)
                Avatar(avatarOf(s), if (rank == 0) c.accent else top, if (rank == 0) 76.dp else 62.dp)
                Column(
                    Modifier.offset(y = (-10).dp).fillMaxWidth().height(listOf(150, 116, 96)[rank].dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(top, bottom))),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.padding(top = 4.dp).size(30.dp).background(bottom, CircleShape).border(2.dp, androidx.compose.ui.graphics.Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${rank + 1}", style = display(16, androidx.compose.ui.graphics.Color.White))
                    }
                    Text(s.name, Modifier.padding(horizontal = 4.dp), style = display(16, c.onMedal), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(if (s.wins == 1) "1 Win" else "${s.wins} Wins", style = display(13, c.onMedal.copy(alpha = .75f)))
                }
            }
        }
    }
}
