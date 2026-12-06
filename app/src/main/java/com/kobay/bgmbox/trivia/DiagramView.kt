package com.kobay.bgmbox.trivia

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.exp
import kotlin.math.min

private val Paper = Color(0xFFF7F1E6)
private val Ink = Color(0xFF1C2430)
private val InkMuted = Color(0xFF5A6570)
private val Rule = Color(0xFFB8C0C8)
private val BoxStroke = Color(0xFF2F3A45)
private val StepFill = Color(0xFF2B4C7E)
private val Copper = Color(0xFFC47A3A)
private val GreenSoldermask = Color(0xFF2E7D4F)
private val Silicon = Color(0xFF5B7C99)
private val GateBlue = Color(0xFF3D6FA8)
private val ChannelPink = Color(0xFFE8A0A0)
private val CaptionBg = Color(0xFFEEE6D8)
private val LayerFills = listOf(
    Color(0xFFE8F1FB), Color(0xFFE7F6EE), Color(0xFFFFF3E0),
    Color(0xFFF3E8FF), Color(0xFFFFEBEE), Color(0xFFE0F7FA),
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun DiagramView(spec: DiagramSpec, accent: Color = StepFill, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Paper, RoundedCornerShape(4.dp))
            .border(1.dp, Rule, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text("図  ${spec.title}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 10.dp), thickness = 1.dp, color = Rule)

        when (spec.kind) {
            DiagramKind.FORMULA -> FormulaBoard(spec)
            DiagramKind.WAVE -> EyeOrWave(spec)
            DiagramKind.MEMORY -> MemoryPyramid(spec)
            DiagramKind.PCB -> PcbCrossSection(spec)
            DiagramKind.TRANSISTOR -> TransistorCut(spec)
            DiagramKind.PACKAGE -> PackageCut(spec)
            DiagramKind.BLOCK -> BlockDiagram(spec)
            DiagramKind.FLOW, DiagramKind.STACK -> FlowOrStack(spec, stack = spec.kind == DiagramKind.STACK)
            DiagramKind.CIRCUIT -> CircuitSchematic(spec)
            DiagramKind.BUS -> BusTopology(spec)
        }

        if (spec.caption.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(CaptionBg, RoundedCornerShape(2.dp))
                    .border(1.dp, Rule, RoundedCornerShape(2.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text("注) ${spec.caption}", color = InkMuted, fontSize = 11.sp, lineHeight = 16.sp, fontFamily = FontFamily.Serif)
            }
        }
    }
}

/** 教科書の公式枠：主式＋補助ラベル。 */
@Composable
private fun FormulaBoard(spec: DiagramSpec) {
    val main = spec.nodes.getOrElse(0) { "V = I R" }
    val sub = spec.nodes.drop(1)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(2.dp))
            .border(2.dp, BoxStroke, RoundedCornerShape(2.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(main, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            sub.forEach {
                Text(it, color = InkMuted, fontSize = 13.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** アイダイアグラム／RC過渡など、論文・計測で見る波形図。 */
@Composable
private fun EyeOrWave(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val mode = spec.nodes.firstOrNull()?.lowercase().orEmpty()
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        // 軸
        drawLine(Rule, Offset(36f, 16f), Offset(36f, size.height - 28f), 2f)
        drawLine(Rule, Offset(36f, size.height - 28f), Offset(size.width - 12f, size.height - 28f), 2f)
        if (mode.contains("rc") || mode.contains("過渡")) {
            // 充電曲線
            val path = Path()
            val x0 = 40f
            val y0 = size.height - 32f
            val w = size.width - 60f
            val h = size.height - 56f
            path.moveTo(x0, y0)
            for (i in 0..40) {
                val t = i / 40f
                val y = y0 - h * (1f - exp(-3.2f * t)).toFloat()
                path.lineTo(x0 + w * t, y)
            }
            drawPath(path, StepFill, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            val tau = tm.measure("≈ τ", TextStyle(color = StepFill, fontSize = 12.sp, fontFamily = FontFamily.Serif))
            drawText(tau, topLeft = Offset(x0 + w * 0.32f, y0 - h * 0.55f))
            val v = tm.measure("V", TextStyle(color = InkMuted, fontSize = 11.sp))
            drawText(v, topLeft = Offset(8f, 12f))
            val tlab = tm.measure("t", TextStyle(color = InkMuted, fontSize = 11.sp))
            drawText(tlab, topLeft = Offset(size.width - 22f, size.height - 24f))
        } else {
            // アイダイアグラム（重ね波形の「目」）
            val cx = size.width * 0.52f
            val cy = size.height * 0.48f
            val eye = Path().apply {
                moveTo(cx - 70f, cy)
                cubicTo(cx - 40f, cy - 42f, cx + 40f, cy - 42f, cx + 70f, cy)
                cubicTo(cx + 40f, cy + 42f, cx - 40f, cy + 42f, cx - 70f, cy)
                close()
            }
            drawPath(eye, Color(0xFFDCE8F5))
            drawPath(eye, StepFill, style = Stroke(3f))
            // 上下のトレース群
            for (k in -2..2) {
                val yOff = k * 10f
                val p = Path().apply {
                    moveTo(50f, cy - 48f + yOff)
                    cubicTo(cx - 30f, cy - 48f + yOff, cx - 30f, cy + yOff * 0.2f, cx, cy + yOff * 0.15f)
                    cubicTo(cx + 30f, cy + yOff * 0.2f, cx + 30f, cy + 48f + yOff, size.width - 24f, cy + 48f + yOff)
                }
                drawPath(p, Ink.copy(alpha = 0.35f), style = Stroke(1.6f))
            }
            val open = tm.measure("開口", TextStyle(color = StepFill, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            drawText(open, topLeft = Offset(cx - open.size.width / 2f, cy - open.size.height / 2f))
        }
    }
    val tip = spec.nodes.getOrNull(1)
    if (!tip.isNullOrBlank()) {
        Text(tip, color = InkMuted, fontSize = 11.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun FlowOrStack(spec: DiagramSpec, stack: Boolean) {
    spec.nodes.forEachIndexed { i, label ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!stack) {
                Box(
                    Modifier.size(26.dp).background(StepFill, CircleShape).border(1.dp, BoxStroke, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
            }
            Box(
                Modifier
                    .weight(1f)
                    .background(LayerFills[i % LayerFills.size], RoundedCornerShape(2.dp))
                    .border(1.5.dp, BoxStroke, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
            }
        }
        if (i < spec.nodes.lastIndex) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(if (stack) 0.dp else 26.dp).height(28.dp)) {
                    if (!stack) {
                        val cx = size.width / 2f
                        drawLine(StepFill, Offset(cx, 2f), Offset(cx, size.height - 10f), 3f, StrokeCap.Round)
                        val tip = Path().apply {
                            moveTo(cx, size.height - 2f)
                            lineTo(cx - 7f, size.height - 12f)
                            lineTo(cx + 7f, size.height - 12f)
                            close()
                        }
                        drawPath(tip, StepFill)
                    }
                }
                val edge = spec.edgeLabels.getOrNull(i).orEmpty()
                if (edge.isNotBlank()) {
                    Text(edge, Modifier.padding(start = 10.dp), color = StepFill, fontSize = 11.sp, fontFamily = FontFamily.Serif)
                } else if (stack) {
                    Text("↕", Modifier.padding(start = 8.dp), color = StepFill, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun MemoryPyramid(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val labels = spec.nodes.ifEmpty { listOf("レジスタ", "L1/L2キャッシュ", "DRAM", "SSD/ストレージ") }
    Canvas(Modifier.fillMaxWidth().height(168.dp)) {
        val n = labels.size
        val topW = size.width * 0.28f
        val botW = size.width * 0.92f
        val h = size.height / n
        for (i in 0 until n) {
            val w = topW + (botW - topW) * ((i + 1f) / n)
            val left = (size.width - w) / 2f
            val top = i * h + 4f
            drawRoundRect(LayerFills[i % LayerFills.size], Offset(left, top), Size(w, h - 8f), CornerRadius(6f, 6f))
            drawRoundRect(BoxStroke, Offset(left, top), Size(w, h - 8f), CornerRadius(6f, 6f), style = Stroke(2.5f))
            val layout = tm.measure(labels[i], TextStyle(color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            drawText(layout, topLeft = Offset(size.width / 2f - layout.size.width / 2f, top + (h - 8f) / 2f - layout.size.height / 2f))
        }
    }
    Text("↑ 速い・狭い　　↓ 遅い・広い", color = InkMuted, fontSize = 11.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 4.dp))
}

/** 教科書のトランジスタ断面：FinFET → GAA の比較。 */
@Composable
private fun TransistorCut(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val labels = spec.nodes.ifEmpty { listOf("FinFET", "GAA") }
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        fun fin(x: Float, title: String) {
            // 基板
            drawRect(Silicon, Offset(x, size.height * 0.72f), Size(110f, 22f))
            // フィン／チャネル
            drawRect(ChannelPink, Offset(x + 40f, size.height * 0.42f), Size(28f, size.height * 0.30f))
            // ゲート（FinFETは三方、GAAは囲む）
            if (title.contains("GAA", true)) {
                drawRoundRect(GateBlue, Offset(x + 28f, size.height * 0.38f), Size(52f, size.height * 0.38f), CornerRadius(8f, 8f), style = Stroke(10f))
            } else {
                drawRect(GateBlue, Offset(x + 28f, size.height * 0.38f), Size(10f, size.height * 0.34f))
                drawRect(GateBlue, Offset(x + 70f, size.height * 0.38f), Size(10f, size.height * 0.34f))
                drawRect(GateBlue, Offset(x + 28f, size.height * 0.34f), Size(52f, 12f))
            }
            val layout = tm.measure(title, TextStyle(color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            drawText(layout, topLeft = Offset(x + 55f - layout.size.width / 2f, size.height * 0.88f))
        }
        fin(size.width * 0.08f, labels.getOrElse(0) { "FinFET" })
        fin(size.width * 0.55f, labels.getOrElse(1) { "GAA" })
        val arrow = tm.measure("→", TextStyle(color = StepFill, fontSize = 22.sp, fontWeight = FontWeight.Bold))
        drawText(arrow, topLeft = Offset(size.width * 0.46f, size.height * 0.45f))
    }
}

/** パッケージ断面：ロジック＋縦積みHBM。 */
@Composable
private fun PackageCut(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val layers = spec.nodes.ifEmpty { listOf("HBM", "インターポーザ", "ロジックSoC", "パッケージ基板") }
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val left = size.width * 0.12f
        val w = size.width * 0.50f
        val hbmH = 16f
        // HBM スタック（上）
        val stackN = min(4, layers.size.coerceAtLeast(1))
        for (i in 0 until stackN) {
            val top = 12f + i * (hbmH + 3f)
            drawRect(if (i % 2 == 0) Color(0xFFB9D4F0) else Color(0xFF9FC0E4), Offset(left + 18f, top), Size(w * 0.55f, hbmH))
            drawRect(BoxStroke, Offset(left + 18f, top), Size(w * 0.55f, hbmH), style = Stroke(1.5f))
        }
        val hbmTop = 12f + stackN * (hbmH + 3f) + 6f
        // インターポーザ
        drawRect(Color(0xFFD7CCB8), Offset(left, hbmTop), Size(w, 18f))
        drawRect(BoxStroke, Offset(left, hbmTop), Size(w, 18f), style = Stroke(2f))
        // SoC
        drawRect(Silicon, Offset(left + 8f, hbmTop + 26f), Size(w * 0.7f, 34f))
        drawRect(BoxStroke, Offset(left + 8f, hbmTop + 26f), Size(w * 0.7f, 34f), style = Stroke(2f))
        // 基板
        drawRect(GreenSoldermask, Offset(left - 10f, hbmTop + 68f), Size(w + 40f, 22f))
        drawRect(BoxStroke, Offset(left - 10f, hbmTop + 68f), Size(w + 40f, 22f), style = Stroke(2f))
        // ラベル
        val lx = left + w + 16f
        layers.take(4).forEachIndexed { i, name ->
            val layout = tm.measure(name, TextStyle(color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Medium))
            drawText(layout, topLeft = Offset(lx, 18f + i * 28f))
        }
    }
}

/** 横並びブロック図（記事のアーキテクチャ図）。 */
@Composable
private fun BlockDiagram(spec: DiagramSpec) {
    val nodes = spec.nodes.ifEmpty { listOf("A", "B", "C") }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        nodes.forEachIndexed { i, name ->
            Box(
                Modifier
                    .weight(1f)
                    .background(LayerFills[i % LayerFills.size], RoundedCornerShape(4.dp))
                    .border(1.5.dp, BoxStroke, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            if (i < nodes.lastIndex) {
                val edge = spec.edgeLabels.getOrNull(i).orEmpty()
                Column(Modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("→", color = StepFill, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (edge.isNotBlank()) Text(edge, color = StepFill, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun CircuitSchematic(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val tags = spec.nodes.ifEmpty { listOf("Vcc", "R", "C", "GND") }
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val y = size.height * 0.45f
        val x0 = size.width * 0.08f
        val x1 = size.width * 0.92f
        drawLine(Ink, Offset(x0, y - 40f), Offset(x1, y - 40f), 3f)
        drawLine(Ink, Offset(x0, y + 48f), Offset(x1, y + 48f), 3f)
        val rx = size.width * 0.28f
        drawLine(Ink, Offset(rx, y - 40f), Offset(rx, y - 18f), 3f)
        val zig = Path().apply {
            moveTo(rx, y - 18f)
            lineTo(rx + 10f, y - 10f)
            lineTo(rx - 10f, y - 2f)
            lineTo(rx + 10f, y + 6f)
            lineTo(rx - 10f, y + 14f)
            lineTo(rx, y + 20f)
        }
        drawPath(zig, Ink, style = Stroke(width = 3f))
        drawLine(Ink, Offset(rx, y + 20f), Offset(rx, y + 48f), 3f)
        val cx = size.width * 0.55f
        drawLine(Ink, Offset(cx, y - 40f), Offset(cx, y - 8f), 3f)
        drawLine(Ink, Offset(cx - 14f, y - 8f), Offset(cx + 14f, y - 8f), 4f)
        drawLine(Ink, Offset(cx - 14f, y + 4f), Offset(cx + 14f, y + 4f), 4f)
        drawLine(Ink, Offset(cx, y + 4f), Offset(cx, y + 48f), 3f)
        val mx = size.width * 0.78f
        drawLine(Ink, Offset(mx, y - 40f), Offset(mx, y - 12f), 3f)
        drawLine(Ink, Offset(mx - 16f, y - 12f), Offset(mx + 8f, y - 12f), 3f)
        drawLine(Ink, Offset(mx - 16f, y), Offset(mx + 8f, y), 3f)
        drawLine(Ink, Offset(mx - 16f, y + 12f), Offset(mx + 8f, y + 12f), 3f)
        drawLine(Ink, Offset(mx - 22f, y - 16f), Offset(mx - 22f, y + 16f), 3f)
        drawLine(Ink, Offset(mx - 34f, y), Offset(mx - 22f, y), 3f)
        drawLine(Ink, Offset(mx, y + 12f), Offset(mx, y + 48f), 3f)
        fun label(text: String, x: Float, yy: Float) {
            val layout = tm.measure(text, TextStyle(color = StepFill, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            drawText(layout, topLeft = Offset(x - layout.size.width / 2f, yy))
        }
        label(tags.getOrElse(0) { "Vcc" }, size.width * 0.12f, y - 62f)
        label(tags.getOrElse(1) { "R" }, rx, y + 54f)
        label(tags.getOrElse(2) { "C" }, cx, y + 54f)
        label(tags.getOrElse(3) { "MOS" }, mx, y + 54f)
        label("GND", size.width * 0.12f, y + 54f)
    }
}

@Composable
private fun PcbCrossSection(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val layers = spec.nodes.ifEmpty { listOf("ソルダーマスク", "銅箔(Signal)", "誘電体(FR-4)", "銅箔(GND/PWR)", "ソルダーマスク") }
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val colors = listOf(GreenSoldermask, Copper, Color(0xFFD7CCB8), Copper, GreenSoldermask)
        val h = (size.height - 16f) / layers.size
        layers.forEachIndexed { i, name ->
            val top = 8f + i * h
            val fill = colors.getOrElse(i) { Silicon }
            drawRect(fill, Offset(size.width * 0.08f, top), Size(size.width * 0.55f, h - 3f))
            drawRect(BoxStroke, Offset(size.width * 0.08f, top), Size(size.width * 0.55f, h - 3f), style = Stroke(2f))
            if (i == 0) {
                drawLine(Silicon, Offset(size.width * 0.35f, 8f), Offset(size.width * 0.35f, size.height - 8f), 5f)
            }
            val layout = tm.measure(name, TextStyle(color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Medium))
            drawText(layout, topLeft = Offset(size.width * 0.66f, top + (h - 3f) / 2f - layout.size.height / 2f))
        }
    }
}

@Composable
private fun BusTopology(spec: DiagramSpec) {
    val tm = rememberTextMeasurer()
    val nodes = spec.nodes.ifEmpty { listOf("MCU", "PHY", "Sensor", "ECU") }
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val busY = size.height * 0.55f
        drawLine(Copper, Offset(size.width * 0.06f, busY), Offset(size.width * 0.94f, busY), 5f)
        val n = nodes.size
        nodes.forEachIndexed { i, name ->
            val x = size.width * (0.15f + 0.7f * i / (n - 1).coerceAtLeast(1))
            drawLine(Ink, Offset(x, busY), Offset(x, busY - 36f), 3f)
            drawRoundRect(LayerFills[i % LayerFills.size], Offset(x - 36f, busY - 70f), Size(72f, 34f), CornerRadius(4f, 4f))
            drawRoundRect(BoxStroke, Offset(x - 36f, busY - 70f), Size(72f, 34f), CornerRadius(4f, 4f), style = Stroke(2.5f))
            val layout = tm.measure(name, TextStyle(color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            drawText(layout, topLeft = Offset(x - layout.size.width / 2f, busY - 70f + 17f - layout.size.height / 2f))
        }
        val bus = tm.measure("共有バス / 差動ペア", TextStyle(color = StepFill, fontSize = 11.sp))
        drawText(bus, topLeft = Offset(size.width / 2f - bus.size.width / 2f, busY + 14f))
    }
}
