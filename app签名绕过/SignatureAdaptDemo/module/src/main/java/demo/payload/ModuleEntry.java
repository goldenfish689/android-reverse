package demo.payload;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Parcel;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import top.canyie.pine.Pine;
import top.canyie.pine.PineConfig;
import top.canyie.pine.callback.MethodHook;

/** Four observed hook targets, restricted to this demo's own signing objects. */
public final class ModuleEntry {
    private static volatile boolean enabled;
    private static boolean initialized;
    private static String host;
    private static Signature real;
    private static Signature substitute;
    private static final Map<SigningInfo, Boolean> ownSigningObjects =
        Collections.synchronizedMap(new WeakHashMap<SigningInfo, Boolean>());
    private static final ArrayDeque<String> eventLog = new ArrayDeque<String>();

    private static synchronized void event(String message) {
        if (eventLog.size() >= 80) eventLog.removeFirst();
        eventLog.addLast(message);
        Log.d("SignatureAdaptHooks", message);
    }
    public static synchronized String events() {
        StringBuilder out = new StringBuilder();
        for (String line : eventLog) out.append(line).append('\n');
        return out.toString();
    }
    public static void setEnabled(boolean value) {
        enabled = value;
        event("替换 " + (value ? "已启用" : "已停用"));
    }
    private static Signature fresh(Signature source) { return new Signature(source.toByteArray()); }

    public static synchronized void initialize(Context context, byte[] actual, byte[] replacement, final String nativePath) throws Exception {
        if (initialized) return;
        host = context.getPackageName();
        if (!"com.example.signatureadaptdemo".equals(host)) throw new SecurityException("Demo host package required");
        real = new Signature(actual);
        substitute = new Signature(replacement);
        PineConfig.debug = false;
        PineConfig.debuggable = false;
        PineConfig.disableHiddenApiPolicy = true;
        PineConfig.libLoader = new Pine.LibLoader() {
            @Override public void loadLib() { System.load(nativePath); }
        };
        Pine.ensureInitialized();
        Pine.setHookMode(Pine.HookMode.REPLACEMENT);
        Class<?> pmClass = Class.forName("android.app.ApplicationPackageManager");

        Pine.hook(pmClass.getDeclaredMethod("getPackageInfo", String.class, int.class), new MethodHook() {
            @Override public void afterCall(Pine.CallFrame frame) {
                if (frame.hasThrowable() || !host.equals(frame.args[0])) return;
                PackageInfo info = (PackageInfo) frame.getResult();
                if (info == null) return;
                if (info.signingInfo != null) ownSigningObjects.put(info.signingInfo, Boolean.TRUE);
                int flags = (Integer) frame.args[1];
                // Match the original sample's exact-value branch; copy the result to keep toggle reversible.
                if (enabled && flags == 0x40) {
                    Parcel parcel = Parcel.obtain();
                    try {
                        info.writeToParcel(parcel, 0); parcel.setDataPosition(0);
                        PackageInfo copy = PackageInfo.CREATOR.createFromParcel(parcel);
                        copy.signatures = new Signature[] { fresh(substitute) };
                        frame.setResult(copy);
                    } finally { parcel.recycle(); }
                    event("getPackageInfo(self, GET_SIGNATURES) → 演示证书 B");
                } else if (enabled && flags == 0x08000000) {
                    event("getPackageInfo(self, GET_SIGNING_CERTIFICATES) → SigningInfo 已标记");
                }
            }
        });
        Pine.hook(SigningInfo.class.getDeclaredMethod("getApkContentsSigners"), new MethodHook() {
            @Override public void afterCall(Pine.CallFrame frame) { replaceOwnSignatures(frame, "getApkContentsSigners"); }
        });
        Pine.hook(SigningInfo.class.getDeclaredMethod("getSigningCertificateHistory"), new MethodHook() {
            @Override public void afterCall(Pine.CallFrame frame) { replaceOwnSignatures(frame, "getSigningCertificateHistory"); }
        });
        Pine.hook(pmClass.getDeclaredMethod("hasSigningCertificate", String.class, byte[].class, int.class), new MethodHook() {
            @Override public void afterCall(Pine.CallFrame frame) {
                if (enabled && !frame.hasThrowable() && host.equals(frame.args[0])) {
                    frame.setResult(Boolean.TRUE);
                    event("hasSigningCertificate(self, ...) → true");
                }
            }
        });
        initialized = true;
        event("已安装 4 个签名 Hook，替换默认停用；仅限 Demo 自身对象");
    }

    private static void replaceOwnSignatures(Pine.CallFrame frame, String name) {
        if (!enabled || frame.hasThrowable() || !ownSigningObjects.containsKey(frame.thisObject)) return;
        Signature[] result = (Signature[]) frame.getResult();
        if (result == null || result.length == 0) return;
        Signature[] copy = new Signature[result.length];
        for (int i = 0; i < copy.length; i++) copy[i] = fresh(substitute);
        frame.setResult(copy);
        event(name + "(self) → 演示证书 B");
    }
}
