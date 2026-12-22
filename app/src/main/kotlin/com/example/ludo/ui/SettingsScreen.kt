package com.example.ludo.ui


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ludo.data.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(s: Settings, update: ((Settings) -> Settings) -> Unit, onAdPrivacy: (() -> Unit)?, onBack: () -> Unit) {
    val c = Ludo.colors
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) {
        ScreenHeader("House Rules & Settings", onBack) { Icon(LudoIcons.Crown, null, Modifier.size(34.dp), tint = c.accent) }
        // one flat list, as in the design: changes save at once; Save just closes the screen
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            HouseRules(s.rules) { v -> update { it.copy(rules = v) } }
            SwitchRow("Sound", s.sound, icon = LudoIcons.SoundOn, iconTint = c.accent, divider = true) { v -> update { it.copy(sound = v) } }
            SwitchRow("Music", s.music, icon = LudoIcons.Music, iconTint = Color(0xFF1FAE4B), divider = true) { v -> update { it.copy(music = v) } }
            SwitchRow("Haptics", s.haptics, icon = LudoIcons.Phone, iconTint = Color(0xFFD9783A), divider = true) { v -> update { it.copy(haptics = v) } }
            SwitchRow("Auto-move", s.autoMove, "Play automatically when only one move is possible", LudoIcons.Bolt, c.accentLight, divider = true) { v -> update { it.copy(autoMove = v) } }
            SwitchRow("Colorblind Mode", s.colorblind, "Different shapes for each player's tokens", LudoIcons.Eye, divider = true) { v -> update { it.copy(colorblind = v) } }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(LudoIcons.Gauge, null, Modifier.size(26.dp), tint = c.accent)
                Spacer(Modifier.width(14.dp))
                Text("Animation Speed", style = display(16, c.text))
                Slider(
                    s.animSpeed.toFloat(), { v -> update { it.copy(animSpeed = if (v > 1.5f) 2 else 1) } }, Modifier.weight(1f).padding(horizontal = 10.dp),
                    valueRange = 1f..2f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = c.switchOn, inactiveTrackColor = c.track),
                    thumb = { androidx.compose.foundation.layout.Box(Modifier.size(24.dp).lip(androidx.compose.foundation.shape.CircleShape, Color.Black.copy(alpha = .3f), 2.dp).background(Color.White, androidx.compose.foundation.shape.CircleShape)) },
                )
                Text(if (s.animSpeed == 2) "Fast" else "Normal", style = display(14, c.text))
            }
            Text("House rules apply to the next game you start.", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            if (onAdPrivacy != null) TextButton(onAdPrivacy, Modifier.heightIn(min = 48.dp)) { Text("Ad privacy settings", color = c.accent) }
        }
        PrimaryButton("Save", onBack, Modifier.padding(horizontal = 60.dp, vertical = 10.dp), icon = LudoIcons.Save, height = 58.dp)
    }
}
