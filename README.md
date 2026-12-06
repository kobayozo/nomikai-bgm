# 🍻 飲み会BGM

**電波がなくても、店内BGMと盛り上がり道具がスマホ1台で揃う。**  
オフライン完結の軽量 Android アプリです。

<p align="center">
  <img src="docs/screenshots/01-bgm.png" width="220" alt="BGM画面" />
  <img src="docs/screenshots/06-bingo.png" width="220" alt="ビンゴ画面" />
  <img src="docs/screenshots/04-umigame.png" width="220" alt="ウミガメ画面" />
</p>

---

## こんなときに

- お店のBGMが微妙で、**自分たちで雰囲気を作りたい**
- 会話が途切れたとき、**すぐお題が欲しい**
- 二次会で**ビンゴ・水平思考・以心伝心**をサッとやりたい
- エンジニア飲み会で、**図解つきの豆知識**でちょっと賢く見せたい

ネット不要・アカウント不要。APK を入れてすぐ使えます。

---

## 画面ギャラリー

| BGM | 話題ガチャ | 以心伝心 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01-bgm.png" width="200" alt="BGM" /> | <img src="docs/screenshots/02-topic.png" width="200" alt="話題" /> | <img src="docs/screenshots/03-ishin.png" width="200" alt="以心伝心" /> |
| 雰囲気を選んでループ再生 | 会話のお題をガチャ | チームで答え合わせ |

| ウミガメのスープ | 豆知識 | ビンゴ |
|:---:|:---:|:---:|
| <img src="docs/screenshots/04-umigame.png" width="200" alt="ウミガメ" /> | <img src="docs/screenshots/05-trivia.png" width="200" alt="豆知識" /> | <img src="docs/screenshots/06-bingo.png" width="200" alt="ビンゴ" /> |
| 定番の水平思考クイズ | 教科書風の図解つき | 演出つき数字抽選 |

---

## できること

### 🎵 店内向け BGM（完成ループ）
ジャズ・ローファイ・ハウス・シティポップ・和食・ハードEDM・ケルト・クラシック・レゲエ・ラップなど。  
雰囲気カードをタップするだけで、会話の邪魔をしにくい完成曲を無限ループ再生します。

### 🎲 話題ガチャ
定番／もしも／食べ物・お酒／初対面など、カテゴリを選んでお題を抽選。パスOK。

### 💞 以心伝心ゲーム
お題を出し、みんなで同じ答えを目指すパーティーゲーム。得点表つき。

### 🐢 ウミガメのスープ
本家定番寄りの水平思考クイズを収録。ランダム出題・お気に入り・正解管理あり。

### 💡 技術豆知識
電気回路・基板 SI/PI・メモリ・車載・AI など。  
**一般レベル／最新論文レベル**を切替。公式・波形・断面など、解説記事で見るような図解つき。

### 🎱 ビンゴマシン
1〜75 の抽選。通常／短縮演出、音だけ再生、履歴の折りたたみに対応。

---

## インストール

### いちばん簡単（ビルド済み APK）
デバッグビルドを端末へ入れる例です。

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- **対応**: Android 8.0（API 26）以上  
- **権限**: 通知（BGM 再生用）。ネット権限なし

### 開発者向け

```bash
git clone https://github.com/kobayozo/nomikai-bgm.git
cd nomikai-bgm
./gradlew assembleDebug
```

Android Studio で開いて Run してもOKです。

---

## 設計のポイント

- **オフライン完結** … BGM・問題・豆知識はすべて端末内
- **軽量** … 生成系エンジンなし。完成 OGG ループのみ
- **飲み会向き UI** … 大きなボタン、暗い背景、どの画面からもミニプレイヤーで BGM 操作

---

## ライセンス・クレジット

アプリ本体のソースはリポジトリの利用条件に従います。

BGM / 効果音（ロイヤリティフリー）:

- **Mixkit** — 各雰囲気のループ BGM、ビンゴ効果音（[Mixkit License](https://mixkit.co/license/#musicFree)）
- **Pixabay** — 高級和食向け *Onsen Ryokan* by HarumachiMusic（[Pixabay Content License](https://pixabay.com/service/license-summary/)）

収録曲の対応は `app/src/main/assets/bgm/tracks.json` を参照してください。

---

## スクリーンショットについて

`docs/screenshots/` の画像は実機（Pixel）で撮影したアプリ画面です。README の見た目確認用に同梱しています。

---

二次会のテーブルに、スマホを1台置けば十分。  
気に入ったら ★ やフォークも歓迎です。
