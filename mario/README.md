# PIPE BROS

ファミコンの初代『マリオブラザーズ』風の、1人用・固定画面アクションゲームです。土管から出てくる敵を床の下から叩いてひっくり返し、触れて蹴り飛ばします。絵は独自のドット風Canvas描画で、外部画像・ゲームエンジン・通信は使いません。

## 動作環境

- Android 16 / API 36以上（minSdk・targetSdk・compileSdkはすべて36）
- Androidが認識するBluetooth / USBゲームパッド、またはタッチ操作
- 縦画面・横画面に対応
- アプリ名：PIPE BROS、パッケージ名：`com.ab25cq.gario`

## 操作

| 操作 | ゲームパッド | キーボード | タッチ |
|---|---|---|---|
| 左右移動 | 十字キー / 左スティック | ← → / A D | 左下の左右ボタン |
| ジャンプ | A / B | Space / W / ↑ | 右下のJUMP |
| 開始・再開 | A / B / START | Enter / Space | 画面タップ / START |
| 一時停止・再開 | START / SELECT | Enter / P / Esc | PAUSE / START |
| 効果音切り替え | Y | M | SND ON / OFF |

ジャンプは長く押すほど高くなります。移動とジャンプの同時タッチに対応しています。スティックはデッドゾーンを設け、十字キーはキーイベントとHAT軸の両方を扱います。

アプリを離れたとき、フォーカスを失ったとき、ゲームパッドが切断されたときは一時停止し、押しっぱなしの入力を解除します。Androidの戻る操作でも一時停止します。

## 遊び方

1. 土管から敵が現れ、足場の端から下へ降りてきます。
2. 敵の乗っている床をジャンプして下から叩くと、近くの敵がひっくり返ります。
3. ひっくり返った敵に触れると蹴って倒せます。上から踏むだけでは倒せません。
4. 一定時間放置した敵は復帰して速くなります。ひっくり返った敵をもう一度下から叩くと起き上がります。
5. POWブロックを下から叩くと、着地している敵をまとめてひっくり返せます。各ステージ3回使えます。
6. すべての敵を倒すと次のステージへ進みます。敵数と速度が上がり、2面から火の玉も出現します。

- 画面の左右端はつながっています。下の土管へ戻った敵は上から再登場します。
- ジャンプで足場の隙間を通り、上の段に登れます。
- 敵1体800点、ステージクリアで面数×1000点のボーナス。
- 残機3。2万点で1回だけ残機が増えます。
- 復活後は短時間無敵。点滅で表示します。
- ハイスコアと効果音設定は端末内に保存します。

## ビルド・インストール

JDK 17以上、Android SDK Platform 36が必要です。`local.properties` の `sdk.dir`、または `ANDROID_HOME` を自分のSDKに合わせてください。

通常のGradleビルド：

```sh
cd mario
./gradlew assembleDebug lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Gradleデーモンが使用できない環境用に、SDKツールで直接ビルドするスクリプトも用意しています。Python 3、JDK、Android SDK Build Toolsが必要です。

```sh
cd mario
python3 tools/build_apk.py
adb install -r mario.apk
```

引数なしの直接ビルドは `build/debug.keystore` を生成して署名します。

## リリース署名

`mario.apk` と `mario.aab` は `/home/ab25cq/my-release-key.jks` の `my-key-alias` で署名したリリース成果物です。パッケージ名は `com.ab25cq.gario` です。

署名パスワードはファイルに保存しません。再ビルド時は環境変数に設定してください。

```sh
cd mario
read -r -s -p 'Keystore password: ' MARIO_STORE_PASSWORD
export MARIO_STORE_PASSWORD
./gradlew assembleRelease bundleRelease
unset MARIO_STORE_PASSWORD
```

Gradleの出力先は `app/build/outputs/apk/release/app-release.apk` と `app/build/outputs/bundle/release/app-release.aab` です。

Gradleを使用しない直接ビルドでは、bundletoolの実行可能JARを指定します（依存関係を含むクラスパスを `BUNDLETOOL_CLASSPATH` に指定しても実行できます）。パスワードは実行時に入力します。

```sh
BUNDLETOOL_JAR=/path/to/bundletool-all.jar python3 tools/build_apk.py --release
```

直接ビルドの出力先は `mario.apk` と `mario.aab` です。鍵の既定値はプロジェクトの2階層上の `my-release-key.jks`、エイリアスは `my-key-alias` です。別の鍵を使う場合は `MARIO_KEYSTORE` と `MARIO_KEY_ALIAS`、鍵自体のパスワードが異なる場合は `MARIO_KEY_PASSWORD` を指定します。

署名鍵は元の場所から読み取り、コピー・変更しません。デバッグ署名版とリリース署名版を同一パッケージ名で入れ替える場合、既存版のアンインストールが必要です（保存スコアも消えます）。

## 検証

```sh
cd mario
sh tests/run.sh
```

開始、移動・停止、左右ワープ、ジャンプ、全段への移動、床の叩き、敵の反転・キック・復帰、POW、ダメージ・復活・ゲームオーバー、一時停止、ステージ進行、残機追加と10万フレームの整合性を確認します。

この環境ではSDKツールによるAPK作成・署名検証、API 36指定の確認、Android Lint（SDKツールによる直接実行、指摘なし）、ゲーム処理テスト（651,476項目）を実施しました。Gradleは環境のソケット制限により起動できません。実機・実際のゲームパッドでの入力、画面表示、音声は未検証です。
