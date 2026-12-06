package com.kobay.bgmbox

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kobay.bgmbox.music.Style
import com.kobay.bgmbox.music.Styles
import com.kobay.bgmbox.game.BingoScreen
import com.kobay.bgmbox.game.IshinScreen
import com.kobay.bgmbox.game.UmigameScreen
import com.kobay.bgmbox.topic.TopicScreen
import com.kobay.bgmbox.trivia.TriviaScreen
internal val Bg = Color(0xFF17100B)
internal val CardBg = Color(0xFF2A1C13)
internal val Amber = Color(0xFFFFB300)
internal val Sub = Color(0xFFBFA89A)

internal fun accentOf(id: String?) = when (id) {
    "jazz" -> Color(0xFFD4A24C)
    "bossa" -> Color(0xFF66BB6A)
    "lofi" -> Color(0xFF9575CD)
    "house" -> Color(0xFF4DD0E1)
    "citypop" -> Color(0xFFF06292)
    "rnb" -> Color(0xFFB39DDB)
    "wa" -> Color(0xFFFF8A65)
    "edm" -> Color(0xFF7C4DFF)
    "celtic" -> Color(0xFF81C784)
    "classic" -> Color(0xFFD7CCC8)
    "reggae" -> Color(0xFFFFD54F)
    "rap" -> Color(0xFF90CAF9)
    else -> Color(0xFF4FC3F7)
}

class MainActivity : ComponentActivity() {
    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BgmController.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Amber,
                    onPrimary = Color.Black,
                    background = Bg,
                    surface = CardBg,
                    onSurface = Color.White,
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Bg) { Root() }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Root() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = CardBg) {
                listOf(
                    "🎵" to "BGM",
                    "🎲" to "話題",
                    "💞" to "以心伝心",
                    "🐢" to "ウミガメ",
                    "💡" to "豆知識",
                    "🎱" to "ビンゴ",
                ).forEachIndexed { i, (icon, label) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(icon, fontSize = 18.sp) },
                        label = { Text(label, fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Amber.copy(alpha = 0.3f),
                            selectedTextColor = Amber,
                            unselectedTextColor = Sub,
                        ),
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner).imePadding()) {
            when (tab) {
                0 -> BgmScreen()
                1 -> TopicScreen()
                2 -> IshinScreen()
                3 -> UmigameScreen()
                4 -> TriviaScreen()
                else -> BingoScreen()
            }
        }
    }
}

@Composable
private fun BgmScreen() {
    val ctl = BgmController
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) ctl.addTracks(uris)
    }
    LaunchedEffect(ctl.error) {
        ctl.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            ctl.error = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("🍻 飲み会BGM", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("オフライン完結。店内向け完成BGMを雰囲気ごとにループ再生します", fontSize = 13.sp, color = Sub)
            }
        }
        item { NowPlaying() }
        item { VolumeCard() }
        item { SectionTitle("雰囲気を選ぶ") }
        items(Styles.all.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { StyleCard(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("マイ音源", Modifier.weight(1f))
                FilterChip(
                    selected = ctl.shuffle,
                    onClick = ctl::toggleShuffle,
                    label = { Text("🔀 シャッフル") },
                    colors = chipColors(),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }) { Text("＋ 曲を追加") }
            }
        }
        if (ctl.tracks.isEmpty()) {
            item {
                Text(
                    "スマホに入っている音楽ファイル (mp3 / m4a など) を追加すると、ここからプレイリストとして流せます。",
                    fontSize = 13.sp, color = Sub,
                )
            }
        }
        itemsIndexed(ctl.tracks, key = { _, t -> t.uri.toString() }) { i, t -> TrackRow(i, t) }
        item {
            Text(
                "BGM: Mixkit License / 和食: Onsen Ryokan by HarumachiMusic (Pixabay) / ビンゴ効果音: Mixkit",
                fontSize = 11.sp, color = Sub.copy(alpha = 0.7f), modifier = Modifier.padding(top = 16.dp),
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 8.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
}

@Composable
private fun NowPlaying() {
    val ctl = BgmController
    val files = ctl.mode == Mode.FILES
    val accent = if (files) accentOf(null) else accentOf(ctl.style?.id)
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, accent.copy(alpha = if (ctl.playing) 0.9f else 0.3f)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (files) "📁" else ctl.style?.emoji ?: "🎵", fontSize = 40.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (files) "マイ音源" else ctl.style?.title ?: "雰囲気を選んでください",
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    )
                    val info = ctl.songInfo
                    when {
                        files -> Text(
                            ctl.tracks.getOrNull(ctl.currentTrack)?.name ?: "",
                            color = Sub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        info != null && info.id == ctl.style?.id -> {
                            Text("♪ ${info.title}", color = accent, fontSize = 15.sp)
                            Text("店内BGM · ループ再生", color = Sub, fontSize = 12.sp)
                        }
                        else -> Text("下のカードをタップすると再生します", color = Sub, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (files) RoundButton("⏮", 52) { ctl.previous() } else Spacer(Modifier.size(52.dp))
                Spacer(Modifier.width(20.dp))
                RoundButton(if (ctl.playing) "⏸" else "▶", 72, filled = true, color = accent) { ctl.togglePlay() }
                Spacer(Modifier.width(20.dp))
                RoundButton("⏭", 52) { ctl.next() }
            }
            if (!files) {
                Text(
                    "⏭ で同じ雰囲気の別の曲に切り替わります",
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = Sub, fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RoundButton(label: String, size: Int, filled: Boolean = false, color: Color = Amber, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .background(if (filled) color else Color(0xFF3A2A1F), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = (size / 2.6).sp, color = if (filled) Color.Black else Color.White)
    }
}

@Composable
private fun VolumeCard() {
    val ctl = BgmController
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔈", fontSize = 18.sp)
                Slider(
                    value = ctl.volume,
                    onValueChange = ctl::changeVolume,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
                )
                Text("🔊", fontSize = 18.sp)
            }
            Text("歓談中は「少し物足りない」くらいの音量がちょうどいいです", fontSize = 11.sp, color = Sub)
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Amber,
    selectedLabelColor = Color.Black,
    labelColor = Color.White,
)

@Composable
private fun StyleCard(style: Style, modifier: Modifier) {
    val ctl = BgmController
    val accent = accentOf(style.id)
    val selected = ctl.mode == Mode.LOOPS && ctl.style?.id == style.id
    Card(
        modifier = modifier.height(132.dp).clickable {
            if (selected) ctl.togglePlay() else ctl.playStyle(style)
        },
        colors = CardDefaults.cardColors(containerColor = if (selected) accent.copy(alpha = 0.25f) else CardBg),
        border = BorderStroke(if (selected) 2.dp else 1.dp, accent.copy(alpha = if (selected) 1f else 0.35f)),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(style.emoji, fontSize = 28.sp)
                Spacer(Modifier.weight(1f))
                if (selected && ctl.playing) Text("再生中", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(style.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(style.description, color = Sub, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3)
        }
    }
}

@Composable
private fun TrackRow(index: Int, track: Track) {
    val ctl = BgmController
    val current = ctl.mode == Mode.FILES && ctl.currentTrack == index
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (current) Amber.copy(alpha = 0.18f) else CardBg, RoundedCornerShape(12.dp))
            .clickable { ctl.playTrack(index) }
            .padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (current && ctl.playing) "♪" else "${index + 1}", color = if (current) Amber else Sub, modifier = Modifier.width(28.dp))
        Text(track.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TextButton(onClick = { ctl.removeTrack(index) }) { Text("✕", color = Sub) }
    }
}
