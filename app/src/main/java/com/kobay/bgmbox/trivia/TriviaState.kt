package com.kobay.bgmbox.trivia

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.random.Random

class TriviaGacha(private val rnd: Random = Random.Default) {
    private val drawn = HashSet<String>()

    private fun pool(genreIds: Set<String>, levels: Set<TriviaLevel>): List<DrawnTrivia> {
        return Trivia.entries.flatMap { e ->
            if (e.genreId !in genreIds) return@flatMap emptyList()
            val genre = Trivia.genre(e.genreId) ?: return@flatMap emptyList()
            levels.filter { e.has(it) }.map { DrawnTrivia(e, genre, it) }
        }
    }

    private fun key(d: DrawnTrivia) = "${d.entry.id}:${d.level.name}"

    fun draw(genreIds: Set<String>, levels: Set<TriviaLevel>): DrawnTrivia? {
        val all = pool(genreIds, levels)
        if (all.isEmpty()) return null
        var candidates = all.filter { key(it) !in drawn }
        if (candidates.isEmpty()) {
            all.forEach { drawn -= key(it) }
            candidates = all
        }
        val t = candidates.random(rnd)
        drawn += key(t)
        return t
    }

    fun remaining(genreIds: Set<String>, levels: Set<TriviaLevel>): Int {
        val all = pool(genreIds, levels)
        return all.count { key(it) !in drawn }.coerceAtLeast(0).let { if (it == 0 && all.isNotEmpty()) all.size else it }
    }
}

class TriviaSession {
    private val gacha = TriviaGacha()
    val selectedGenres = mutableStateListOf<String>()
    val selectedLevels = mutableStateListOf<TriviaLevel>()
    var current by mutableStateOf<DrawnTrivia?>(null)
    var rolling by mutableStateOf(false)
    val history = mutableStateListOf<DrawnTrivia>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = prefs(context)
        val genres = prefs.getString("genres", null)
            ?.split(",")
            ?.filter { id -> Trivia.genres.any { it.id == id } }
        selectedGenres += genres?.ifEmpty { null } ?: Trivia.genres.map { it.id }
        val tiers = prefs.getString("levels", null)
            ?.split(",")
            ?.mapNotNull { runCatching { TriviaLevel.valueOf(it) }.getOrNull() }
        selectedLevels += tiers?.ifEmpty { null } ?: listOf(TriviaLevel.GENERAL)
    }

    fun toggleGenre(context: Context, id: String) {
        if (id in selectedGenres) {
            if (selectedGenres.size > 1) selectedGenres -= id
        } else selectedGenres += id
        save(context)
    }

    fun toggleLevel(context: Context, level: TriviaLevel) {
        if (level in selectedLevels) {
            if (selectedLevels.size > 1) selectedLevels -= level
        } else selectedLevels += level
        save(context)
    }

    fun remaining() = gacha.remaining(selectedGenres.toSet(), selectedLevels.toSet())

    /** ルーレットなし。次の豆知識をすぐ出す。 */
    suspend fun spin(
        haptic: (HapticFeedbackType) -> Unit,
        pop: Animatable<Float, *>,
        scope: CoroutineScope,
    ) {
        if (rolling) return
        rolling = true
        val result = gacha.draw(selectedGenres.toSet(), selectedLevels.toSet())
        current = result
        rolling = false
        if (result != null) {
            history.add(0, result)
            while (history.size > 6) history.removeAt(history.lastIndex)
        }
        haptic(HapticFeedbackType.LongPress)
        scope.launch {
            pop.snapTo(0.92f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    private fun save(context: Context) {
        prefs(context).edit()
            .putString("genres", selectedGenres.joinToString(","))
            .putString("levels", selectedLevels.joinToString(",") { it.name })
            .apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("trivia", Context.MODE_PRIVATE)
}
