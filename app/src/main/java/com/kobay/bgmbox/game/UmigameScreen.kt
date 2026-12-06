package com.kobay.bgmbox.game

import android.content.Context
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobay.bgmbox.Amber
import com.kobay.bgmbox.CardBg
import com.kobay.bgmbox.MiniPlayer
import com.kobay.bgmbox.ScreenTitle
import com.kobay.bgmbox.Sea
import com.kobay.bgmbox.Sub
import com.kobay.bgmbox.topic.RollButton
import kotlinx.coroutines.delay

private object UmigameState {
    var open by mutableStateOf<Puzzle?>(null)
    var hints by mutableIntStateOf(0)
    var answerShown by mutableStateOf(false)
    var startAt by mutableLongStateOf(0L)
    var resultSec by mutableStateOf<Int?>(null)
    var gaveUp by mutableStateOf(false)
    val solved = mutableStateListOf<String>()
    val favorites = mutableStateListOf<String>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val ids = Puzzles.all.map { it.id }.toSet()
        solved += prefs(context).getStringSet("solved", emptySet())!!.filter { it in ids }
        favorites += prefs(context).getString("favorites", "")!!.split(",").filter { it in ids }
    }

    fun toggleFavorite(context: Context, id: String) {
        if (id in favorites) favorites -= id else favorites.add(0, id)
        prefs(context).edit().putString("favorites", favorites.joinToString(",")).apply()
    }

    fun start(p: Puzzle) {
        open = p
        hints = 0
        answerShown = false
        startAt = SystemClock.elapsedRealtime()
        resultSec = null
        gaveUp = false
    }

    fun finish(context: Context, solvedIt: Boolean) {
        val p = open ?: return
        resultSec = ((SystemClock.elapsedRealtime() - startAt) / 1000).toInt()
        gaveUp = !solvedIt
        answerShown = true
        if (solvedIt && p.id !in solved) {
            solved += p.id
            prefs(context).edit().putStringSet("solved", solved.toSet()).apply()
        }
    }

    fun randomPuzzle(): Puzzle {
        val fresh = Puzzles.all.filter { it.id !in solved && it.id != open?.id }
        return fresh.ifEmpty { Puzzles.all.filter { it.id != open?.id } }.random()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("umigame", Context.MODE_PRIVATE)
}

private fun stars(level: Int) = "★".repeat(level) + "☆".repeat(3 - level)

private fun mmss(sec: Long) = "%d:%02d".format(sec / 60, sec % 60)

@Composable
fun UmigameScreen() {
    val context = LocalContext.current
    val st = UmigameState
    remember { st.load(context); true }
    val p = st.open
    if (p == null) PuzzleList() else PuzzlePlay(p)
}

