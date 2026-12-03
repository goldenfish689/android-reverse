package com.example.signatureadaptdemo;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int INK = Color.rgb(24, 36, 56);
    private static final int MUTED = Color.rgb(91, 106, 128);
    private TextView state, rows, logView, testResult, verification;
    private Button enable, disable;
    private String lastReport = "尚未运行自检";
    private LinearLayout content;

    @Override public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().setNavigationBarColor(Color.rgb(242,245,250));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(242,245,250));
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(28));
        scroll.addView(content);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            content.setPadding(dp(20), dp(18) + insets.getSystemWindowInsetTop(), dp(20), dp(28) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(scroll);
        text(content,"APK SIGNATURE HOOK",12,MUTED,true);
        text(content,"一种 APK 签名绕过方案",29,INK,true);
        text(content,"内存 DEX 加载 · Pine / LSPlant · 4 个签名 API",14,MUTED,false);
        space(content,14);

        LinearLayout statusCard = card();
        state = text(statusCard,"",19,INK,true);
        text(statusCard,DemoApplication.moduleDescription,13,MUTED,false);
        text(statusCard,"Hook 自身签名查询，返回证书 B。实际安装证书仍为 A。",13,MUTED,false);
        enable = button(statusCard,"启用绕过",v -> toggle(true));
        disable = button(statusCard,"停用绕过",v -> toggle(false));

        LinearLayout certCard = card();
        text(certCard,"安装证书与替代证书",18,INK,true);
        text(certCard,"A · 实际安装证书（启动时记录）",13,MUTED,true);
        mono(certCard,hash(DemoApplication.installedCertificate));
        text(certCard,"B · 本地校验预期证书",13,MUTED,true);
        mono(certCard,hash(DemoApplication.demonstrationCertificate));

        LinearLayout verificationCard = card();
        text(verificationCard,"本地签名校验",18,INK,true);
        text(verificationCard,"将当前签名的 SHA-256 与证书 B 比较。",13,MUTED,false);
        verification = text(verificationCard,"",19,INK,true);

        LinearLayout queryCard = card();
        text(queryCard,"实时查询",18,INK,true);
        text(queryCard,"A / B 对应上方证书。零摘要是故意构造的无效 SHA-256。",13,MUTED,false);
        rows = mono(queryCard,"");
        button(queryCard,"刷新查询",v -> refresh());

        LinearLayout testCard = card();
        text(testCard,"往返自检",18,INK,true);
        text(testCard,"依次验证：停用 → 启用 → 再停用。结束后保持停用。",13,MUTED,false);
        testResult = text(testCard,"尚未运行",14,MUTED,false);
        button(testCard,"运行一键自检",v -> selfTest());
        button(testCard,"复制自检报告",v -> {
            ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("签名绕过自检",lastReport));
            Toast.makeText(this,"报告已复制",Toast.LENGTH_SHORT).show();
        });

        LinearLayout logs = card();
        text(logs,"模块日志",18,INK,true);
        logView = mono(logs,"");
        text(content,"包名："+getPackageName()+"\n默认停用替换 · 需要 arm64 真机 / Android 9+",12,MUTED,false);
        refresh();
        handleIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent); }
    private void handleIntent(Intent intent) {
        String action=intent.getStringExtra("action");
        if("test".equals(action))selfTest();
        else if("enable".equals(action))toggle(true);
        else if("disable".equals(action))toggle(false);
    }
    private void toggle(boolean value) {
        try {DemoApplication.setEnabled(value);} catch(Throwable e){testResult.setText("操作失败："+e);}
        refresh();
    }
    private void refresh() {
        boolean ok=DemoApplication.initializationError==null;
        state.setText(ok?(DemoApplication.isEnabled()?"● 已启用 · 返回演示证书 B":"○ 已停用 · 返回安装证书 A"):"初始化失败");
        state.setTextColor(ok?(DemoApplication.isEnabled()?Color.rgb(36,91,203):INK):Color.rgb(175,45,45));
        enable.setEnabled(ok&&!DemoApplication.isEnabled()); disable.setEnabled(ok&&DemoApplication.isEnabled());
        try {
            JSONObject s = snapshot();
            boolean accepted = hash(DemoApplication.demonstrationCertificate).equals(s.getString("current"));
            verification.setText(accepted ? "通过 · 查询结果与 B 一致" : "失败 · 查询结果与 B 不符");
            verification.setTextColor(accepted ? Color.rgb(30,120,65) : Color.rgb(175,45,45));
            rows.setText("旧签名查询                 "+label(s.getString("legacy"))+"\n\n"
                +"当前签名数组               "+label(s.getString("current"))+"\n\n"
                +"历史签名数组               "+label(s.getString("history"))+"\n\n"
                +"零摘要校验 · 自身           "+s.getBoolean("zeroSelf")+"\n\n"
                +"零摘要校验 · android 对照   "+s.getBoolean("zeroControl")+"\n\n"
                +"组合 flags · 旧签名        "+label(s.getString("combinedLegacy")));
        }catch(Throwable e){verification.setText("校验失败："+e);rows.setText("查询失败："+e);}
        logView.setText(DemoApplication.events());
    }
    private JSONObject snapshot() throws Exception {
        PackageManager pm=getPackageManager();String own=getPackageName();
        PackageInfo old=pm.getPackageInfo(own,0x40), now=pm.getPackageInfo(own,0x08000000);
        Signature[] current=now.signingInfo.getApkContentsSigners();
        Signature[] history=now.signingInfo.getSigningCertificateHistory();
        PackageInfo combined=pm.getPackageInfo(own,0x08000040);
        return new JSONObject().put("enabled",DemoApplication.isEnabled())
            .put("legacy",digest(old.signatures)).put("current",digest(current)).put("history",digest(history))
            .put("zeroSelf",pm.hasSigningCertificate(own,new byte[32],PackageManager.CERT_INPUT_SHA256))
            .put("zeroControl",pm.hasSigningCertificate("android",new byte[32],PackageManager.CERT_INPUT_SHA256))
            .put("combinedLegacy",digest(combined.signatures));
    }
    private void selfTest() {
        JSONObject report=new JSONObject();JSONArray stages=new JSONArray();int checks=0;boolean passed=true;
        try {
            if(DemoApplication.initializationError!=null)throw new IllegalStateException(DemoApplication.initializationError);
            String actual=hash(DemoApplication.installedCertificate),fake=hash(DemoApplication.demonstrationCertificate);
            if(actual.equals(fake))throw new IllegalStateException("两张证书必须不同");
            boolean[] modes={false,true,false};String[] names={"before","enabled","disabled-again"};
            for(int i=0;i<modes.length;i++) {
                DemoApplication.setEnabled(modes[i]);JSONObject s=snapshot();s.put("stage",names[i]);
                String expected=modes[i]?fake:actual;
                boolean stagePass=expected.equals(s.getString("legacy"))&&expected.equals(s.getString("current"))
                    &&expected.equals(s.getString("history"))&&s.getBoolean("zeroSelf")==modes[i]
                    &&!s.getBoolean("zeroControl")&&actual.equals(s.getString("combinedLegacy"));
                s.put("passed",stagePass);stages.put(s);passed&=stagePass;checks+=6;
            }
            report.put("package",getPackageName()).put("installedCertificateSha256",actual).put("demoCertificateSha256",fake)
                .put("stages",stages).put("checks",checks).put("passed",passed);
        }catch(Throwable e){passed=false;try{report.put("passed",false).put("error",e.toString()).put("stages",stages);}catch(Exception ignored){}}
        finally {try{DemoApplication.setEnabled(false);}catch(Throwable ignored){}}
        try {
            lastReport=report.toString(2);File file=new File(getExternalFilesDir(null),"self-test.json");
            try(FileOutputStream out=new FileOutputStream(file)){out.write(lastReport.getBytes(StandardCharsets.UTF_8));}
            testResult.setText((passed?"PASS · 18 项验证全部通过":"FAIL · 请复制报告查看详情")+"\n报告已保存：self-test.json");
            Log.i("SignatureAdaptDemo","SELF_TEST_RESULT="+report.toString());
        }catch(Throwable e){testResult.setText("报告保存失败："+e);}
        refresh();
    }
    private static String digest(Signature[] a){return a==null||a.length==0?"无证书":hash(a[0].toByteArray());}
    public static String hash(byte[] bytes){
        if(bytes==null)return "未读取";
        try{StringBuilder out=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))out.append(String.format("%02x",b&255));return out.toString();}
        catch(Exception e){return e.toString();}
    }
    private String label(String value){if(value.equals(hash(DemoApplication.installedCertificate)))return "A · 安装证书";if(value.equals(hash(DemoApplication.demonstrationCertificate)))return "B · 演示证书";return value;}
    private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+0.5f);}
    private void space(LinearLayout parent,int n){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(16),dp(15),dp(16),dp(15));GradientDrawable bg=new GradientDrawable();bg.setColor(Color.WHITE);bg.setCornerRadius(dp(16));bg.setStroke(dp(1),Color.rgb(226,232,241));c.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(14);content.addView(c,lp);return c;}
    private TextView text(LinearLayout parent,String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(3),0,dp(7));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);parent.addView(t);return t;}
    private TextView mono(LinearLayout parent,String value){TextView t=text(parent,value,12,INK,false);t.setTypeface(Typeface.MONOSPACE);t.setTextIsSelectable(true);return t;}
    private Button button(LinearLayout parent,String value,View.OnClickListener click){Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setOnClickListener(click);parent.addView(b,new LinearLayout.LayoutParams(-1,dp(52)));return b;}
}
