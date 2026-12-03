package top.canyie.pine;

import android.os.Build;

/** Local configuration replacement: no dependency on the sample's Netvm loader. */
public final class PineConfig {
    public static boolean antiChecks=false;
    public static boolean debug=false;
    public static boolean debuggable=false;
    public static boolean disableHiddenApiPolicy=true;
    public static boolean disableHiddenApiPolicyForPlatformDomain=true;
    public static boolean disableHooks=false;
    public static Pine.LibLoader libLoader;
    public static int sdkLevel=Build.VERSION.SDK_INT;
    public static boolean useFastNative=false;
    private PineConfig() {}
}
