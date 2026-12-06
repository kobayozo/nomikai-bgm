package com.kobay.bgmbox.trivia

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.kobay.bgmbox.topic.RollButton
import kotlinx.coroutines.launch

private val Lemon = Color(0xFFFFD54F)
private val Session = TriviaSession()

private object Favorites {
    val list = mutableStateListOf<DrawnTrivia>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val savedIds = prefs(context).getString("favorite_ids", null)
        val ids = if (savedIds != null) {
            savedIds.lines().filter { it.isNotBlank() }
        } else {
            prefs(context).getString("favorites", "")!!.lines().filter { it.isNotBlank() }.mapNotNull { line ->
                Trivia.entries.firstOrNull { it.general == line || it.paper == line }?.id
            }
        }
        for (id in ids) {
            val e = Trivia.entries.firstOrNull { it.id == id } ?: continue
            val g = Trivia.genre(e.genreId) ?: continue
            val level = if (e.has(TriviaLevel.PAPER)) TriviaLevel.PAPER else TriviaLevel.GENERAL
            list += DrawnTrivia(e, g, if (e.has(TriviaLevel.GENERAL)) TriviaLevel.GENERAL else level)
        }
    }

    fun contains(d: DrawnTrivia) = list.any { it.entry.id == d.entry.id }

    fun toggle(context: Context, d: DrawnTrivia) {
        if (contains(d)) list.removeAll { it.entry.id == d.entry.id } else list.add(0, d)
        prefs(context).edit().putString("favorite_ids", list.joinToString("\n") { it.entry.id }).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("trivia", Context.MODE_PRIVATE)
}

@Composable
fun TriviaScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val st = Session
    remember { st.load(context); Favorites.load(context); true }
    val pop = remember { Animatable(1f) }
    var glossaryTerm by remember { mutableStateOf<String?>(null) }
    val roll: () -> Unit = {
        if (!st.rolling) scope.launch { st.spin(haptic::performHapticFeedback, pop, this) }
    }
    val current = st.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MiniPlayer() }
        item { ScreenTitle("💡 豆知識", "同じジャンルで一般／論文を切替。図解と用語タップで深掘り") }
        item {
            LevelChips(st.selectedLevels, Lemon) { st.toggleLevel(context, it) }
        }
        item {
            GenreFlow(Trivia.genres, st.selectedGenres, Lemon) { st.toggleGenre(context, it) }
        }
        item {
            TriviaCard(
                current = current,
                rolling = st.rolling,
                scale = pop.value,
                onClick = roll,
                favorite = current != null && Favorites.contains(current),
                onFavorite = { current?.let { Favorites.toggle(context, it) } },
                onTerm = { glossaryTerm = it },
            )
        }
        item {
            RollButton(if (current == null) "💡 豆知識を見る" else "💡 次の豆知識", !st.rolling, Lemon, roll)
            Text(
                "残り ${st.remaining()} 件 · ☆ でお気に入り",
                Modifier.fillMaxWidth().padding(top = 6.dp),
                color = Sub, fontSize = 11.sp, textAlign = TextAlign.Center,
            )
        }
        if (st.history.size > 1) {
            item { SubTitle("さっきの豆知識") }
            items(st.history.drop(1)) { h -> TriviaRow(h) { glossaryTerm = it } }
        }
        if (Favorites.list.isNotEmpty()) {
            item { SubTitle("⭐ お気に入り (${Favorites.list.size})") }
            items(Favorites.list, key = { "fav:" + it.entry.id }) { f -> TriviaRow(f) { glossaryTerm = it } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    glossaryTerm?.let { term ->
        AlertDialog(
            onDismissRequest = { glossaryTerm = null },
            title = { Text(term) },
            text = {
                Text(Glossary.explain(term) ?: "解説がまだありません。", color = Sub, fontSize = 14.sp, lineHeight = 20.sp)
            },
            confirmButton = {
                TextButton(onClick = { glossaryTerm = null }) { Text("閉じる") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LevelChips(selected: List<TriviaLevel>, color: Color, onToggle: (TriviaLevel) -> Unit) {
    val options = listOf(TriviaLevel.GENERAL to "一般レベル", TriviaLevel.PAPER to "最新論文レベル")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (level, label) ->
            FilterChip(
                selected = level in selected,
                onClick = { onToggle(level) },
                label = { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                colors = chipColors(color),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreFlow(genres: List<TriviaGenre>, selected: List<String>, color: Color, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        genres.forEach { g ->
            FilterChip(
                selected = g.id in selected,
                onClick = { onToggle(g.id) },
                label = { Text("${g.emoji} ${g.label}", fontSize = 13.sp) },
                colors = chipColors(color),
            )
        }
    }
}

@Composable
private fun chipColors(color: Color) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = color,
    selectedLabelColor = Color.Black,
    labelColor = Color.White,
)

@Composable
private fun TriviaCard(
    current: DrawnTrivia?,
    rolling: Boolean,
    scale: Float,
    onClick: () -> Unit,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onTerm: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .scale(scale)
            .background(CardBg, RoundedCornerShape(16.dp))
            .clickable(enabled = !rolling, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (current == null) {
            Text("ボタンを押すと豆知識が出ます", color = Sub, fontSize = 16.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            return
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${current.genre.emoji} ${current.genre.label}", color = Lemon, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                if (current.level == TriviaLevel.PAPER) "論文" else "一般",
                color = Color.Black,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Lemon, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Text(
                if (favorite) "★" else "☆",
                Modifier.clickable(onClick = onFavorite).padding(horizontal = 10.dp),
                color = if (favorite) Lemon else Sub,
                fontSize = 22.sp,
            )
        }
        Text(current.text, color = Color.White, fontSize = 17.sp, lineHeight = 26.sp)
        if (current.conclusion.isNotBlank()) {
            Text(
                "結論: ${current.conclusion}",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
            )
        }
        current.entry.diagram?.let { DiagramView(it, Lemon) }
        if (current.entry.terms.isNotEmpty()) {
            Text("用語ヒント（タップで解説）", color = Sub, fontSize = 11.sp)
            FlowRowTerms(current.entry.terms, onTerm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowTerms(terms: List<String>, onTerm: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        terms.forEach { t ->
            Text(
                t,
                Modifier
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    .clickable { onTerm(t) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                color = Lemon,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun SubTitle(text: String) {
    Text(text, Modifier.padding(top = 8.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun TriviaRow(d: DrawnTrivia, onTerm: (String) -> Unit) {
    val context = LocalContext.current
    val fav = Favorites.contains(d)
    Row(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(12.dp)).padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(d.genre.emoji, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(d.text, color = Sub, fontSize = 13.sp, lineHeight = 19.sp)
            if (d.conclusion.isNotBlank()) {
                Text("結論: ${d.conclusion}", color = Sub.copy(alpha = 0.85f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (d.entry.terms.isNotEmpty()) {
                FlowRowTerms(d.entry.terms, onTerm)
            }
        }
        Text(
            if (fav) "★" else "☆",
            Modifier.clickable { Favorites.toggle(context, d) }.padding(horizontal = 14.dp),
            color = if (fav) Lemon else Sub,
            fontSize = 20.sp,
        )
    }
}
