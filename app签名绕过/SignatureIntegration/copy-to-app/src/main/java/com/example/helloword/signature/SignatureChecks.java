package com.example.helloword.signature;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

/** Run on the main thread in a quiet test app; leaves replacement disabled. */
public final class SignatureChecks {
    private SignatureChecks() {}
    public static JSONObject run(Context context) throws Exception {
        String actual = sha256(SignatureRuntime.installedCertificate());
        String substitute = sha256(SignatureRuntime.replacementCertificate());
        if (actual.equals(substitute)) throw new IllegalStateException("Certificates A and B must differ");
        JSONArray stages = new JSONArray(); boolean all = true;
        boolean[] modes = {false, true, false};
        String[] names = {"before", "enabled", "disabled-again"};
        try {
            for (int i = 0; i < modes.length; i++) {
                SignatureRuntime.setEnabled(modes[i]);
                JSONObject s = snapshot(context);
                String expected = modes[i] ? substitute : actual;
                boolean passed = expected.equals(s.getString("legacy"))
                    && expected.equals(s.getString("current")) && expected.equals(s.getString("history"))
                    && s.getBoolean("zeroSelf") == modes[i] && !s.getBoolean("zeroControl")
                    && actual.equals(s.getString("combinedLegacy"));
                stages.put(s.put("stage", names[i]).put("passed", passed));
                all &= passed;
            }
        } finally { SignatureRuntime.setEnabled(false); }
        return new JSONObject().put("package", context.getPackageName()).put("checks", 18)
            .put("passed", all).put("installedCertificateSha256", actual)
            .put("demoCertificateSha256", substitute).put("stages", stages);
    }
    public static JSONObject snapshot(Context context) throws Exception {
        PackageManager pm = context.getPackageManager(); String own = context.getPackageName();
        PackageInfo old = pm.getPackageInfo(own, 0x40), now = pm.getPackageInfo(own, 0x08000000);
        return new JSONObject().put("enabled", SignatureRuntime.isEnabled())
            .put("legacy", digest(old.signatures))
            .put("current", digest(now.signingInfo.getApkContentsSigners()))
            .put("history", digest(now.signingInfo.getSigningCertificateHistory()))
            .put("zeroSelf", pm.hasSigningCertificate(own, new byte[32], PackageManager.CERT_INPUT_SHA256))
            .put("zeroControl", pm.hasSigningCertificate("android", new byte[32], PackageManager.CERT_INPUT_SHA256))
            .put("combinedLegacy", digest(pm.getPackageInfo(own, 0x08000040).signatures));
    }
    private static String digest(Signature[] values) throws Exception {
        return values == null || values.length == 0 ? "none" : sha256(values[0].toByteArray());
    }
    public static String sha256(byte[] data) throws Exception {
        StringBuilder out = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(data))
            out.append(String.format("%02x", b & 255));
        return out.toString();
    }
}
