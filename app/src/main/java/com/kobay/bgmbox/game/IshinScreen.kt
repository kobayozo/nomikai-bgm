package com.kobay.bgmbox.game

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobay.bgmbox.CardBg
import com.kobay.bgmbox.GenreChips
import com.kobay.bgmbox.MiniPlayer
import com.kobay.bgmbox.Mint
import com.kobay.bgmbox.ScreenTitle
import com.kobay.bgmbox.Sub
import com.kobay.bgmbox.topic.GachaState
import com.kobay.bgmbox.topic.RollButton
import com.kobay.bgmbox.topic.TopicCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Phase { NO_TOPIC, READY, COUNTING, REVEAL }

private const val MAX_TEAMS = 10
private val TEAM_COLORS = listOf(
    Color(0xFFEF5350), Color(0xFF42A5F5), Color(0xFF66BB6A), Color(0xFFFFCA28), Color(0xFFAB47BC),
    Color(0xFFFF7043), Color(0xFF26C6DA), Color(0xFFEC407A), Color(0xFFD4E157), Color(0xFF8D6E63),
)

private fun teamName(i: Int) = "チーム${'A' + i}"

private object IshinState {
    val gacha = GachaState("ishin", IshinTopics.genres, listOf("food", "season", "word"))
    var phase by mutableStateOf(Phase.NO_TOPIC)
    var seconds by mutableIntStateOf(15)
    var left by mutableIntStateOf(0)
    var teams by mutableIntStateOf(2)
    /** 入力途中の空欄を残せるよう、得点は文字列で持つ。 */
    val scores = mutableStateListOf(*Array(MAX_TEAMS) { "0" })
    var rounds by mutableIntStateOf(0)

    fun score(i: Int) = scores[i].toIntOrNull() ?: 0

    fun setScore(i: Int, text: String) {
        scores[i] = text.filter { it.isDigit() }.take(3)
    }

    fun add(i: Int, delta: Int) {
        scores[i] = (score(i) + delta).coerceIn(0, 999).toString()
    }

    fun resetScore() {
        for (i in scores.indices) scores[i] = "0"
        rounds = 0
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IshinScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val st = IshinState
    val g = st.gacha
    remember { g.load(context); true }
    val pop = remember { Animatable(1f) }
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 85) }.getOrNull() }
    var countdown by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            tone?.release()
            if (st.phase == Phase.COUNTING) st.phase = Phase.READY
        }
    }

    val roll: () -> Unit = {
        if (!g.rolling) {
            countdown?.cancel()
            scope.launch {
                g.spin(haptic::performHapticFeedback, pop, this)
                st.phase = Phase.READY
            }
        }
    }
    val reveal: () -> Unit = {
        countdown?.cancel()
        st.rounds++
        st.phase = Phase.REVEAL
        tone?.startTone(ToneGenerator.TONE_PROP_ACK, 600)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val start: () -> Unit = {
        if (st.seconds == 0) {
            reveal()
        } else {
            st.phase = Phase.COUNTING
            countdown = scope.launch {
                for (s in st.seconds downTo 1) {
                    st.left = s
                    if (s <= 3) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                    delay(1000)
                }
                reveal()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MiniPlayer() }
        item { ScreenTitle("💞 以心伝心ゲーム", "チーム全員が同じ答えを書けたら1点！") }
        item {
            Text(
                "① お題を出す → ② 各自こっそり答えを書く → ③「せーの！」で一斉に見せる → ④ 得点表に記入",
                color = Sub, fontSize = 12.sp,
            )
        }
        item { GenreChips(g.all, g.selected, Mint) { g.toggle(context, it) } }
        item { TopicCard(g.current, g.rolling, pop.value, Mint, "お題を出してスタート", onClick = roll) }
        item {
            when (st.phase) {
                Phase.NO_TOPIC -> RollButton("🎲 お題を出す", !g.rolling, Mint, roll)
                Phase.READY -> Column {
                    Text("考える時間", color = Color.White, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 10, 15, 30, 60).forEach { s ->
                            FilterChip(
                                selected = st.seconds == s,
                                onClick = { st.seconds = s },
                                label = { Text(if (s == 0) "0秒（すぐ）" else "${s}秒", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Mint,
                                    selectedLabelColor = Color.Black,
                                    labelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    RollButton(if (st.seconds == 0) "📣 せーの！で回答オープン" else "⏱ スタート", !g.rolling, Mint, start)
                    TextButton(onClick = roll, modifier = Modifier.fillMaxWidth()) { Text("お題を変える", color = Sub) }
                }
                Phase.COUNTING -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("${st.left}", color = Mint, fontSize = 72.sp, fontWeight = FontWeight.Bold)
                    Text("答えを書いて、まだ見せないでね", color = Sub, fontSize = 13.sp)
                    TextButton(onClick = reveal) { Text("全員書けたので、せーの！", color = Mint) }
                }
                Phase.REVEAL -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("せーの！", color = Mint, fontSize = 56.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "一斉に答えを見せて！ そろったチームは下の得点表に記入してね",
                        color = Sub, fontSize = 13.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    RollButton("🎲 次のお題", !g.rolling, Mint, roll)
                }
            }
        }
        item { Scoreboard() }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Scoreboard() {
    val st = IshinState
    val focus = LocalFocusManager.current
    val top = (0 until st.teams).maxOf { st.score(it) }
    Column(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("得点表", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("  ${st.rounds}問目", color = Sub, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("チーム数", color = Sub, fontSize = 12.sp)
            SmallButton("−") { if (st.teams > 1) st.teams-- }
            Text("${st.teams}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            SmallButton("＋") { if (st.teams < MAX_TEAMS) st.teams++ }
        }
        for (i in 0 until st.teams) {
            val color = TEAM_COLORS[i]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(12.dp).background(color, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(teamName(i), color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (top > 0 && st.score(i) == top) Text("👑 ", fontSize = 15.sp)
                SmallButton("−") { st.add(i, -1) }
                BasicTextField(
                    value = st.scores[i],
                    onValueChange = { st.setScore(i, it) },
                    singleLine = true,
                    textStyle = TextStyle(color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(color),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.onFocusChanged {
                        // 0 のままだと打った数字が 0 の前後にくっつくので、入力中は空欄にする
                        if (it.isFocused && st.scores[i] == "0") st.scores[i] = ""
                        if (!it.isFocused && st.scores[i].isEmpty()) st.scores[i] = "0"
                    },
                    decorationBox = { field ->
                        Box(
                            Modifier.width(60.dp).border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) { field() }
                    },
                )
                SmallButton("＋") { st.add(i, 1) }
                Text("点", color = Sub, fontSize = 13.sp)
            }
        }
        TextButton(
            onClick = { focus.clearFocus(); st.resetScore() },
            modifier = Modifier.align(Alignment.End),
        ) { Text("得点をリセット", color = Sub) }
    }
}

@Composable
private fun SmallButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) {
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}
