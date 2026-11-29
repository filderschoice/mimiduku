package com.google.android.gms.ads;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * みみづくの広告画面の確認（docs/TESTING.md 2.4 の P6〜P8）に使う、架空の全画面広告。
 *
 * 広告 SDK は含まない。クラス名を広告 SDK の接頭辞に合わせてあるため、みみづくは広告画面として判定する。
 * 引数（adb shell am start -n com.mimiduku.verification.fakead/com.google.android.gms.ads.AdActivity ...）:
 * - --ei countdown N: 残り秒数。0 なら秒数を出さない（既定 15）
 * - --ez close false: 閉じるボタンを出さない（既定 true。出すのは秒数が終わってから）
 * - --ez closeNow true: 閉じるボタンを最初から出す（既定 false）
 * - --ez blockBack true: 戻る操作を無視する（既定 false）
 */
public class AdActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView countdownView;
    private Button closeButton;
    private boolean blockBack;
    private int remaining;
    private boolean showClose;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            remaining--;
            if (remaining > 0) {
                countdownView.setText("あと" + remaining + "秒");
                handler.postDelayed(this, 1000);
            } else {
                countdownView.setVisibility(View.GONE);
                if (showClose) {
                    closeButton.setVisibility(View.VISIBLE);
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        remaining = getIntent().getIntExtra("countdown", 15);
        showClose = getIntent().getBooleanExtra("close", true);
        boolean closeNow = getIntent().getBooleanExtra("closeNow", false);
        blockBack = getIntent().getBooleanExtra("blockBack", false);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(30, 60, 110));

        TextView label = new TextView(this);
        label.setText("Ad");
        label.setTextColor(Color.WHITE);
        label.setTextSize(14);
        FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        labelParams.setMargins(48, 120, 0, 0);
        root.addView(label, labelParams);

        TextView body = new TextView(this);
        body.setText("これは検証用の架空の広告です\n（実際の広告ではありません）");
        body.setTextColor(Color.WHITE);
        body.setTextSize(22);
        body.setGravity(Gravity.CENTER);
        root.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // 広告本体のタップ先（本物の広告ならクリックになる場所）。押したことが分かるように表示だけする
        body.setOnClickListener(v ->
                Toast.makeText(this, "広告本体をタップしました", Toast.LENGTH_SHORT).show());

        countdownView = new TextView(this);
        countdownView.setTextColor(Color.WHITE);
        countdownView.setTextSize(18);
        FrameLayout.LayoutParams countParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        countParams.setMargins(0, 120, 48, 0);
        root.addView(countdownView, countParams);

        closeButton = new Button(this);
        closeButton.setText("閉じる");
        closeButton.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        closeParams.setMargins(0, 200, 48, 0);
        root.addView(closeButton, closeParams);

        setContentView(root);

        if (remaining > 0) {
            countdownView.setText("あと" + remaining + "秒");
            handler.postDelayed(tick, 1000);
        } else {
            countdownView.setVisibility(View.GONE);
        }
        boolean showNow = showClose && (closeNow || remaining <= 0);
        closeButton.setVisibility(showNow ? View.VISIBLE : View.GONE);
        if (closeNow && showClose) {
            closeButton.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onBackPressed() {
        if (!blockBack) {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }
}
