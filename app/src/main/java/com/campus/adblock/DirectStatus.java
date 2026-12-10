package com.campus.adblock;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Pure summary rules for explaining on the Home dashboard why automatic direct launch
 * succeeded, stopped midway, or did not run. Never includes QR, account, or order data.
 */
public final class DirectStatus {
    public static final String KIND_QR_MISSING = "qr_missing";
    public static final String KIND_QR_INVALID = "qr_invalid";
    public static final String KIND_UNVERIFIED_VERSION = "unverified_version";
    public static final String KIND_COMPATIBILITY = "compatibility";
    public static final String KIND_SCAN_STARTED = "scan_started";
    public static final String KIND_SCAN_TIMEOUT = "scan_timeout";
    public static final String KIND_SCAN_FAILED = "scan_failed";
    public static final String KIND_SCAN_MANUAL = "scan_manual";
    public static final String KIND_SCAN_SUCCESS = "scan_success";
    public static final String KIND_DEVICE_BLOCKED = "device_blocked";
    public static final String KIND_ADVANCE_FAILED = "advance_failed";
    public static final String KIND_PREVIEW_READY = "preview_ready";
    public static final String KIND_PAYMENT_UNAVAILABLE = "payment_unavailable";
    public static final String KIND_SELECTION = "selection";
    public static final String KIND_AUTO_DISABLED = "auto_disabled";
    public static final String KIND_PROFILE_LAUNCH = "profile_launch";
    public static final String KIND_CONFIGURATION = "configuration";
    public static final String KIND_AUTO_PAUSED = "auto_paused";

    public static final String KIND_FRAMEWORK_UNAVAILABLE = "framework_unavailable";
    public static final String KIND_SCOPE_MISSING = "scope_missing";
    public static final String KIND_NOT_INSTALLED = "not_installed";
    public static final String KIND_LOG_DISABLED = "log_disabled";
    public static final String KIND_WAITING = "waiting";

