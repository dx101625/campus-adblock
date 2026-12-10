package com.campus.adblock;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pure rules shared by runtime configuration, UI status, and import validation. */
public final class PreferenceRules {
    public static final String PKG_QIEKJ = "com.qiekj.user";
    public static final String PKG_ZQXY = "com.klcxkj.zqxy";
    public static final List<String> VERIFIED_QIEKJ_VERSIONS =
            Collections.unmodifiableList(Arrays.asList("1.144.0", "1.145.0", "1.146.0"));
    public static final List<String> VERIFIED_ZQXY_VERSIONS =
            Collections.unmodifiableList(Collections.singletonList("6.5.29"));

    private PreferenceRules() {}
    public static String mode(boolean scan, boolean advance) { return !scan ? "ads" : advance ? "preview" : "device"; }
    public static boolean validMode(String value) { return "preview".equals(value) || "device".equals(value) || "ads".equals(value); }
    /** Single-switch effective mode shared by runtime hooks, Home dashboard, and diagnostics. */
    public static String effectiveMode(String globalMode) { return "ads".equals(globalMode) ? "ads" : "preview"; }
    public static String effectiveMode(String requestedMode, boolean scan, boolean advance) {
        return effectiveMode(validMode(requestedMode) ? requestedMode : mode(scan, advance));
    }
    /**
     * Effective display mode for the simplified single-switch behavior.
     * Legacy {@code q.launch=shortcut} and per-device {@code options.mode} no longer override the master switch.
     */
    public static String displayMode(String globalMode, String profileMode, boolean shortcutOnly) {
        return effectiveMode(globalMode);
    }
    public static String launchMode(String global, String profile, boolean shortcutOnly, boolean explicitEntry) {
        if (!explicitEntry && (shortcutOnly || "ads".equals(global))) return "ads";
        return validMode(profile) ? profile : global;
    }
    public static boolean changedQuote(long oldCents, double oldDuration, long newCents, double newDuration) {
        return oldCents != newCents || Math.abs(oldDuration - newDuration) > .000001;
    }
    public static boolean grantValid(long issued, long expires, long now) {
        return issued <= now && expires > now && expires - issued <= 300_000L && now - issued <= 300_000L;
    }
    /** Mutates only the matched one-use grant. Caller persists this under its synchronized store lock. */
    public static boolean consumeGrant(org.json.JSONObject grants,String source,String destination,long now) {
        String key=source+"/"+destination;org.json.JSONObject grant=grants.optJSONObject(key);
        boolean allowed=grant!=null&&grantValid(grant.optLong("issued"),grant.optLong("expires"),now)&&grant.optInt("remaining",0)!=0;
        if(allowed&&grant.optInt("remaining")==1)grants.remove(key);
        return allowed;
    }
    public static List<String> verifiedVersions(String pkg) {
        if (PKG_QIEKJ.equals(pkg)) return VERIFIED_QIEKJ_VERSIONS;
        if (PKG_ZQXY.equals(pkg)) return VERIFIED_ZQXY_VERSIONS;
        return Collections.emptyList();
    }
    public static boolean isVerifiedVersion(String pkg, String version) {
        return version != null && verifiedVersions(pkg).contains(version);
    }
    public static String verifiedVersionsText(String pkg) {
        return String.join(" / ", verifiedVersions(pkg));
    }
    public static String compatibilitySummary(String pkg, String installedVersion) {
        if (installedVersion == null || installedVersion.isEmpty() || "未安装".equals(installedVersion)) {
            return "未安装（已验证：" + verifiedVersionsText(pkg) + "）";
        }
        String verifiedList = verifiedVersionsText(pkg);
        if (isVerifiedVersion(pkg, installedVersion)) {
            if (PKG_ZQXY.equals(pkg)) {
                return "当前版本已验证（已验证：" + verifiedList + "；加载与开屏跳过已验，登录后待测）";
            }
            return "当前版本已验证（已验证：" + verifiedList + "；吹风设备页直达与去广告）";
        }
        if (PKG_QIEKJ.equals(pkg)) {
            return "当前版本尚未验证（已验证：" + verifiedList + "；自动直达暂停，广告规则仍按匹配执行）";
        }
        return "当前版本尚未验证（已验证：" + verifiedList + "；广告规则仍按匹配执行）";
    }
    public static boolean verifiedQiekj(String version) { return isVerifiedVersion(PKG_QIEKJ, version); }
    public static boolean verifiedZqxy(String version) { return isVerifiedVersion(PKG_ZQXY, version); }
    public static int paymentMethod(String key) {
        if ("unionpay".equals(key)) return 52;
        if ("alipay".equals(key)) return 13;
        if ("wechat".equals(key)) return 32;
        if ("douyin".equals(key)) return 2101;
        return -1;
    }
    public static boolean allowedPromotion(int type, boolean coupon, boolean points) {
        return (coupon && (type == 3 || type == 6 || type == 7)) || (points && type == 8);
    }
    public static boolean blockDestination(boolean enabled, boolean destinationMatches, boolean allowed,
                                           boolean strict, boolean advertisingCaller) {
        return enabled && destinationMatches && !allowed && (strict || advertisingCaller);
    }
    public static Set<String> packageSet(String raw) {
        Set<String> out = new HashSet<>();
        if (raw != null) for (String p : raw.split(",")) if (p.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+")) out.add(p);
        return out;
    }
}