@Composable
private fun PuzzleList() {
    val st = UmigameState
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { MiniPlayer() }
        item { ScreenTitle("🐢 ウミガメのスープ", "出題者だけが真相を知っている推理ゲーム") }
        item {
            Text(
                "出題者が問題を読み上げたら、みんなは「はい／いいえ」で答えられる質問を重ねて真相を当てます。" +
                    "出題者は答えを確認してから、質問に「はい・いいえ・関係ありません」で答えてください。",
                color = Sub, fontSize = 12.sp, lineHeight = 17.sp,
            )
        }
        item {
            RollButton("🎲 ランダムで出題", true, Sea) { st.start(st.randomPuzzle()) }
            Text(
                "正解済み ${st.solved.size} / ${Puzzles.all.size} 問 · ランダムはまだ解いていない問題から選びます",
                Modifier.fillMaxWidth().padding(top = 6.dp),
                color = Sub, fontSize = 11.sp,
            )
        }
        val favs = st.favorites.mapNotNull { id -> Puzzles.all.firstOrNull { it.id == id } }
        if (favs.isNotEmpty()) {
            item { ListTitle("♥ お気に入り (${favs.size})") }
            items(favs, key = { "fav:" + it.id }) { pz -> PuzzleRow(pz) }
            item { ListTitle("すべての問題") }
        }
        items(Puzzles.all, key = { it.id }) { pz -> PuzzleRow(pz) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ListTitle(text: String) {
    Text(text, Modifier.padding(top = 6.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun FavoriteStar(id: String, size: Int) {
    val context = LocalContext.current
    val st = UmigameState
    val fav = id in st.favorites
    Text(
        if (fav) "♥" else "♡",
        Modifier.clickable { st.toggleFavorite(context, id) }.padding(horizontal = 10.dp, vertical = 4.dp),
        color = if (fav) Color(0xFFFF6E8A) else Sub,
        fontSize = size.sp,
    )
}

@Composable
private fun PuzzleRow(pz: Puzzle) {
    val st = UmigameState
    val done = pz.id in st.solved
    Row(
        Modifier.fillMaxWidth()
            .background(CardBg, RoundedCornerShape(14.dp))
            .clickable { st.start(pz) }
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (done) "✅" else "🥣", fontSize = 18.sp)
        Spacer(Modifier.width(12.dp))
        Text(pz.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(stars(pz.level), color = Amber, fontSize = 13.sp)
        FavoriteStar(pz.id, 22)
    }
}

@Composable
private fun PuzzlePlay(p: Puzzle) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val st = UmigameState
    var confirmAnswer by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    BackHandler { st.open = null }
    LaunchedEffect(p.id, st.resultSec) {
        while (st.resultSec == null) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val finished = st.resultSec != null
    val elapsed = st.resultSec?.toLong() ?: ((now - st.startAt) / 1000)

    if (confirmAnswer) {
        AlertDialog(
            onDismissRequest = { confirmAnswer = false },
            confirmButton = {
                TextButton(onClick = { st.answerShown = true; confirmAnswer = false }) { Text("見る", color = Sea) }
            },
            dismissButton = { TextButton(onClick = { confirmAnswer = false }) { Text("やめる", color = Sub) } },
            title = { Text("答えを表示します") },
            text = { Text("出題者だけが画面を見てください。") },
            containerColor = CardBg,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { st.open = null }) { Text("← 問題一覧", color = Sub) }
                Spacer(Modifier.weight(1f))
                Text(stars(p.level), color = Amber, fontSize = 14.sp)
                FavoriteStar(p.id, 26)
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(2.dp, Sea.copy(alpha = 0.8f)),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("🥣 ${p.title}", color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(p.question, color = Color.White, fontSize = 20.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text(
                "⏱ ${mmss(elapsed)}",
                Modifier.fillMaxWidth(),
                color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.hints.take(st.hints).forEachIndexed { i, h ->
                    Text(
                        "💡 ヒント${i + 1}：$h",
                        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(12.dp)).padding(12.dp),
                        color = Color.White, fontSize = 14.sp,
                    )
                }
                if (st.hints < p.hints.size && !finished) {
                    OutlinedButton(onClick = { st.hints++ }, modifier = Modifier.fillMaxWidth()) {
                        Text("💡 ヒントを出す（${st.hints + 1}/${p.hints.size}）", color = Color.White)
                    }
                }
            }
        }
        item {
            if (st.answerShown) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Sea.copy(alpha = 0.18f)),
                    border = BorderStroke(1.dp, Sea),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Text("🔓 真相", color = Sea, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(p.answer, color = Color.White, fontSize = 16.sp, lineHeight = 24.sp)
                        if (!finished) {
                            TextButton(onClick = { st.answerShown = false }) { Text("🙈 答えを隠す", color = Sub) }
                        }
                    }
                }
            } else {
                OutlinedButton(onClick = { confirmAnswer = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("🔒 答えを見る（出題者だけ）", color = Sub)
                }
            }
        }
        item {
            if (!finished) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            st.finish(context, solvedIt = true)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        modifier = Modifier.weight(2f).height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Sea, contentColor = Color.Black),
                    ) { Text("🎉 正解が出た！", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { st.finish(context, solvedIt = false) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                    ) { Text("ギブアップ", color = Sub) }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (st.gaveUp) "残念！ 真相は上のとおりでした" else "🎉 正解！",
                        color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    )
                    if (!st.gaveUp) {
                        Text(
                            "ヒント ${st.hints} 個 · ${mmss(elapsed)} で解けました",
                            color = Sub, fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    RollButton("🎲 次の問題", true, Sea) { st.start(st.randomPuzzle()) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}