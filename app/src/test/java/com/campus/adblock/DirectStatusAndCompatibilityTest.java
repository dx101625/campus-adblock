package com.campus.adblock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Covers unified compatibility versions (P0-02), single-switch Home display consistency
 * under legacy backups/preferences, and Home direct-launch status explanations (P0-01).
 */
public class DirectStatusAndCompatibilityTest {

    private static JSONArray events(JSONObject... items) {
        JSONArray array = new JSONArray();
        for (JSONObject item : items) array.put(item);
        return array;
    }

    private static JSONObject event(String pkg, String kind, String detail, long time) throws Exception {
        return new JSONObject()
                .put("pkg", pkg)
                .put("kind", kind)
                .put("detail", detail)
                .put("time", time);
    }

    @Test public void singleSwitchDisplayMatchesRuntimeForLegacyLaunchAndProfileModes() {
        // Legacy backup with q.launch=shortcut and global preview must still show preview, never ads-only.
        assertEquals("preview", PreferenceRules.displayMode("preview", "preview", true));
        assertEquals("preview", PreferenceRules.displayMode("preview", "ads", true));
        assertEquals("preview", PreferenceRules.displayMode("preview", "device", false));
        // Legacy q.mode=device migrates to preview in both runtime and Home display.
        assertEquals("preview", PreferenceRules.displayMode("device", "device", true));
        assertEquals("preview", PreferenceRules.effectiveMode("device", true, false));
        // Master switch OFF always shows ads-only, even if a legacy profile had preview.
        assertEquals("ads", PreferenceRules.displayMode("ads", "preview", false));
        assertEquals("ads", PreferenceRules.displayMode("ads", "preview", true));
        assertEquals("ads", PreferenceRules.effectiveMode("ads", true, true));
    }

