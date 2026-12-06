package com.kobay.bgmbox.trivia

/** ジャンル共通。一般／論文の2層。図解は教科書・解説記事の定番図を再現。最新技術は2026年12月時点。 */
object Trivia {
    val genres = listOf(
        TriviaGenre("circuit", "電気回路", "⚡"),
        TriviaGenre("pcb", "基板・SI/PI", "🟩"),
        TriviaGenre("memory", "メモリ", "💾"),
        TriviaGenre("semi", "半導体プロセス", "🧠"),
        TriviaGenre("emb", "組込み・MCU", "🔌"),
        TriviaGenre("auto", "車載E/E", "🚗"),
        TriviaGenre("ai", "AI・エッジ", "🤖"),
        TriviaGenre("sec", "セキュア／PQC", "🔐"),
        TriviaGenre("comm", "高速通信", "📡"),
        TriviaGenre("world", "世界・雑学", "🌍"),
    )

    fun genre(id: String) = genres.firstOrNull { it.id == id }

    val entries: List<TriviaEntry> = listOf(
        // ---- 電気回路 ----
        e(
            "circuit", "cir_ohm",
            "オームの法則は V=IR。現場では「電圧が落ちる＝抵抗×電流」で配線やコネクタの発熱を見積もる。",
            "基本式ひとつで、配線太さ・発熱・電圧降下の議論がつながる。",
            paper = "高速デジタルでもDCドロップはPDN設計の出発点。IRドロップが大きいと、タイミング余裕が先に死ぬ。",
            paperConclusion = "交流のSI以前に、直流の電圧余裕を確保するのが先。",
            diagram = DiagramSpec(
                "オームの法則",
                DiagramKind.FORMULA,
                listOf("V = I R", "V: 電圧　I: 電流　R: 抵抗", "発熱の目安 ≈ I²R"),
                caption = "教科書の公式枠。配線抵抗でも同じ関係が成り立つ。",
            ),
            terms = listOf("Ohm", "PDN"),
        ),
        e(
            "circuit", "cir_rc",
            "RC回路の時定数τ=RC。立ち上がりが遅い／速いの感覚は、だいたいこのτで決まる。",
            "フィルタもリセット遅延も、まずはRCで考えると早い。",
            paper = "伝送線路の分布定数化が進むと集中RCでは足りないが、オンチップのデキャップ応答はまだRC＋ESLで語られる。",
            paperConclusion = "周波数帯でモデルを切り替えるのが実務。",
            diagram = DiagramSpec(
                "RC過渡応答",
                DiagramKind.WAVE,
                listOf("rc過渡", "充電曲線が τ で決まる"),
                caption = "教科書の指数曲線。約 63% 到達がおおよそ τ。",
            ),
            terms = listOf("RC", "Decap"),
        ),
        e(
            "circuit", "cir_kcl",
            "キルヒホッフの電流則：接点に入る電流の和はゼロ。電源設計では「どこから来てどこへ逃げるか」を必ず描く。",
            "電流の経路を閉じないと、戻り電流が意図しないループを作る。",
            diagram = DiagramSpec(
                "電流則（KCL）",
                DiagramKind.FORMULA,
                listOf("Σ I = 0", "入る電流 − 出る電流 = 0", "戻り経路も必ず描く"),
                caption = "接点で電荷は溜まらない、という教科書の前提。",
            ),
            terms = listOf("Kirchhoff", "EMI", "Decap"),
        ),

        // ---- PCB / SI / PI ----
        e(
            "pcb", "pcb_stack",
            "多層基板は「信号層と電源／GND層のサンドイッチ」。戻り電流は近くの基準面を流れる。",
            "層構成（スタックアップ）がインピーダンスとEMIの土台。",
            paper = "2026年の高速SerDesでは、損失の低い材料とビアスタブ削減が当たり前の設計項目になっている。",
            paperConclusion = "配線幅だけでなく、層とビア形状がビットエラーを決める。",
            diagram = DiagramSpec(
                "多層PCB断面（スタックアップ）",
                DiagramKind.PCB,
                listOf("ソルダーマスク", "銅箔(Signal)", "誘電体(FR-4)", "銅箔(GND)", "ソルダーマスク"),
                caption = "教科書・メーカー資料の断面図。中央の縦線はビア。",
            ),
            terms = listOf("PCB", "Via", "Impedance", "SerDes"),
        ),
        e(
            "pcb", "pcb_eye",
            "アイダイアグラムは、ビット波形を重ねて「目」の開きを見る図。閉じるほど判定が危うい。",
            "オシロで一発、リンク品質の健康診断ができる。",
            paper = "PCIe Gen6以降はPAM信号も増え、アイの見方自体が多値化している。",
            paperConclusion = "規格世代が上がるほど、測定と等化（EQ）がセット。",
            diagram = DiagramSpec(
                "アイダイアグラム",
                DiagramKind.WAVE,
                listOf("eye", "開口が大きいほどマージンがある"),
                caption = "計測器・SI解説で定番の重ね波形図。",
            ),
            terms = listOf("Eye diagram", "SI", "SerDes", "PCIe"),
        ),
        e(
            "pcb", "pcb_pdn",
            "電源は「太い線」だけでは足りない。デキャップで高周波の電荷を近くに置くのがPIの基本。",
            "電圧が瞬間的に落ちると、ロジックは誤動作する。",
            paper = "チップレットやHBM周りでは、PDNインピーダンスのターゲット設計がパッケージ選定に直結する。",
            paperConclusion = "電源ノイズは「回路の問題」ではなく「配置と容量の問題」。",
            diagram = DiagramSpec(
                "PDNの配置イメージ",
                DiagramKind.BLOCK,
                listOf("VRM", "基板配線", "Decap", "SoC"),
                listOf("低周波", "高周波を近くで"),
                caption = "PI解説の定番：遠い電源＋近いデキャップ。",
            ),
            terms = listOf("PI", "PDN", "Decap", "SoC"),
        ),

        // ---- Memory ----
        e(
            "memory", "mem_hier",
            "メモリは階層：レジスタ→キャッシュ→DRAM→ストレージ。上は速いが狭く、下は遅いが広い。",
            "性能は「一番遅い段」ではなく「一番効く段」のヒット率で決まることが多い。",
            diagram = DiagramSpec(
                "メモリ階層",
                DiagramKind.MEMORY,
                listOf("レジスタ / L1", "L2/L3キャッシュ", "DRAM (DDR/LPDDR)", "SSD / ストレージ"),
                caption = "計算機構成の教科書で定番のピラミッド。",
            ),
            terms = listOf("DRAM", "SRAM", "DDR"),
        ),
        e(
            "memory", "mem_hbm",
            "HBMはDRAMを縦に積み、広いインタフェースで帯域を稼ぐ。AIアクセラレータの心臓部。",
            "2026年はHBM4量産が本格化し、供給と価格が業界の話題になった。",
            paper = "HBMは帯域の代償として熱と実装コストが大きい。パッケージと冷却がセットの設計になる。",
            paperConclusion = "「メモリを速くする」はチップ単体ではなく実装技術の勝負。",
            diagram = DiagramSpec(
                "HBMパッケージ断面",
                DiagramKind.PACKAGE,
                listOf("HBMスタック", "インターポーザ", "ロジックSoC", "パッケージ基板"),
                caption = "データシート／解説記事の断面図に近いイメージ。",
            ),
            terms = listOf("HBM", "DRAM", "SoC"),
        ),
        e(
            "memory", "mem_ddr",
            "DDRはクロックの両エッジでデータを運ぶ。世代が上がるほど速度は上がるが、基板の損失管理が厳しくなる。",
            "「規格名の数字」より、実配線長と終端のほうが現場では効く。",
            diagram = DiagramSpec(
                "メモリチャネル接続",
                DiagramKind.BUS,
                listOf("SoC", "DRAM0", "DRAM1", "終端"),
                caption = "JEDEC系資料で見るトポロジ図の簡略版。",
            ),
            terms = listOf("DDR", "Termination", "Impedance"),
        ),

        // ---- Semi ----
        e(
            "semi", "semi_gaa",
            "先端ロジックはFinFETからGAA（ナノシート）へ。チャネルをゲートが囲み、漏れ電流を抑える。",
            "「何nm」は呼び名だが、構造変化は本物。",
            paper = "裏面電源（PowerVia等）と合わせ、配線混雑と給電が同時に改善される世代になっている。",
            paperConclusion = "微細化の主役はトランジスタ形状と給電のセット。",
            diagram = DiagramSpec(
                "FinFET と GAA の断面比較",
                DiagramKind.TRANSISTOR,
                listOf("FinFET", "GAA"),
                caption = "プロセス解説・論文でよく見る構造比較図。",
            ),
            terms = listOf("GAA", "FinFET", "HBM"),
        ),
        e(
            "semi", "semi_cmos",
            "CMOSはP型とN型を組合わせ、待つときは電流をほぼ流さない。スマホから車載まで基本の論理回路方式。",
            "消費電力の議論は、まずCMOSの充放電から入るとわかりやすい。",
            diagram = DiagramSpec(
                "CMOSインバータ",
                DiagramKind.CIRCUIT,
                listOf("Vdd", "PMOS", "NMOS", "Out"),
                caption = "電子回路の教科書で最初に出る相補スイッチ図。",
            ),
            terms = listOf("CMOS"),
        ),

        // ---- Embedded ----
        e(
            "emb", "emb_npu",
            "2026年、MCUにNPUを載せる流れが加速。現場の異常検知や音声を、クラウドなしで回す。",
            "遅延と通信コストを削れるのが最大の利点。",
            paper = "エッジNPUはOPSだけでなく、メモリ帯域と量子化（INT8等）の効率が製品差になる。",
            paperConclusion = "モデル精度より「電池で何回推論できるか」が採用を決める。",
            diagram = DiagramSpec(
                "オンデバイス推論の構成",
                DiagramKind.BLOCK,
                listOf("センサ", "MCU", "NPU", "制御出力"),
                listOf("ADC", "共有", "GPIO"),
                caption = "MCUベンダ資料のブロック図イメージ。",
            ),
            terms = listOf("NPU", "MCU", "ADC"),
        ),
        e(
            "emb", "emb_mcal",
            "車載ではAUTOSARのMCALがレジスタ操作を隠し、上位BSWをMCU差分から守る。",
            "チップ選定＝MCALとセーフティライブラリの選定でもある。",
            diagram = DiagramSpec(
                "AUTOSAR層構造",
                DiagramKind.STACK,
                listOf("アプリ / SWC", "BSWサービス", "MCAL", "MCUハードウェア"),
                caption = "AUTOSAR解説の層図そのもの。",
            ),
            terms = listOf("AUTOSAR", "BSW", "MCAL", "MCU"),
        ),

        // ---- Automotive ----
        e(
            "auto", "auto_zone",
            "車載はゾーンアーキテクチャへ。近くのセンサをゾーンECUが集め、幹線Ethernetで中央へ上げる。",
            "配線長とECU数を抑え、ソフト更新しやすい車にする。",
            paper = "末梢はCAN XLや10BASE-T1S、幹線はTSN付きEthernet、センサはSerDes、が当面の使い分け。",
            paperConclusion = "一本化より、速度階層の設計が本質。",
            diagram = DiagramSpec(
                "ゾーン型E/Eアーキテクチャ",
                DiagramKind.BLOCK,
                listOf("Sensor", "Zone ECU", "Central", "Cloud"),
                listOf("局所", "Ethernet", "OTA"),
                caption = "OEM／Tier1のE/E解説で見るゾーン図。",
            ),
            terms = listOf("ECU", "CAN XL", "10BASE-T1S", "TSN", "SerDes"),
        ),
        e(
            "auto", "auto_safety",
            "車載MCUはロックステップやECCなど、壊れ方を設計に入れる。速さより「止まらない／安全に止まる」。",
            "ISO 26262のASILが、冗長の厚さを決める。",
            diagram = DiagramSpec(
                "安全機構の階層",
                DiagramKind.STACK,
                listOf("アプリ(QM/ASIL)", "監視・診断", "ロックステップCPU", "電源・クロック監視"),
                caption = "機能安全資料の防御層図に近い。",
            ),
            terms = listOf("Lockstep", "ASIL", "HSM", "MCU"),
        ),

        // ---- AI ----
        e(
            "ai", "ai_edge",
            "LLMの話題の一方で、現場は小さいモデルをNPUで回す動きが強い。全部クラウドは遅延とコストが合わない。",
            "2026年は「どこで推論するか」の設計が製品差になった。",
            paper = "エージェント研究では、長期タスクの文脈圧縮（コンテキスト折りたたみ）が焦点。窓を埋め尽くすのがボトルネック。",
            paperConclusion = "モデルサイズ競争から、メモリとツール利用の設計競争へ。",
            diagram = DiagramSpec(
                "エッジとクラウドの分担",
                DiagramKind.BLOCK,
                listOf("端末", "エッジNPU", "クラウドLLM"),
                listOf("常時", "必要時のみ"),
                caption = "エッジAI解説記事の役割分担図。",
            ),
            terms = listOf("LLM", "NPU"),
        ),

        // ---- Security ----
        e(
            "sec", "sec_pqc",
            "耐量子暗号（PQC）は、将来の量子コンピュータでも破られにくい暗号。NIST標準が実装フェーズに入っている。",
            "「今盗んで後で解読」への備えが、車載や通信でも始まった。",
            paper = "PQCの負荷はNTTなどの多項式演算とメモリ帯域。ASIC／ハードウェア支援が効く。",
            paperConclusion = "ソフトだけの移行は重く、RoTやHSMとのセットが現実解。",
            diagram = DiagramSpec(
                "鍵の置き場所（RoT）",
                DiagramKind.STACK,
                listOf("アプリ通信", "TLS / PQC", "HSM / RoT", "シリコン"),
                caption = "セキュアエレメント解説の層図。",
            ),
            terms = listOf("PQC", "HSM"),
        ),

        // ---- Comm ----
        e(
            "comm", "comm_serdes",
            "基板やケーブルの先でギガビットを運ぶのはSerDes。並列を高速シリアルに変換する。",
            "コネクタ1本の向こうに、かなりの帯域が詰まっている。",
            diagram = DiagramSpec(
                "SerDesの信号変換",
                DiagramKind.BLOCK,
                listOf("並列", "Serializer", "差動線", "Deserializer"),
                listOf("高速化", "PHY", "復元"),
                caption = "高速I/F解説のブロック図。",
            ),
            terms = listOf("SerDes", "PHY"),
        ),
        e(
            "comm", "comm_pcie",
            "PCIeは世代ごとにレーン速度が上がる拡張バス。GPUやNVMeの足元を支える。",
            "基板ではレーンの長さ揃えと損失が設計の山。",
            diagram = DiagramSpec(
                "PCIeトポロジ",
                DiagramKind.BUS,
                listOf("CPU/SoC", "Switch", "GPU", "NVMe"),
                caption = "PCIe仕様書・解説のトポロジ図。",
            ),
            terms = listOf("PCIe", "SoC"),
        ),

        // ---- World（図解なし：定番図が薄い話題は文章のみ） ----
        e(
            "world", "world_leap",
            "うるう秒の扱いは、システム時刻で今もトラブルの種。時刻同期が重要な装置ほど設計が慎重になる。",
            "「正確な時計」は、意外とソフトウェアの難問。",
        ),
        e(
            "world", "world_si",
            "国際単位系では、2019年以降キログラムも物理定数で定義される。ものさしが「物体」から「定数」に変わった。",
            "計測の基準が、より再現しやすい形へ移っている。",
        ),
    )

    private fun e(
        genreId: String,
        id: String,
        general: String,
        generalConclusion: String,
        paper: String? = null,
        paperConclusion: String? = null,
        diagram: DiagramSpec? = null,
        terms: List<String> = emptyList(),
    ) = TriviaEntry(id, genreId, general, generalConclusion, paper, paperConclusion, diagram, terms)
}
