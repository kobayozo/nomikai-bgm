package com.kobay.bgmbox.trivia

enum class TriviaLevel { GENERAL, PAPER }

/**
 * 図解の種類。
 * 無理に回路／フローへ当てはめず、教科書・解説記事でよく見る図の形を選ぶ。
 */
enum class DiagramKind {
    FORMULA,     // 公式ボード（V=IR, τ=RC など）
    WAVE,        // 波形／アイダイアグラム
    MEMORY,      // メモリ階層ピラミッド
    PCB,         // 基板断面
    TRANSISTOR,  // トランジスタ断面（FinFET/GAA）
    PACKAGE,     // パッケージ断面（HBM など）
    BLOCK,       // ブロック図（横並び／接続）
    STACK,       // 層スタック（AUTOSAR 等）
    FLOW,        // 番号付き手順（本当に手順のときだけ）
    CIRCUIT,     // 素子記号が本質のときだけ
    BUS,         // バス／配線トポロジ
}

data class TriviaGenre(val id: String, val label: String, val emoji: String)

data class DiagramSpec(
    val title: String,
    val kind: DiagramKind = DiagramKind.BLOCK,
    val nodes: List<String> = emptyList(),
    val edgeLabels: List<String> = emptyList(),
    val caption: String = "",
)

data class TriviaEntry(
    val id: String,
    val genreId: String,
    val general: String,
    val generalConclusion: String = "",
    val paper: String? = null,
    val paperConclusion: String? = null,
    val diagram: DiagramSpec? = null,
    val terms: List<String> = emptyList(),
) {
    fun has(level: TriviaLevel) = when (level) {
        TriviaLevel.GENERAL -> general.isNotBlank()
        TriviaLevel.PAPER -> !paper.isNullOrBlank()
    }

    fun body(level: TriviaLevel): String = when (level) {
        TriviaLevel.GENERAL -> general
        TriviaLevel.PAPER -> paper.orEmpty()
    }

    fun conclusion(level: TriviaLevel): String = when (level) {
        TriviaLevel.GENERAL -> generalConclusion
        TriviaLevel.PAPER -> paperConclusion.orEmpty()
    }
}

data class DrawnTrivia(
    val entry: TriviaEntry,
    val genre: TriviaGenre,
    val level: TriviaLevel,
) {
    val text: String get() = entry.body(level)
    val conclusion: String get() = entry.conclusion(level)
}

object Glossary {
    val terms: Map<String, String> = mapOf(
        "DRAM" to "Dynamic RAM。キャパシタに電荷を溜めて記憶する。定期的なリフレッシュが必要。",
        "SRAM" to "Static RAM。フリップフロップで記憶し、リフレッシュ不要。高速だが面積が大きい。",
        "HBM" to "High Bandwidth Memory。DRAMを縦積みして超広帯域にしたAI向けメモリ。",
        "DDR" to "Double Data Rate。クロックの両エッジでデータを送るメモリインタフェース。",
        "PCIe" to "Peripheral Component Interconnect Express。高速シリアルの拡張バス規格。",
        "SerDes" to "Serializer/Deserializer。並列データを高速シリアルに変換する回路。",
        "PHY" to "Physical layer。電気信号とビット列の変換を担うトランシーバ。",
        "Eye diagram" to "アイダイアグラム。多数のビット波形を重ね、開口の大きさで信号品質を見る図。",
        "SI" to "Signal Integrity。反射・クロストーク・損失などによる信号波形の健全性。",
        "PI" to "Power Integrity。電源の電圧変動・ノイズが回路動作に与える影響の健全性。",
        "PDN" to "Power Distribution Network。チップや基板上の電源供給網。",
        "Decap" to "デカップリングコンデンサ。電源ノイズを吸収し、局所的な電荷供給を担う。",
        "EMI" to "Electromagnetic Interference。不要な電磁ノイズの放射・混入。",
        "EMC" to "Electromagnetic Compatibility。電磁的に他機器と共存できること。",
        "PCB" to "Printed Circuit Board。プリント基板。銅箔配線で部品をつなぐ板。",
        "Via" to "ビア。基板の層間をつなぐめっき穴。",
        "Impedance" to "特性インピーダンス。伝送線路の電圧／電流の比。整合が反射を抑える。",
        "Termination" to "終端。線路端に抵抗などを入れて反射を抑える手法。",
        "CMOS" to "Complementary MOS。P型とN型MOSFETを組み合わせた低消費ロジック方式。",
        "FinFET" to "フィン型FET。立体チャネルで短チャネル効果を抑えたトランジスタ。",
        "GAA" to "Gate-All-Around。チャネルをゲートが囲む次世代トランジスタ構造。",
        "NPU" to "Neural Processing Unit。ニューラルネット推論向けの専用演算回路。",
        "SoC" to "System on Chip。CPU・GPU・メモリIFなどを1チップにまとめた半導体。",
        "MCU" to "Microcontroller Unit。周辺を内蔵した組込み向けマイコン。",
        "AUTOSAR" to "車載ソフトの標準アーキテクチャ。ClassicとAdaptiveがある。",
        "BSW" to "Basic Software。AUTOSARでアプリとハードの間に置く共通ソフト群。",
        "MCAL" to "Microcontroller Abstraction Layer。MCU周辺を隠蔽する最下位ドライバ層。",
        "CAN XL" to "最大約20Mbpsの次世代CAN。ペイロード最大2048バイト。",
        "10BASE-T1S" to "1対より線のマルチドロップEthernet。",
        "TSN" to "Time-Sensitive Networking。時刻同期や帯域保証付きEthernet拡張。",
        "PQC" to "Post-Quantum Cryptography。耐量子暗号。",
        "LLM" to "Large Language Model。大規模言語モデル。",
        "Ohm" to "オームの法則。V=IR。電圧・電流・抵抗の基本関係。",
        "Kirchhoff" to "キルヒホッフの法則。電流則（接点）と電圧則（閉路）。",
        "RC" to "抵抗とコンデンサの回路。時定数τ=RCで過渡応答が決まる。",
        "PLL" to "Phase-Locked Loop。基準クロックに位相を合わせる回路。",
        "ADC" to "Analog-to-Digital Converter。アナログ電圧をデジタル値に変換。",
        "Lockstep" to "ロックステップ。同じ計算を二重実行して比較し誤りを検出する。",
        "ASIL" to "Automotive Safety Integrity Level。ISO 26262の安全度水準。",
        "HSM" to "Hardware Security Module。鍵格納や暗号演算を行う安全ハード。",
        "ECU" to "Electronic Control Unit。車載の電子制御ユニット。",
    )

    fun explain(term: String): String? =
        terms[term] ?: terms.entries.firstOrNull { it.key.equals(term, true) }?.value
}
