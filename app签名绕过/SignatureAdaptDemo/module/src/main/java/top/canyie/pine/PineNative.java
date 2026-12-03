// Adapted from the locally recovered sample. See THIRD_PARTY_NOTES.md.
package top.canyie.pine;

import top.canyie.pine.Pine;

/* Recovered sample source; see THIRD_PARTY_NOTES.md. */
public final class PineNative {
    private static volatile boolean loaded;

    private PineNative() {
    }

    public static synchronized boolean init() {
        try {
            if (!loaded) {
                Pine.LibLoader libLoader = PineConfig.libLoader;
                if (libLoader != null) {
                    libLoader.loadLib();
                }
                loaded = true;
            }
        } catch (Throwable th) {
            throw th;
        }
        return initHooker();
    }

    private static native boolean initHooker();
}
