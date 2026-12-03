package com.example.helloword.signature;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.util.Log;

/** Optional test screen; register it as a non-exported activity. */
public final class SignatureTestActivity extends Activity {
    private TextView output;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        column.setPadding(padding, padding, padding, padding);
        scroll.addView(column); setContentView(scroll);
        add(column, "启用签名绕过", () -> { SignatureRuntime.setEnabled(true); return SignatureChecks.snapshot(this).toString(2); });
        add(column, "停用签名绕过", () -> { SignatureRuntime.setEnabled(false); return SignatureChecks.snapshot(this).toString(2); });
        add(column, "刷新查询", () -> SignatureChecks.snapshot(this).toString(2));
        add(column, "运行 18 项往返自检", () -> SignatureChecks.run(this).toString(2));
        output = new TextView(this); output.setTextIsSelectable(true); column.addView(output);
        try { output.setText(SignatureChecks.snapshot(this).toString(2)); }
        catch (Exception error) { showError(error); }
    }
    private interface Operation { String run() throws Exception; }
    private void add(LinearLayout parent, String title, Operation operation) {
        Button button = new Button(this); button.setText(title); parent.addView(button);
        button.setOnClickListener(v -> {
            try { String result = operation.run(); output.setText(result); Log.i("HelloWordSignature", result); }
            catch (Exception error) { showError(error); }
        });
    }
    private void showError(Exception error) {
        output.setText(Log.getStackTraceString(error));
        Log.e("HelloWordSignature", "Signature test failed", error);
    }
}
