# Google Play商品設定

アプリ内のボタンと購入処理は実装済みです。**Play Console側の商品は、この作業環境から登録・有効化していません。** 以下をアプリ `com.ab25cq.games` のPlay Consoleに設定してください。

| 項目 | 設定値 |
|---|---|
| 商品ID | `donato_300` |
| 表示名 | Developer support (JPY 300, one-time) |
| 説明 | Support the development of AB25CQ GAMES with a one-time purchase. There are no recurring charges. Your games remain the same. |
| 商品種類 | 1回限りのアイテム（INAPP）、非消費型 |
| 購入オプション | 購入（buy）。レンタル・定期購入・事前購入は使用しない |
| 日本の価格 | JPY 300円 |
| 提供状態 | 商品・購入オプションと日本地域の提供を有効化 |

1. 署名付き `games.aab`（versionCode 9 / v1.8）を `com.ab25cq.games` のテストトラックへアップロードします。
2. 上記のID・商品名で1回限りの商品と購入オプションを登録します。
3. 日本向けの購入価格を **300円** に設定して有効化します。
4. ライセンステスターを登録し、テストトラックのアプリで購入・キャンセル・支払い保留・再起動後の復元を確認します。

ボタン表示は `donato` です。購入済みの場合は「Already supported」と表示します。同じGoogleアカウントの保有情報をGoogle Playから復元し、商品を消費しないので再購入できません。返金・取消などで所有権が失われた場合は、Google Playでの確認結果に従います。

アプリはGoogle Playの商品情報を取得し、**JPY・300円と一致する通常購入オファーだけ**を購入画面へ渡します。未登録・無効・別価格・別通貨の場合は購入を開始しません。確認画面の価格はGoogle Playの表示価格を使用し、購入にはGoogle Play上の確認が必要です。

PENDING状態の購入は確定扱いにせず、PURCHASED状態になってから購入確認（acknowledge）します。通常の購入キャンセルでは所有権を付与しません。起動・タイトル画面への復帰時に購入状態を再確認します。ゲームに機能制限は付けていません。

このアプリはサーバーなしのクライアント実装です。本番の決済・支払い保留・返金後の状態変更は実際のPlayテスト環境での確認が必要です。この環境では商品ID・価格・状態判定のテスト、SDK組み込み、ビルド、署名検証を行っています。

公式資料：
- https://developer.android.com/google/play/billing/integrate
- https://developer.android.com/google/play/billing/one-time-products
- https://developer.android.com/google/play/billing/test

アプリ独自の表示は英語です。商品ID `donato_300` は変更しません。既存商品がある場合は、英語（en-US）の商品名・説明を追加してください。Google Playの決済画面や商品情報の言語はGoogle Play側の設定・ストアの商品翻訳に従います。
