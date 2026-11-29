# 架空の広告アプリ（検証用）

みみづくの広告画面の確認（`docs/TESTING.md` 2.4 の P6〜P8）に使う、広告 SDK を含まない架空の全画面広告です。
権限は持たず、通信しません。みみづく本体の APK・Gradle のビルド（`:mobile`）には入りません。

- クラス名を `com.google.android.gms.ads.AdActivity` に合わせてあり、みみづくは広告画面（`rules.json` の `adActivityPrefixes`）として判定します
- 実際の広告 SDK のノード構造や挙動は再現しません（実広告での確認は別に行う）

## ビルドと入れ方

```sh
./gradlew -p tools/verification/fake-ad-app assembleDebug
adb install -r tools/verification/fake-ad-app/app/build/outputs/apk/debug/app-debug.apk
```

ビルドにはリポジトリのラッパーと Android SDK（`ANDROID_HOME`）を使います。確認が終わったら `adb uninstall com.mimiduku.verification.fakead` で消します。

## 起動と引数

```sh
adb shell am start -n com.mimiduku.verification.fakead/com.google.android.gms.ads.AdActivity --ei countdown 30
```

| 引数 | 既定 | 内容 |
| --- | --- | --- |
| `--ei countdown N` | 15 | 残り秒数（「あとN秒」）。0 なら秒数を出さない（秒数が読めない広告） |
| `--ez close false` | true | 閉じるボタンを出さない |
| `--ez closeNow true` | false | 閉じるボタンを最初から出す（既定は秒数が終わってから） |
| `--ez blockBack true` | false | 戻る操作を無視する |

広告本体（中央の文言）をタップするとトースト「広告本体をタップしました」が出ます。シールドがタップを吸収しているかの目印に使います。

## 注意

- 同じ広告を閉じてすぐ出し直すと、シールドは張り直されません（広告画面でない状態が3秒以上続くまで同じ広告とみなす仕様）。
  出し直すときは3秒以上あけてください
- adb は USB と Wi-Fi で同じ端末が2つ見えることがあります。`ANDROID_SERIAL` で指定してください
