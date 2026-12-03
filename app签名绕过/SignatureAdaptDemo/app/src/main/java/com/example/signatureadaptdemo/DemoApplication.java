package com.example.signatureadaptdemo;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;
import dalvik.system.InMemoryDexClassLoader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

public final class DemoApplication extends Application {
    public static byte[] installedCertificate;
    public static byte[] demonstrationCertificate;
    public static String initializationError;
    public static String moduleDescription = "模块尚未加载";
    private static Class<?> module;
    private static boolean enabled;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        try {
            PackageInfo own = base.getPackageManager().getPackageInfo(base.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            installedCertificate = own.signingInfo.getApkContentsSigners()[0].toByteArray();
            demonstrationCertificate = readAsset(base, "demonstration-cert.der");
            byte[] dex = readAsset(base, "signature-module.dex");
            ClassLoader loader = new InMemoryDexClassLoader(ByteBuffer.wrap(dex), base.getClassLoader());
            module = Class.forName("demo.payload.ModuleEntry", true, loader);
            module.getMethod("initialize", Context.class, byte[].class, byte[].class, String.class)
                .invoke(null, base, installedCertificate, demonstrationCertificate,
                    base.getApplicationInfo().nativeLibraryDir + "/libpinecompat.so");
            moduleDescription = "内存 DEX 已加载 · Pine/LSPlant 已安装 4 个 Hook · 默认停用替换";
            Log.i("SignatureAdaptDemo", "INITIALIZED native=" + base.getApplicationInfo().nativeLibraryDir);
        } catch (Throwable error) {
            initializationError = unwrap(error).toString();
            Log.e("SignatureAdaptDemo", "INITIALIZATION_FAILED", error);
        }
    }

    static byte[] readAsset(Context context, String name) throws Exception {
        try (InputStream in = context.getAssets().open(name); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }

    public static void setEnabled(boolean value) throws Exception {
        if (initializationError != null || module == null) throw new IllegalStateException(initializationError);
        module.getMethod("setEnabled", boolean.class).invoke(null, value);
        enabled = value;
        Log.i("SignatureAdaptDemo", "REPLACEMENT_ENABLED=" + value);
    }
    public static boolean isEnabled() { return enabled; }
    public static String events() {
        try { return (String) module.getMethod("events").invoke(null); }
        catch (Throwable e) { return initializationError == null ? e.toString() : initializationError; }
    }
    private static Throwable unwrap(Throwable t) {
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        return t;
    }
}