    private static final Set<String> DIRECT_KINDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            KIND_QR_MISSING,
            KIND_QR_INVALID,
            KIND_UNVERIFIED_VERSION,
            KIND_COMPATIBILITY,
            KIND_SCAN_STARTED,
            KIND_SCAN_TIMEOUT,
            KIND_SCAN_FAILED,
            KIND_SCAN_MANUAL,
            KIND_SCAN_SUCCESS,
            KIND_DEVICE_BLOCKED,
            KIND_ADVANCE_FAILED,
            KIND_PREVIEW_READY,
            KIND_PAYMENT_UNAVAILABLE,
            KIND_SELECTION,
            KIND_AUTO_DISABLED,
            KIND_PROFILE_LAUNCH,
            KIND_CONFIGURATION,
            KIND_AUTO_PAUSED
    )));

    public static final class Summary {
        public final String title;
        public final String detail;
        public final long time;
        public final String kind;

        public Summary(String title, String detail, long time, String kind) {
            this.title = title;
            this.detail = RuntimeEvents.clean(detail);
            this.time = time;
            this.kind = kind;
        }
    }

    private DirectStatus() {}

    public static boolean isDirectEvent(String kind) {
        return kind != null && DIRECT_KINDS.contains(kind);
    }

    public static String titleForKind(String kind) {
        if (kind == null) return "最近一次执行";
        return switch (kind) {
            case KIND_PREVIEW_READY -> "已到订单预览";
            case KIND_PAYMENT_UNAVAILABLE -> "已到订单预览 · 支付偏好不可用";
            case KIND_QR_MISSING -> "未保存设备码，未自动直达";
            case KIND_QR_INVALID -> "设备码格式无效，未自动直达";
            case KIND_UNVERIFIED_VERSION, KIND_COMPATIBILITY -> "版本未验证，自动直达已暂停";
            case KIND_SCAN_TIMEOUT -> "设备识别超时，已停在首页";
            case KIND_SCAN_FAILED -> "设备识别失败，已停在首页";
            case KIND_SCAN_MANUAL -> "该设备码需手动扫码";
            case KIND_SCAN_STARTED -> "正在识别设备码";
            case KIND_SCAN_SUCCESS -> "已进入设备页，尚未到达预览";
            case KIND_DEVICE_BLOCKED -> "已到设备页 · 目标机号不可用";
            case KIND_ADVANCE_FAILED -> "已到设备页，未自动推进";
            case KIND_AUTO_DISABLED -> "自动跳转已关闭 · 仅去广告";
            case KIND_PROFILE_LAUNCH -> "已应用本次设备档案";
            case KIND_CONFIGURATION -> "配置同步不可用";
            case KIND_SELECTION -> "已应用订单偏好";
            default -> "最近一次执行";
        };
    }

    public static Summary summarize(
            boolean frameworkActive,
            boolean frameworkChecking,
            boolean frameworkUnsupported,
            boolean qiekjInScope,
            boolean qiekjInstalled,
            String qiekjVersion,
            String effectiveMode,
            boolean hasModuleQr,
            boolean logEnabled,
            JSONArray events
    ) {
        JSONObject latestDirect = null;
        JSONObject latestNonLoaded = null;
        if (events != null) {
            for (int i = events.length() - 1; i >= 0; i--) {
                JSONObject item = events.optJSONObject(i);
                if (item == null) continue;
                String kind = item.optString("kind", "");
                if (latestNonLoaded == null && !"loaded".equals(kind)) {
                    latestNonLoaded = item;
                }
                if (latestDirect == null && PreferenceRules.PKG_QIEKJ.equals(item.optString("pkg", ""))
                        && isDirectEvent(kind)) {
                    latestDirect = item;
                }
                if (latestDirect != null && latestNonLoaded != null) break;
            }
        }

        if (!frameworkActive && !frameworkChecking && !frameworkUnsupported) {
            return new Summary(
                    "未连接到框架，模块暂未生效",
                    "请在 LSPosed 中启用本模块、勾选胖乖生活作用域，再完全退出并重启胖乖生活。",
                    0L,
                    KIND_FRAMEWORK_UNAVAILABLE
            );
        }

        if (frameworkActive && !qiekjInScope) {
            return new Summary(
                    "胖乖生活作用域未生效",
                    "模块已激活，但尚未勾选胖乖生活。请在 LSPosed 作用域中勾选胖乖生活并重启目标 App。",
                    0L,
                    KIND_SCOPE_MISSING
            );
        }

        if (!qiekjInstalled) {
            if (latestNonLoaded != null) {
                return new Summary(
                        "最近一次执行",
                        latestNonLoaded.optString("detail", ""),
                        latestNonLoaded.optLong("time", 0L),
                        latestNonLoaded.optString("kind", "")
                );
            }
            return new Summary(
                    "未安装胖乖生活",
                    "安装并登录胖乖生活后，可在这里查看自动直达与去广告的执行结果。",
                    0L,
                    KIND_NOT_INSTALLED
            );
        }

        String mode = PreferenceRules.effectiveMode(effectiveMode);
        if ("ads".equals(mode)) {
            long time = (latestDirect != null && KIND_AUTO_DISABLED.equals(latestDirect.optString("kind", "")))
                    ? latestDirect.optLong("time", 0L) : 0L;
            return new Summary(
                    titleForKind(KIND_AUTO_DISABLED),
                    "当前仅去广告，不执行自动识码和预选；如需自动直达，请到「功能 → 使用习惯」开启。",
                    time,
                    KIND_AUTO_DISABLED
            );
        }

        if (!PreferenceRules.verifiedQiekj(qiekjVersion)) {
            boolean matchesEvent = latestDirect != null
                    && (KIND_UNVERIFIED_VERSION.equals(latestDirect.optString("kind", ""))
                    || KIND_COMPATIBILITY.equals(latestDirect.optString("kind", "")));
            String versionLabel = (qiekjVersion == null || qiekjVersion.isEmpty()) ? "未知" : "v" + qiekjVersion;
            String detail = matchesEvent
                    ? latestDirect.optString("detail", "")
                    : "当前胖乖 " + versionLabel + " 尚未验证（已验证："
                    + PreferenceRules.verifiedVersionsText(PreferenceRules.PKG_QIEKJ)
                    + "），自动直达已暂停，广告拦截仍按匹配执行；请手动扫码。";
            long time = matchesEvent ? latestDirect.optLong("time", 0L) : 0L;
            return new Summary(titleForKind(KIND_UNVERIFIED_VERSION), detail, time, KIND_UNVERIFIED_VERSION);
        }

        if (latestDirect != null) {
            String kind = latestDirect.optString("kind", "");
            boolean stale = KIND_AUTO_DISABLED.equals(kind)
                    || KIND_UNVERIFIED_VERSION.equals(kind)
                    || KIND_COMPATIBILITY.equals(kind)
                    || KIND_AUTO_PAUSED.equals(kind);
            if (!stale) {
                if ((KIND_QR_MISSING.equals(kind) || KIND_QR_INVALID.equals(kind)) && hasModuleQr) {
                    return new Summary(
                            "已保存设备码，请重启胖乖生活",
                            "模块已保存新的默认设备码；完全退出并重开胖乖生活后将自动直达订单预览。",
                            0L,
                            KIND_WAITING
                    );
                }
                return new Summary(
                        titleForKind(kind),
                        latestDirect.optString("detail", ""),
                        latestDirect.optLong("time", 0L),
                        kind
                );
            }
        }

        if (!logEnabled) {
            return new Summary(
                    "运行记录已关闭",
                    "已在「配置与诊断」关闭模块日志与运行摘要；重新开启并重启胖乖生活后可查看直达原因。",
                    0L,
                    KIND_LOG_DISABLED
            );
        }

        if (!hasModuleQr) {
            return new Summary(
                    "未保存设备码，未自动直达",
                    "如未在胖乖内扫过设备码，打开胖乖将停在首页。可到「功能 → 设备码与常用设备」导入二维码图片，或在胖乖中手动扫码一次。",
                    0L,
                    KIND_QR_MISSING
            );
        }

        return new Summary(
                "等待胖乖生活运行记录",
                "已保存设备码且当前版本已验证；完全退出并重开胖乖生活后，可在这里查看最后一步与结果。",
                0L,
                KIND_WAITING
        );
    }
}
