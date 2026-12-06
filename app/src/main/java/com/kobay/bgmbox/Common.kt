package com.kobay.bgmbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobay.bgmbox.topic.Genre

internal val Coral = Color(0xFFFF7043)
internal val Mint = Color(0xFF4DD0B5)
internal val Sea = Color(0xFF4FA3E0)

/** ゲーム中も BGM を止めたり送ったりできるように。 */
@Composable
internal fun MiniPlayer() {
    val ctl = BgmController
    val files = ctl.mode == Mode.FILES
    val accent = if (files) accentOf(null) else accentOf(ctl.style?.id)
    Row(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (files) "📁" else ctl.style?.emoji ?: "🎵", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ctl.nowPlayingTitle.substringAfter(' '), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                if (ctl.playing) ctl.nowPlayingText.ifEmpty { "再生中" } else "BGM停止中",
                color = Sub, fontSize = 11.sp, maxLines = 1,
            )
        }
        Box(
            Modifier.size(40.dp).background(accent, CircleShape).clickable { ctl.togglePlay() },
            contentAlignment = Alignment.Center,
        ) { Text(if (ctl.playing) "⏸" else "▶", fontSize = 16.sp, color = Color.Black) }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(40.dp).background(Color(0xFF3A2A1F), CircleShape).clickable { ctl.next() },
            contentAlignment = Alignment.Center,
        ) { Text("⏭", fontSize = 16.sp, color = Color.White) }
    }
}

@Composable
internal fun ScreenTitle(title: String, subtitle: String) {
    Column {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(subtitle, fontSize = 13.sp, color = Sub)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreChips(genres: List<Genre>, selected: List<String>, color: Color, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        genres.forEach { g ->
            FilterChip(
                selected = g.id in selected,
                onClick = { onToggle(g.id) },
                label = { Text("${g.emoji} ${g.label}", fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = color,
                    selectedLabelColor = Color.Black,
                    labelColor = Color.White,
                ),
            )
        }
    }
}
