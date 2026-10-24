# PAC MAZE

Android向けのパックマン風迷路ゲーム。独自の迷路とCanvas描画で実装し、外部画像・ゲームエンジン・通信は使いません。

## 動作環境

- Android 16 / API 36以上（minSdk・targetSdk・compileSdkはすべて36）
- Androidが認識するBluetooth / USBゲームパッド
- 縦画面・横画面に対応

## 操作

| 操作 | ゲームパッド | キーボード / タッチ |
|---|---|---|
| 移動 | 十字キー / 左スティック | 矢印 / WASD / スワイプ / 画面の十字キー |
| 開始・再開・一時停止 | A / START | Enter / Space / 画面タップ |
| 一時停止 | B | Esc / Androidの戻る |
| 効果音切り替え | Y | M / SOUNDをタップ |

曲がる方向を先に入力すると、曲がれる場所まで進んでから曲がります。スティックにはデッドゾーンを設けています。十字キーのキーイベントとHAT軸の両方を扱います。

ゲームパッドの入力処理は[Android公式ガイド](https://developer.android.com/games/sdk/game-controller/controller-input)に沿っています。接続解除・アプリのバックグラウンド移行で一時停止します。

## 遊び方

エサをすべて食べると次のステージへ進みます。4体のゴーストから逃げ、大きなパワーエサを食べると一定時間ゴーストを食べられます。迷路の左右のトンネルで反対側へ移動できます。

- エサ10点、パワーエサ50点
- パワー中のゴーストは連続で200 / 400 / 800 / 1600点
- 残機3、1万点で1度だけ残機追加
- ステージごとに移動速度上昇、パワー時間短縮
- ハイスコアと効果音設定を端末内に保存

アプリのパッケージ名は `com.ab25cq.pacmaze` です。

## ビルド

JDK 17以上、Android SDK Platform 36が必要です。`local.properties` の `sdk.dir` を自分のSDKに合わせて設定してください。

```sh
./gradlew assembleDebug lintDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## ゲーム処理の検証

Android端末なしで実行できます。

```sh
sh tests/run.sh
```

迷路の全エサへの到達、先行入力、壁、トンネル、一時停止、パワーエサ、衝突、復活、ゲームオーバー、ステージ進行、残機追加と10万フレームの整合性を確認します。

実機・実際のゲームパッドでの入力や音声の動作は未検証です。


## 署名付きリリース

`pacman.apk` と `pacman.aab` は `/home/ab25cq/my-release-key.jks` の `my-key-alias` で署名した成果物です。パッケージ名は `com.ab25cq.pacmaze`、minSdk・targetSdk・compileSdkは36です。署名パスワードはファイルに保存しません。

再ビルド（このディレクトリで実行）：

```sh
read -r -s -p 'Keystore password: ' PACMAZE_STORE_PASSWORD
export PACMAZE_STORE_PASSWORD
./gradlew assembleRelease bundleRelease
unset PACMAZE_STORE_PASSWORD
```

出力先：`app/build/outputs/apk/release/app-release.apk` と `app/build/outputs/bundle/release/app-release.aab`。

Gradleデーモンを使えない環境向けに、Python 3とAndroid SDKツールで直接ビルドする方法も用意しています。bundletoolの実行可能JAR（または依存関係を含む `BUNDLETOOL_CLASSPATH`）を指定してください。パスワードは実行時に入力します。

```sh
BUNDLETOOL_JAR=/path/to/bundletool-all.jar python3 tools/build_apk.py --release
```

直接ビルドは `pacman.apk` と `pacman.aab` に出力します。引数なしではAPKだけをデバッグ鍵で署名します。別の鍵を使う場合は `PACMAZE_KEYSTORE`、`PACMAZE_KEY_ALIAS`、必要なら `PACMAZE_KEY_PASSWORD` を指定します。鍵の既定位置はプロジェクトの2階層上の `my-release-key.jks` です。

署名付きAPK・AABのパッケージ名とAPIレベル、元の鍵との証明書一致、AABの構造と署名を検証しています。Gradleは環境のソケット制限で起動できないため、SDKツールで作成しました。
