package com.kobay.bgmbox.music

/** いま再生中の店内BGMメタ情報。 */
data class SongInfo(val id: String, val title: String, val subtitle: String = "店内BGM")

/** 店内ループBGMの雰囲気定義。再生は assets/bgm/{id}.ogg を参照する。 */
data class Style(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
)

object Styles {
    val all: List<Style> = listOf(
        Style("jazz", "ジャズラウンジ", "生ピアノとサックスのしっとりジャズ。乾杯のあとの歓談に", "🎷"),
        Style("lofi", "ローファイ", "明るめのチルビート。会話が沈まない程度の軽さ", "🎧"),
        Style("house", "ラウンジハウス", "深めの4つ打ち。テンポよく盛り上がる席に", "🏠"),
        Style("citypop", "シティポップ", "夜ドライブ感のあるポップ。明るめの乾杯に", "🌃"),
        Style("rnb", "メロウR&B", "落ち着いたムードのR&B。ゆったりした席に", "💜"),
        Style("bossa", "カフェボッサ", "ボサノバの穏やかなグルーヴ。ブランチのような空気に", "☕"),
        Style("wa", "高級和食", "琴と笛の穏やかな現代和風。高級店の店内BGMのような落ち着き", "🎋"),
        Style("edm", "ハードEDM", "明るめのキックとシンセ。元気よく盛り上がる席に", "⚡"),
        Style("celtic", "ケルト", "RPG冒険風のノリノリフォーク。物語と乾杯が乗るテンポ", "🍀"),
        Style("classic", "クラシック", "上品なオーケストラ小品。フォーマルな乾杯や落ち着いた大人の席に", "🎻"),
        Style("reggae", "レゲエ", "ゆったりしたオフビート。島のテラスのようなゆるい空気に", "🌴"),
        Style("rap", "ラップ", "中テンポのヒップホップビート。会話のリズムを崩さない程度に", "🎤"),
    )

    fun byId(id: String): Style? = all.firstOrNull { it.id == id }
}
