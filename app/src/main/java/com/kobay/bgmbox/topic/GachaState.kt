package com.kobay.bgmbox.topic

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** ジャンル選択と抽選結果。タブを切り替えても残るようにアプリ側で1つだけ持つ。 */
class GachaState(
    private val prefsName: String,
    val all: List<Genre>,
    private val defaults: List<String>,
) {
    val gacha = TopicGacha()
    val selected = mutableStateListOf<String>()
    var current by mutableStateOf<Topic?>(null)
    var rolling by mutableStateOf(false)
    val history = mutableStateListOf<Topic>()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val saved = prefs(context).getString("genres", null)
        selected += saved?.split(",")?.filter { id -> all.any { it.id == id } } ?: defaults
    }

    fun toggle(context: Context, id: String) {
        if (id in selected) {
            if (selected.size > 1) selected -= id
        } else {
            selected += id
        }
        prefs(context).edit().putString("genres", selected.joinToString(",")).apply()
    }

    /** ボツにした文など、今後出さないもの。 */
    var excluded: Set<String> = emptySet()

    fun genres() = selected.mapNotNull { id -> all.firstOrNull { it.id == id } }.map { g ->
        if (excluded.isEmpty()) g
        else Genre(g.id, g.label, g.emoji, g.topics.filter { it !in excluded })
    }

    fun remaining() = gacha.remaining(genres())

    /** スロットのように候補を流してから、本物のお題で止める。 */
    suspend fun spin(
        haptic: (HapticFeedbackType) -> Unit, pop: Animatable<Float, *>, scope: CoroutineScope, steps: Int = 14,
    ) {
        if (rolling) return
        val genres = genres()
        rolling = true
        var wait = 35L
        repeat(steps) {
            current = gacha.peek(genres)
            haptic(HapticFeedbackType.TextHandleMove)
            delay(wait)
            wait = (wait * 1.18).toLong()
        }
        val result = gacha.draw(genres)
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

    private fun prefs(context: Context) = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
}
