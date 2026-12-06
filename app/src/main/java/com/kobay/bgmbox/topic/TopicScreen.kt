package com.kobay.bgmbox.topic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.kobay.bgmbox.Coral
import com.kobay.bgmbox.GenreChips
import com.kobay.bgmbox.MiniPlayer
import com.kobay.bgmbox.ScreenTitle
import com.kobay.bgmbox.Sub
import kotlinx.coroutines.launch

private val TopicState = GachaState("topic", Topics.genres, listOf("basic", "ifs", "food"))

@Composable
fun TopicScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val st = TopicState
    remember { st.load(context); true }
    val pop = remember { Animatable(1f) }

    val roll: () -> Unit = {
        if (!st.rolling) scope.launch { st.spin(haptic::performHapticFeedback, pop, this) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MiniPlayer() }
        item { ScreenTitle("🎲 話題ガチャ", "会話が途切れたら回してみよう") }
        item { GenreChips(st.all, st.selected, Coral) { st.toggle(context, it) } }
        item { TopicCard(st.current, st.rolling, pop.value, Coral, "ガチャを回すとお題が出ます", onClick = roll) }
        item {
            RollButton(if (st.current == null) "🎲 ガチャを回す" else "🎲 次のお題", !st.rolling, Coral, roll)
            Text(
                "答えにくいお題はパスでOK · 残り${st.remaining()}問",
                Modifier.fillMaxWidth().padding(top = 6.dp),
                color = Sub, fontSize = 11.sp, textAlign = TextAlign.Center,
            )
        }
        if (st.history.size > 1) {
            item {
                Text("さっきのお題", Modifier.padding(top = 8.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            items(st.history.drop(1)) { h ->
                Row(
                    Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(h.genre.emoji, fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(h.text, color = Sub, fontSize = 14.sp)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
internal fun TopicCard(
    t: Topic?,
    rolling: Boolean,
    scale: Float,
    color: Color,
    placeholder: String,
    textSize: Int = 24,
    favorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    onReject: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp).scale(scale).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(2.dp, color.copy(alpha = if (rolling) 0.4f else 0.9f)),
        shape = RoundedCornerShape(24.dp),
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (t == null) {
                    Text("❓", fontSize = 48.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(placeholder, color = Sub, fontSize = 15.sp)
                } else {
                    Text("${t.genre.emoji} ${t.genre.label}", color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        t.text,
                        color = if (rolling) Color.White.copy(alpha = 0.55f) else Color.White,
                        fontSize = textSize.sp,
                        lineHeight = (textSize * 1.45).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (onFavorite != null && t != null && !rolling) {
                Text(
                    if (favorite) "★" else "☆",
                    Modifier.align(Alignment.TopEnd).clickable(onClick = onFavorite).padding(horizontal = 16.dp, vertical = 10.dp),
                    color = if (favorite) color else Sub,
                    fontSize = 28.sp,
                )
            }
            if (onReject != null && t != null && !rolling) {
                Text(
                    "ボツ",
                    Modifier.align(Alignment.TopStart).clickable(onClick = onReject).padding(horizontal = 14.dp, vertical = 12.dp),
                    color = Sub, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun RollButton(label: String, enabled: Boolean, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(60.dp),
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.Black),
    ) {
        Text(label, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}