    @Test public void unifiedCompatibilityRegistryRecognizesOnlyVerifiedVersions() {
        for (String verified : new String[]{"1.144.0", "1.145.0", "1.146.0"}) {
            assertTrue(PreferenceRules.verifiedQiekj(verified));
            assertTrue(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_QIEKJ, verified));
            String summary = PreferenceRules.compatibilitySummary(PreferenceRules.PKG_QIEKJ, verified);
            assertTrue("Expected verified summary for " + verified + ": " + summary, summary.contains("当前版本已验证"));
            assertTrue(summary.contains("1.144.0 / 1.145.0 / 1.146.0"));
        }
        for (String unknown : new String[]{"1.143.0", "1.147.0", ""}) {
            assertFalse(PreferenceRules.verifiedQiekj(unknown));
            assertFalse(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_QIEKJ, unknown));
        }
        assertFalse(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_QIEKJ, null));
        String unknownQiekj = PreferenceRules.compatibilitySummary(PreferenceRules.PKG_QIEKJ, "1.147.0");
        assertTrue(unknownQiekj.contains("当前版本尚未验证"));
        assertTrue(unknownQiekj.contains("自动直达暂停"));

        assertTrue(PreferenceRules.verifiedZqxy("6.5.29"));
        assertTrue(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_ZQXY, "6.5.29"));
        assertFalse(PreferenceRules.verifiedZqxy("6.5.30"));
        assertFalse(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_ZQXY, "6.5.30"));
        assertFalse(PreferenceRules.isVerifiedVersion(PreferenceRules.PKG_ZQXY, null));
        String verifiedZqxy = PreferenceRules.compatibilitySummary(PreferenceRules.PKG_ZQXY, "6.5.29");
        assertTrue(verifiedZqxy.contains("当前版本已验证"));
        assertTrue(verifiedZqxy.contains("登录后待测"));
        assertTrue(PreferenceRules.compatibilitySummary(PreferenceRules.PKG_ZQXY, "6.5.30").contains("当前版本尚未验证"));
    }

    @Test public void directStatusDistinguishesEnvironmentBlockers() {
        DirectStatus.Summary noFramework = DirectStatus.summarize(
                false, false, false, false, true, "1.146.0", "preview", true, true, events());
        assertEquals(DirectStatus.KIND_FRAMEWORK_UNAVAILABLE, noFramework.kind);
        assertTrue(noFramework.title.contains("未连接"));

        DirectStatus.Summary missingScope = DirectStatus.summarize(
                true, false, false, false, true, "1.146.0", "preview", true, true, events());
        assertEquals(DirectStatus.KIND_SCOPE_MISSING, missingScope.kind);
        assertTrue(missingScope.title.contains("作用域"));

        DirectStatus.Summary adsOnly = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "ads", true, true, events());
        assertEquals(DirectStatus.KIND_AUTO_DISABLED, adsOnly.kind);
        assertTrue(adsOnly.title.contains("仅去广告"));
    }

    @Test public void directStatusDistinguishesUnverifiedMissingQrTimeoutFailureAndPreview() throws Exception {
        DirectStatus.Summary unverified = DirectStatus.summarize(
                true, false, false, true, true, "1.147.0", "preview", true, true, events());
        assertEquals(DirectStatus.KIND_UNVERIFIED_VERSION, unverified.kind);
        assertTrue(unverified.title.contains("版本未验证"));
        assertTrue(unverified.detail.contains("1.147.0"));

        DirectStatus.Summary missingQr = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", false, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_QR_MISSING,
                        "未保存设备码，已停在首页；请导入二维码或手动扫码一次", 1000L)));
        assertEquals(DirectStatus.KIND_QR_MISSING, missingQr.kind);
        assertTrue(missingQr.title.contains("未保存设备码"));
        assertEquals(1000L, missingQr.time);

        DirectStatus.Summary timeout = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_SCAN_TIMEOUT,
                        "设备识别超时（8秒未响应），已停在首页；请检查网络后重试，或手动扫码", 2000L)));
        assertEquals(DirectStatus.KIND_SCAN_TIMEOUT, timeout.kind);
        assertTrue(timeout.title.contains("超时"));
        assertTrue(timeout.detail.contains("超时"));

        DirectStatus.Summary failed = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_SCAN_FAILED,
                        "设备识别失败（服务端未返回设备信息），已停在首页；请核对设备码或手动扫码", 3000L)));
        assertEquals(DirectStatus.KIND_SCAN_FAILED, failed.kind);
        assertTrue(failed.title.contains("失败"));
        assertFalse("Non-timeout failure must not display timeout wording", failed.title.contains("超时"));
        assertFalse("Non-timeout failure must not display timeout wording", failed.detail.contains("超时"));

        DirectStatus.Summary preview = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_PREVIEW_READY,
                        "已到订单预览，已预选银联支付（优惠券手动，积分手动），等待手动确认付款", 4000L)));
        assertEquals(DirectStatus.KIND_PREVIEW_READY, preview.kind);
        assertTrue(preview.title.contains("订单预览"));
        assertEquals(4000L, preview.time);

        DirectStatus.Summary paymentUnavailable = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_PAYMENT_UNAVAILABLE,
                        "已到订单预览，但所选抖音支付当前不可用，已保留原App选项；请手动选择支付方式后付款", 5000L)));
        assertEquals(DirectStatus.KIND_PAYMENT_UNAVAILABLE, paymentUnavailable.kind);
        assertTrue(paymentUnavailable.title.contains("支付偏好不可用"));

        DirectStatus.Summary deviceBlocked = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_DEVICE_BLOCKED,
                        "已进入设备页，但所选 2 号机当前不可用，已停在设备页；请手动确认设备", 6000L)));
        assertEquals(DirectStatus.KIND_DEVICE_BLOCKED, deviceBlocked.kind);
        assertTrue(deviceBlocked.title.contains("设备页"));
        assertFalse(deviceBlocked.title.contains("超时"));

        DirectStatus.Summary advanceFailed = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_ADVANCE_FAILED,
                        "已进入设备页，但未能自动推进到订单预览；请核对机号与档位后手动点击下一步", 7000L)));
        assertEquals(DirectStatus.KIND_ADVANCE_FAILED, advanceFailed.kind);
        assertFalse("Advance failure must not claim timeout", advanceFailed.title.contains("超时"));
        assertFalse("Advance failure must not claim timeout", advanceFailed.detail.contains("超时"));

        // Android 7 (frameworkUnsupported=true) must not falsely claim framework disconnected.
        DirectStatus.Summary api24NoQr = DirectStatus.summarize(
                false, false, true, false, true, "1.146.0", "preview", false, true, events());
        assertEquals(DirectStatus.KIND_QR_MISSING, api24NoQr.kind);

        DirectStatus.Summary logOff = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, false, events());
        assertEquals(DirectStatus.KIND_LOG_DISABLED, logOff.kind);
    }

    @Test public void subsequentAdOrOtherAppEventsDoNotHideDirectLaunchReason() throws Exception {
        JSONArray list = events(
                event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_QR_MISSING,
                        "未保存设备码，已停在首页；请导入二维码或手动扫码一次", 1000L),
                event(PreferenceRules.PKG_QIEKJ, "ad_blocked", "已阻止全屏广告页面启动", 1200L),
                event(PreferenceRules.PKG_ZQXY, "jump_blocked", "已拦截跳转到淘宝", 1500L)
        );
        DirectStatus.Summary summary = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", false, true, list);
        assertEquals(DirectStatus.KIND_QR_MISSING, summary.kind);
        assertEquals(1000L, summary.time);
    }

    @Test public void staleEventsUpdateOnceConditionIsResolvedAndNeverLeakPrivateData() throws Exception {
        // After user saves a QR in module, stale qr_missing prompts restart instead of claiming missing QR.
        DirectStatus.Summary afterSave = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_QR_MISSING, "未保存设备码", 1000L)));
        assertEquals(DirectStatus.KIND_WAITING, afterSave.kind);
        assertTrue(afterSave.title.contains("重启"));

        // Stale unverified_version does not linger once installed version is verified.
        DirectStatus.Summary afterVerified = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_UNVERIFIED_VERSION, "旧版本未验证", 1000L)));
        assertEquals(DirectStatus.KIND_WAITING, afterVerified.kind);

        // Private tokens/URLs are always sanitized even if passed into event detail.
        DirectStatus.Summary sanitized = DirectStatus.summarize(
                true, false, false, true, true, "1.146.0", "preview", true, true,
                events(event(PreferenceRules.PKG_QIEKJ, DirectStatus.KIND_SCAN_FAILED,
                        "失败 https://h5.qiekj.com/skip?NQT=secret123 orderId=998877 token=abc", 2000L)));
        assertFalse(sanitized.detail.contains("secret123"));
        assertFalse(sanitized.detail.contains("998877"));
        assertFalse(sanitized.detail.contains("abc"));
    }
}
