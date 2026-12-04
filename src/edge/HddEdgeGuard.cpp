/*
 * HDD 边缘防误触 —— 原生层实现（InputReader 阶段）
 *
 * 【为什么要在这一层做】
 * 用户要求「App 层面不知道这部分区域有点击事件」，只有 InputReader 能做到：
 * 事件在这里就被丢弃，不会进 InputDispatcher，App 完全收不到。
 *
 * 【三个要解决的问题】
 *   ① 拿手机时手掌碰边缘 → 误触
 *   ② 左右滑返回时同步触发 App 点击（抖音评论→进别人主页）
 *   ③ 底部上滑进后台时触发底栏 TAB（QQ 上滑稳定触发）
 *
 * 【核心策略：边缘带内只放行 SWIPE，丢弃 TAP】
 *   边缘带内：
 *     · TAP（点击）        → 丢弃  ← 解决 ①②③
 *     · SWIPE（滑动）      → 放行  ← 保留边缘返回手势
 *     · TAP_DRAG           → 丢弃  ← 「按下去再滑」也是误触
 *     · 多指（PINCH 等）   → 放行  ← 缩放操作不该被拦
 *
 * 【集成位置】
 *   frameworks/native/services/inputflinger/reader/mapper/TouchInputMapper.cpp
 *   在 PointerGesture 判定完成、事件发出之前插入判断。
 */

#include <android-base/properties.h>
#include <cstdint>

namespace android {

// ============================================================
// 配置（可运行时改，也可编译期定死）
// ============================================================
struct HddEdgeGuardConfig {
    bool enabled = true;

    // 边缘带宽度占屏幕短边的比例（MIUI 约 3-4%）
    float edgeRatio = 0.035f;

    // 上下是否也防护
    bool guardBottom = true;   // 底部上滑区域（治 QQ 误触 TAB）
    bool guardTop = false;     // 一般不需要

    // 最小边缘带像素（防止小屏上比例算出来太小）
    int32_t minEdgePx = 24;

    // 最大边缘带像素（防止大屏上比例算出来太大）
    int32_t maxEdgePx = 72;

    // 是否放行多指操作（缩放不该被拦）
    bool allowMultiTouch = true;

    // 调试日志
    bool debugLog = false;
};

// ============================================================
// 运行时配置读取（从系统属性，方便不改代码调参数）
// ============================================================
static HddEdgeGuardConfig gConfig;
static bool gConfigLoaded = false;

static void loadConfig() {
    if (gConfigLoaded) return;
    gConfig.enabled      = android::base::GetBoolProperty("persist.hdd.edgeguard.enabled", true);
    gConfig.edgeRatio    = android::base::GetFloatProperty("persist.hdd.edgeguard.ratio", 0.035f);
    gConfig.guardBottom  = android::base::GetBoolProperty("persist.hdd.edgeguard.bottom", true);
    gConfig.guardTop     = android::base::GetBoolProperty("persist.hdd.edgeguard.top", false);
    gConfig.minEdgePx    = android::base::GetIntProperty("persist.hdd.edgeguard.minpx", 24);
    gConfig.maxEdgePx    = android::base::GetIntProperty("persist.hdd.edgeguard.maxpx", 72);
    gConfig.allowMultiTouch = android::base::GetBoolProperty("persist.hdd.edgeguard.multitouch", true);
    gConfig.debugLog     = android::base::GetBoolProperty("persist.hdd.edgeguard.debug", false);
    gConfigLoaded = true;
}

// ============================================================
// 计算边缘带宽度
// ============================================================
static int32_t computeEdgePx(int32_t surfaceWidth, int32_t surfaceHeight) {
    int32_t shortSide = surfaceWidth < surfaceHeight ? surfaceWidth : surfaceHeight;
    int32_t px = static_cast<int32_t>(shortSide * gConfig.edgeRatio);
    if (px < gConfig.minEdgePx) px = gConfig.minEdgePx;
    if (px > gConfig.maxEdgePx) px = gConfig.maxEdgePx;
    return px;
}

// ============================================================
// 判断点是否在边缘带内
// ============================================================
static bool isInEdgeZone(float x, float y,
                          int32_t surfaceWidth, int32_t surfaceHeight,
                          int32_t edgePx) {
    // 左右边缘
    if (x < edgePx || x > surfaceWidth - edgePx) return true;
    // 底部
    if (gConfig.guardBottom && y > surfaceHeight - edgePx) return true;
    // 顶部
    if (gConfig.guardTop && y < edgePx) return true;
    return false;
}

// ============================================================
// 核心判断：这个手势该不该丢弃
//
// @param gestureMode     PointerGesture 的模式（来自 TouchInputMapper）
// @param downX/downY     按下点坐标（surface 坐标系）
// @param surfaceWidth/Height  屏幕尺寸
// @param pointerCount    手指数量
// @return true = 丢弃（不发给 App）
// ============================================================
enum class HddGestureMode {
    UNKNOWN = 0,
    TAP,
    TAP_DRAG,
    SWIPE,
    FREEFORM,
    PINCH,
    STYLUS_TAP,
    STYLUS_TAP_DRAG,
};

static bool shouldDropEdgeEvent(HddGestureMode gestureMode,
                                float downX, float downY,
                                int32_t surfaceWidth, int32_t surfaceHeight,
                                int32_t pointerCount) {
    loadConfig();
    if (!gConfig.enabled) return false;

    // 多指放行（缩放、双指滑动等）
    if (pointerCount > 1 && gConfig.allowMultiTouch) return false;

    // 触控笔放行（笔是精确操作，不该拦）
    if (gestureMode == HddGestureMode::STYLUS_TAP ||
        gestureMode == HddGestureMode::STYLUS_TAP_DRAG) return false;

    int32_t edgePx = computeEdgePx(surfaceWidth, surfaceHeight);

    // 手指是否从边缘带开始
    if (!isInEdgeZone(downX, downY, surfaceWidth, surfaceHeight, edgePx)) {
        return false;   // 不在边缘带，正常处理
    }

    // 在边缘带内：
    switch (gestureMode) {
        case HddGestureMode::TAP:
        case HddGestureMode::TAP_DRAG:
            // 点击 / 按下拖动 → 丢弃
            // 解决：手掌误触、抖音评论点进主页、QQ 上滑触发 TAB
            if (gConfig.debugLog) {
                ALOGD("HddEdgeGuard: DROP %s at (%.0f,%.0f) edge=%d",
                      gestureMode == HddGestureMode::TAP ? "TAP" : "TAP_DRAG",
                      downX, downY, edgePx);
            }
            return true;

        case HddGestureMode::SWIPE:
        case HddGestureMode::FREEFORM:
        case HddGestureMode::PINCH:
            // 滑动 / 自由移动 / 缩放 → 放行
            // 保证边缘返回手势正常工作
            return false;

        default:
            return false;
    }
}

}  // namespace android
