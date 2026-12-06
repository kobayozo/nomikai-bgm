package com.kobay.bgmbox.game

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobay.bgmbox.CardBg
import com.kobay.bgmbox.MiniPlayer
import com.kobay.bgmbox.ScreenTitle
import com.kobay.bgmbox.Sub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val BingoAccent = Color(0xFFFF7043)
private val Letters = listOf("B", "I", "N", "G", "O")

private fun letterOf(n: Int) = Letters[(n - 1) / 15]

private object BingoMachine {
    val drawn = mutableStateListOf<Int>()
    var spinning by mutableStateOf(false)
    var display by mutableStateOf<Int?>(null)
    /** true = ドラムロール／ルーレットを短くする */
    var shortFx by mutableStateOf(false)
    var historyExpanded by mutableStateOf(true)
    private var loaded = false
    private val rnd = Random.Default

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        BingoSfx.init(context)
        val p = prefs(context)
        val raw = p.getString("drawn", "")!!
        drawn.clear()
        drawn += raw.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..75 }
        display = drawn.firstOrNull()
        shortFx = p.getBoolean("short_fx", false)
        historyExpanded = p.getBoolean("history_expanded", true)
    }

    private fun save(context: Context) {
        prefs(context).edit()
            .putString("drawn", drawn.joinToString(","))
            .putBoolean("short_fx", shortFx)
            .putBoolean("history_expanded", historyExpanded)
            .apply()
    }

    fun setShortFx(context: Context, value: Boolean) {
        shortFx = value
        save(context)
    }

    fun toggleHistory(context: Context) {
        historyExpanded = !historyExpanded
        save(context)
    }

    fun remaining() = 75 - drawn.size

    /** 抽選演出のステップ数・間隔（短縮モード対応）。 */
    private fun fxTiming(): Triple<Int, Long, Long> =
        if (shortFx) Triple(5, 28L, 8L) else Triple(18, 45L, 14L)

    suspend fun draw(context: Context, haptic: (HapticFeedbackType) -> Unit, pop: Animatable<Float, *>) {
        if (spinning || drawn.size >= 75) return
        spinning = true
        BingoSfx.init(context)
        repeat(20) {
            if (BingoSfx.isReady()) return@repeat
            delay(50)
        }
        val pool = (1..75).filter { it !in drawn }
        val (steps, baseDelay, stepGrow) = fxTiming()
        val keepDisplay = display
        try {
            if (!shortFx) BingoSfx.startRoll()
            repeat(steps) {
                display = pool.random(rnd)
                if (it % 2 == 0) BingoSfx.tick()
                haptic(HapticFeedbackType.TextHandleMove)
                delay(baseDelay + it * stepGrow)
            }
            val next = pool.random(rnd)
            display = next
            drawn.add(0, next)
            save(context)
            BingoSfx.reveal()
            haptic(HapticFeedbackType.LongPress)
            pop.snapTo(0.82f)
            pop.animateTo(1f, tween(if (shortFx) 280 else 420, easing = FastOutSlowInEasing))
        } finally {
            if (spinning) BingoSfx.stopRoll()
            if (display == null) display = keepDisplay
            spinning = false
        }
    }

    /** 番号は出さず、ドラムロール〜決定音だけ再生（動作確認・盛り上げ用）。 */
    suspend fun playSfxOnly(context: Context, haptic: (HapticFeedbackType) -> Unit) {
        if (spinning) return
        spinning = true
        BingoSfx.init(context)
        repeat(20) {
            if (BingoSfx.isReady()) return@repeat
            delay(50)
        }
        val (steps, baseDelay, stepGrow) = fxTiming()
        try {
            if (!shortFx) BingoSfx.startRoll()
            repeat(steps) {
                if (it % 2 == 0) BingoSfx.tick()
                haptic(HapticFeedbackType.TextHandleMove)
                delay(baseDelay + it * stepGrow)
            }
            BingoSfx.reveal()
            haptic(HapticFeedbackType.LongPress)
        } finally {
            if (spinning) BingoSfx.stopRoll()
            spinning = false
        }
    }

    fun undo(context: Context) {
        if (spinning || drawn.isEmpty()) return
        drawn.removeAt(0)
        display = drawn.firstOrNull()
        save(context)
    }

    fun reset(context: Context) {
        if (spinning) return
        drawn.clear()
        display = null
        save(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("bingo", Context.MODE_PRIVATE)
}

@Composable
fun BingoScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pop = remember { Animatable(1f) }
    var confirmReset by remember { mutableStateOf(false) }
    remember { BingoMachine.load(context); true }
    val m = BingoMachine

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MiniPlayer() }
        item { ScreenTitle("🎱 ビンゴマシン", "1〜75の数字抽選。演出つきで出た番号を管理します") }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !m.shortFx,
                    onClick = { m.setShortFx(context, false) },
                    label = { Text("通常演出", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BingoAccent,
                        selectedLabelColor = Color.Black,
                        labelColor = Color.White,
                    ),
                )
                FilterChip(
                    selected = m.shortFx,
                    onClick = { m.setShortFx(context, true) },
                    label = { Text("短縮演出", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BingoAccent,
                        selectedLabelColor = Color.Black,
                        labelColor = Color.White,
                    ),
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        if (!m.spinning) scope.launch {
                            m.playSfxOnly(context, haptic::performHapticFeedback)
                        }
                    },
                    enabled = !m.spinning,
                    modifier = Modifier.height(40.dp),
                ) { Text("🔊 音だけ", fontSize = 13.sp) }
            }
        }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(CardBg, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("NOW", color = Sub, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .size(140.dp)
                        .scale(pop.value)
                        .background(BingoAccent.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val n = m.display
                    if (n == null) {
                        Text("—", color = Sub, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(letterOf(n), color = BingoAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("$n", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (m.remaining() == 0) "すべて抽選済み" else "残り ${m.remaining()} / 75",
                    color = Sub, fontSize = 13.sp,
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!m.spinning) scope.launch {
                            m.draw(context, haptic::performHapticFeedback, pop)
                        }
                    },
                    enabled = !m.spinning && m.remaining() > 0,
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BingoAccent, contentColor = Color.Black),
                ) {
                    Text(if (m.spinning) "抽選中…" else "🎲 抽選", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                OutlinedButton(
                    onClick = { m.undo(context) },
                    enabled = !m.spinning && m.drawn.isNotEmpty(),
                    modifier = Modifier.height(52.dp),
                ) { Text("戻す") }
                OutlinedButton(
                    onClick = { confirmReset = true },
                    enabled = !m.spinning && m.drawn.isNotEmpty(),
                    modifier = Modifier.height(52.dp),
                ) { Text("リセット") }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { m.toggleHistory(context) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (m.historyExpanded) "▼" else "▶",
                    color = BingoAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "履歴（新しい順）${if (m.drawn.isNotEmpty()) " · ${m.drawn.size}件" else ""}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
            AnimatedVisibility(visible = m.historyExpanded) {
                Column {
                    if (m.drawn.isEmpty()) {
                        Text("まだ数字は出ていません", color = Sub, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        HistoryFlow(m.drawn)
                    }
                }
            }
        }
        item {
            Text("列ごと", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Letters.forEachIndexed { i, letter ->
                    val lo = i * 15 + 1
                    val hi = lo + 14
                    val nums = m.drawn.filter { it in lo..hi }.sorted()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(CardBg, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(letter, color = BingoAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.width(28.dp))
                        Text(
                            if (nums.isEmpty()) "—" else nums.joinToString("  "),
                            color = Sub, fontSize = 13.sp, modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("リセットしますか？") },
            text = { Text("出た番号の履歴がすべて消えます。") },
            confirmButton = {
                TextButton(onClick = { BingoMachine.reset(context); confirmReset = false }) { Text("リセット") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("キャンセル") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryFlow(drawn: List<Int>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        drawn.forEach { n ->
            Box(
                Modifier
                    .background(BingoAccent.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("${letterOf(n)}-$n", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
    }
}
