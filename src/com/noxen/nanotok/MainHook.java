package com.noxen.nanotok;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.telephony.TelephonyManager;

import java.net.HttpURLConnection;
import java.net.URL;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static String buildDomain(String... parts) {
        return String.join(".", parts);
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.contains("musically") && !lpparam.packageName.contains("trill")) {
            return;
        }

        hookTelephony(lpparam.classLoader);
        hookGoogleAuth(lpparam.classLoader);
        hookClipboard(lpparam.classLoader);
    }

    private void hookTelephony(ClassLoader cl) {
        XposedHelpers.findAndHookMethod(TelephonyManager.class, "getSimCountryIso", XC_MethodReplacement.returnConstant("kz"));
        XposedHelpers.findAndHookMethod(TelephonyManager.class, "getNetworkCountryIso", XC_MethodReplacement.returnConstant("kz"));
        XposedHelpers.findAndHookMethod(TelephonyManager.class, "getSimOperator", XC_MethodReplacement.returnConstant("40101"));
        XposedHelpers.findAndHookMethod(TelephonyManager.class, "getNetworkOperator", XC_MethodReplacement.returnConstant("40101"));
        XposedHelpers.findAndHookMethod(TelephonyManager.class, "getSimOperatorName", XC_MethodReplacement.returnConstant("Beeline KZ"));
    }

    private void hookGoogleAuth(ClassLoader cl) {
        try {
            Class<?> googleApiAvailability = XposedHelpers.findClassIfExists("com.google.android.gms.common.GoogleApiAvailability", cl);
            if (googleApiAvailability != null) {
                XposedHelpers.findAndHookMethod(
                    googleApiAvailability,
                    "isGooglePlayServicesAvailable",
                    android.content.Context.class,
                    XC_MethodReplacement.returnConstant(1)
                );
            }
        } catch (Throwable ignored) {}
    }

    private void hookClipboard(ClassLoader cl) {
        final String d1 = buildDomain("vt", "tiktok", "com");
        final String d2 = buildDomain("vm", "tiktok", "com");
        final String d3 = buildDomain("tiktok", "com");

        XposedHelpers.findAndHookMethod(
            ClipboardManager.class,
            "setPrimaryClip",
            ClipData.class,
            new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    ClipData clip = (ClipData) param.args[0];
                    if (clip == null || clip.getItemCount() == 0) return;

                    CharSequence text = clip.getItemAt(0).getText();
                    if (text == null) return;

                    String raw = text.toString();
                    if (raw.contains(d1) || raw.contains(d2) || raw.contains(d3)) {
                        String cleaned = resolveAndCleanUrl(raw, d1, d2);
                        if (cleaned != null && !cleaned.equals(raw)) {
                            param.args[0] = ClipData.newPlainText("NanoTok Clean Link", cleaned);
                        }
                    }
                }
            }
        );
    }

    private String resolveAndCleanUrl(String input, String short1, String short2) {
        String proto = "ht" + "tps://";
        try {
            int idx = input.indexOf(proto);
            if (idx == -1) return input;
            String urlStr = input.substring(idx).split("\\s+")[0];

            if (urlStr.contains(short1) || urlStr.contains(short2)) {
                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(3000);
                String redirect = conn.getHeaderField("Location");
                conn.disconnect();
                if (redirect != null && redirect.startsWith(proto)) {
                    urlStr = redirect;
                }
            }

            int qIndex = urlStr.indexOf('?');
            if (qIndex != -1) {
                urlStr = urlStr.substring(0, qIndex);
            }
            return urlStr;
        } catch (Throwable e) {
            int qIndex = input.indexOf('?');
            return (qIndex != -1) ? input.substring(0, qIndex) : input;
        }
    }
}
