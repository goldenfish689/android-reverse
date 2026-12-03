package com.example.helloword.signature;

import android.content.Context;
import android.content.pm.PackageManager;
import dalvik.system.InMemoryDexClassLoader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** Host bridge. The implementation and JNI owner classes live in the asset DEX. */
public final class SignatureRuntime {
    private static Class<?> module;
    private static byte[] installed, replacement;
    private static boolean enabled;
    private SignatureRuntime() {}

    public static synchronized void initialize(Context base) throws Exception {
        if (module != null) return;
        byte[] actual = base.getPackageManager().getPackageInfo(base.getPackageName(),
            PackageManager.GET_SIGNING_CERTIFICATES).signingInfo.getApkContentsSigners()[0].toByteArray();
        byte[] alternative = read(base, "demonstration-cert.der");
        InMemoryDexClassLoader loader = new InMemoryDexClassLoader(
            ByteBuffer.wrap(read(base, "signature-module.dex")), base.getClassLoader());
        Class<?> candidate = Class.forName("demo.payload.ModuleEntry", true, loader);
        candidate.getMethod("initialize", Context.class, byte[].class, byte[].class, String.class)
            .invoke(null, base, actual, alternative,
                base.getApplicationInfo().nativeLibraryDir + "/libpinecompat.so");
        installed = actual;
        replacement = alternative;
        module = candidate;
    }
    public static synchronized void setEnabled(boolean value) throws Exception {
        requireInitialized();
        module.getMethod("setEnabled", boolean.class).invoke(null, value);
        enabled = value;
    }
    public static boolean isEnabled() { return enabled; }
    public static byte[] installedCertificate() { requireInitialized(); return installed.clone(); }
    public static byte[] replacementCertificate() { requireInitialized(); return replacement.clone(); }
    public static String events() throws Exception {
        requireInitialized();
        return (String) module.getMethod("events").invoke(null);
    }
    private static void requireInitialized() {
        if (module == null) throw new IllegalStateException("SignatureRuntime.initialize must succeed first");
    }
    private static byte[] read(Context context, String name) throws Exception {
        try (InputStream in = context.getAssets().open(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }
}
