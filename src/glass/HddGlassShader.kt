/*
 * HDD 液态玻璃着色器 v3
 *
 * 【算法来源】
 *   kyant/Backdrop (Apache-2.0) — circleMap 圆弧 + 内部透传 + depthEffect 径向
 *   QmDeve/AndroidLiquidGlassView (MIT) — 完整 AGSL + 调好的参数
 *
 * 【v3 相比 v2 的修正（用户实测反馈）】
 *   ① 删掉暗化：DIM_A 0.75 → 0（这是致命错误，让玻璃变黑块）
 *   ② 内部透传：if (-sd >= refractionHeight) return content.eval(coord)
 *   ③ circleMap 圆弧：1 - sqrt(1-x²)，不是 band³
 *   ④ depthEffect 径向分量：产生凸透镜放大感
 *   ⑤ 高光接重力传感器：angle 由 TYPE_GRAVITY 驱动
 *   ⑥ 着色改冷白：(0.94, 0.972, 1.0)，浓度 0.06
 *   ⑦ 色散降到 0.10（5 次采样，不是 7 次）
 *   ⑧ 折射加强：refH 30dp / refOff 104dp
 */
package com.hdd.glass

import android.graphics.RuntimeShader
import android.os.Build
import android.view.Surface
import kotlin.math.min

object HddGlassShader {

    // ============================================================
    // 参数（实测最佳值）
    // ============================================================

    /** 折射高度：离边缘多宽的带内做折射。30dp */
    const val REFRACTION_HEIGHT_DP = 30f

    /** 折射偏移：最强处偏移多少像素。104dp */
    const val REFRACTION_OFFSET_DP = 104f

    /** 深度效果：径向分量强度，产生凸透镜感。0.34 */
    const val DEPTH_EFFECT = 0.34f

    /** 色散强度（很弱）。0.10 */
    const val DISPERSION = 0.10f

    /** 冷白着色 */
    const val TINT_R = 0.94f
    const val TINT_G = 0.972f
    const val TINT_B = 1.0f
    const val TINT_ALPHA = 0.06f

    /** 高光强度 / 衰减 */
    const val HIGHLIGHT_STRENGTH = 1.25f
    const val HIGHLIGHT_FALLOFF = 1.85f

    /** 描边 */
    const val STROKE_ALPHA = 0.24f

    /**
     * 内阴影（对齐官方 InnerShadow）
     *
     * 官方参数：radius = 24dp, offset = (0, 24dp), color = Black@15%
     * 作用：让玻璃「有厚度」，比我们原来的像素高光更自然。
     */
    const val INNER_SHADOW_RADIUS_DP = 24f
    const val INNER_SHADOW_OFFSET_Y_DP = 24f
    const val INNER_SHADOW_ALPHA = 0.15f

    /** 给 shader 内部用的常量（AGSL 不能直接引用 Kotlin 常量）*/
    private const val INNER_SHADOW_ALPHA_CONST = 0.15f

    // ============================================================
    // AGSL 主着色器（严格照 kyant + QmDeve）
    // ============================================================

    /**
     * 完整液态玻璃
     *
     * uniform 说明：
     *   content            —— 背景纹理（BitmapShader 输入）
     *   size / offset      —— 玻璃区域尺寸和偏移
     *   cornerRadii        —— 四角半径 (TL, TR, BR, BL)
     *   refractionHeight   —— 边缘折射带宽度（像素）
     *   refractionAmount   —— 折射偏移量（像素）
     *   depthEffect        —— 径向分量强度 0..1
     *   chromaticAberration—— 色散强度
     *   tintColor/tintAlpha—— 冷白着色
     *   highlightAngle     —— 高光角度（弧度，由重力传感器驱动）
     *   highlightFalloff   —— 高光衰减指数
     *   highlightStrength  —— 高光强度
     */
    const val LIQUID = """
        uniform shader content;
        uniform float2 size;
        uniform float2 offset;
        uniform float4 cornerRadii;
        uniform float refractionHeight;
        uniform float refractionAmount;
        uniform float depthEffect;
        uniform float chromaticAberration;
        uniform float3 tintColor;
        uniform float tintAlpha;
        uniform float highlightAngle;
        uniform float highlightFalloff;
        uniform float highlightStrength;

        // ---------- SDF ----------
        float radiusAt(float2 coord, float4 radii) {
            if (coord.x >= 0.0) {
                if (coord.y <= 0.0) return radii.y;
                else return radii.z;
            } else {
                if (coord.y <= 0.0) return radii.x;
                else return radii.w;
            }
        }

        float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
            float2 q = abs(coord) - (halfSize - float2(radius));
            float outside = length(max(q, 0.0)) - radius;
            float inside = min(max(q.x, q.y), 0.0);
            return outside + inside;
        }

        float safeSign(float v) { return v < 0.0 ? -1.0 : 1.0; }

        float2 safeNormalize(float2 v, float2 fallback) {
            float len = length(v);
            return len > 0.001 ? v / len : fallback;
        }

        float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
            float2 q = abs(coord) - (halfSize - float2(radius));
            if (q.x >= 0.0 || q.y >= 0.0) {
                float2 outside = max(q, 0.0);
                float olen = length(outside);
                if (olen > 0.001) return sign(coord) * (outside / olen);
                float useX = step(q.y, q.x);
                return float2(useX * safeSign(coord.x), (1.0 - useX) * safeSign(coord.y));
            } else {
                float gx = step(q.y, q.x);
                return sign(coord) * float2(gx, 1.0 - gx);
            }
        }

        // ★ 圆弧衰减 —— kyant 的灵魂
        float circleMap(float x) {
            return 1.0 - sqrt(1.0 - x * x);
        }

        half4 main(float2 coord) {
            float2 halfSize = size * 0.5;
            float2 centered = (coord + offset) - halfSize;
            float radius = radiusAt(centered, cornerRadii);

            float sd = sdRoundedRect(centered, halfSize, radius);

            // ========================================================
            // ★ 关键一：内部完全透传，只做轻微着色
            // ========================================================
            if (-sd >= refractionHeight) {
                half4 c = content.eval(coord);
                // 冷白着色（很淡）
                c.rgb = mix(c.rgb, half3(tintColor), half(tintAlpha));
                // 饱和度提升（vibrancy，官方值 1.5）
                half luma = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
                c.rgb = clamp(mix(half3(luma), half3(c.rgb), 1.5), 0.0, 1.0);
                return c;
            }

            // ========================================================
            // ★ 关键二：边缘带折射
            // ========================================================
            sd = min(sd, 0.0);
            float d = circleMap(1.0 - (-sd) / refractionHeight) * refractionAmount;

            float smoothRadius = max(radius * 1.5, 30.0);
            float gradRadius = min(smoothRadius, min(halfSize.x, halfSize.y));

            float2 shapeGrad = gradSdRoundedRect(centered, halfSize, gradRadius);

            // ========================================================
            // ★ 关键三：径向分量（depthEffect）—— 凸透镜感
            // ========================================================
            float2 depthGrad = safeNormalize(centered, shapeGrad);
            float2 grad = safeNormalize(shapeGrad + depthEffect * depthGrad, shapeGrad);

            float2 refracted = coord + d * grad;

            // ---- 色散（7 次彩虹采样，对齐官方上游）----
            // 官方用的是 RGBYOCBP 七色分离，每次按不同权重混合。
            // 我们原来 5 次采样太简化，色散不够细腻。
            float dispIntensity = chromaticAberration
                * ((centered.x * centered.y) / (halfSize.x * halfSize.y));
            float2 dispCoord = d * grad * dispIntensity;

            half3 color = half3(0.0);
            if (chromaticAberration > 0.001) {
                // 红 → 橙 → 黄 → 绿(中心) → 青 → 蓝 → 紫
                half4 red = content.eval(refracted + dispCoord);
                color.r += red.r / 3.5;

                half4 orange = content.eval(refracted + dispCoord * (2.0 / 3.0));
                color.r += orange.r / 3.5;
                color.g += orange.g / 7.0;

                half4 yellow = content.eval(refracted + dispCoord * (1.0 / 3.0));
                color.r += yellow.r / 3.5;
                color.g += yellow.g / 3.5;

                half4 green = content.eval(refracted);
                color.g += green.g / 3.5;

                half4 cyan = content.eval(refracted - dispCoord * (1.0 / 3.0));
                color.g += cyan.g / 3.5;
                color.b += cyan.b / 3.0;

                half4 blue = content.eval(refracted - dispCoord * (2.0 / 3.0));
                color.b += blue.b / 3.0;

                half4 purple = content.eval(refracted - dispCoord);
                color.r += purple.r / 7.0;
                color.b += purple.b / 3.0;
            } else {
                color = content.eval(refracted).rgb;
            }

            // ---- 冷白着色 ----
            color = mix(color, half3(tintColor), half(tintAlpha));

            // ---- 饱和度提升（对齐官方 vibrancy：saturation = 1.5）----
            // 官方是独立一层 colorControls(saturation = 1.5f)，
            // 我们内联进 shader，效果等价。
            half luma = dot(color, half3(0.2126, 0.7152, 0.0722));
            color = clamp(mix(half3(luma), color, 1.5), 0.0, 1.0);

            // ========================================================
            // ★ 高光（角度由重力传感器驱动）
            // ========================================================
            float2 nGrad = safeNormalize(shapeGrad, float2(0.0, 1.0));
            float2 lightDir = float2(cos(highlightAngle), sin(highlightAngle));
            float dotv = dot(nGrad, lightDir);

            // 高光带：只在边缘（宽度约折射带的 58%）
            float band = pow(clamp(1.0 - (-sd) / (refractionHeight * 0.58), 0.0, 1.0), 1.45);

            // 亮边
            float lit = pow(max(dotv, 0.0), highlightFalloff);
            color += half3(lit * band * highlightStrength * 0.62);

            // ---- 内阴影（对齐官方 InnerShadow）----
            // 官方：radius 24dp / offset (0,24dp) / Black@15%
            // 作用是从上边缘往下压一层暗，让玻璃有「厚度」，不像贴纸。
            float shadowBand = clamp(1.0 - (-sd) / (refractionHeight * 1.2), 0.0, 1.0);
            float shadowFall = pow(shadowBand, 2.2);
            color -= half3(shadowFall * INNER_SHADOW_ALPHA_CONST);

            // 暗边（背光侧，形成厚度感）—— 保留但降低强度
            float dark = pow(max(-dotv, 0.0), highlightFalloff);
            color -= half3(dark * band * highlightStrength * 0.18);

            // ---- 细描边（羽化，不硬）----
            float stroke = pow(clamp(1.0 - abs(sd) / 2.1, 0.0, 1.0), 1.25);
            color = mix(color, half3(0.988), half(stroke * 0.24));

            return half4(color, 1.0);
        }
    """

    // ============================================================
    // 独立高光着色器（可叠加在任意形状上）
    // ============================================================

    /**
     * 纯高光层 —— 只画边缘的明暗，不碰内容
     * 用于：已经用别的方式画好背景，只想加「玻璃边缘」的情况
     */
    const val HIGHLIGHT_ONLY = """
        uniform float2 size;
        uniform float4 cornerRadii;
        uniform float highlightAngle;
        uniform float highlightFalloff;
        uniform float highlightStrength;
        uniform float bandWidth;
        layout(color) uniform half4 highlightColor;

        float radiusAt(float2 coord, float4 radii) {
            if (coord.x >= 0.0) {
                if (coord.y <= 0.0) return radii.y;
                else return radii.z;
            } else {
                if (coord.y <= 0.0) return radii.x;
                else return radii.w;
            }
        }

        float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
            float2 q = abs(coord) - (halfSize - float2(radius));
            return length(max(q, 0.0)) - radius + min(max(q.x, q.y), 0.0);
        }

        float2 gradSd(float2 coord, float2 halfSize, float radius) {
            float2 q = abs(coord) - (halfSize - float2(radius));
            if (q.x >= 0.0 || q.y >= 0.0) {
                float2 o = max(q, 0.0);
                float ol = length(o);
                if (ol > 0.001) return sign(coord) * (o / ol);
                float ux = step(q.y, q.x);
                return float2(ux * sign(coord.x), (1.0 - ux) * sign(coord.y));
            }
            float gx = step(q.y, q.x);
            return sign(coord) * float2(gx, 1.0 - gx);
        }

        half4 main(float2 coord) {
            float2 halfSize = size * 0.5;
            float2 centered = coord - halfSize;
            float radius = radiusAt(centered, cornerRadii);
            float sd = sdRoundedRect(centered, halfSize, radius);

            if (sd > 0.0) return half4(0.0);

            float2 grad = sdGrad(centered, halfSize, min(radius * 1.5, min(halfSize.x, halfSize.y)));
            float2 lightDir = float2(cos(highlightAngle), sin(highlightAngle));
            float dotv = dot(grad, lightDir);
            float band = pow(clamp(1.0 + sd / bandWidth, 0.0, 1.0), 1.45);
            float intensity = pow(abs(dotv), highlightFalloff) * band * highlightStrength;

            return highlightColor * half(intensity);
        }
    """

    // ============================================================
    // 参数设置
    // ============================================================

    /**
     * 设置全部 uniform
     *
     * @param density 屏幕密度（polaris = 2.75）
     * @param gravityAngle 重力角度（弧度），来自 SensorManager.TYPE_GRAVITY
     */
    fun apply(
        shader: RuntimeShader,
        shaderWidth: Float,
        shaderHeight: Float,
        density: Float,
        gravityAngle: Float = -0.907f,   // 默认 -52°
        chromaticAberration: Boolean = true
    ) {
        shader.setFloatUniform("size", shaderWidth, shaderHeight)
        shader.setFloatUniform("offset", 0f, 0f)

        // 折射参数（dp → px）
        val refH = REFRACTION_HEIGHT_DP * density
        val refOff = REFRACTION_OFFSET_DP * density
        shader.setFloatUniform("refractionHeight", refH)
        // ★ 官方上游（Kyant0/AndroidLiquidGlass）用的是负值：
        //   setFloatUniform("refractionAmount", -scaledRefractionAmount)
        //   负 = 向内折射（凹透镜/玻璃），正 = 向外折射（凸透镜/水泡）
        shader.setFloatUniform("refractionAmount", -refOff)
        shader.setFloatUniform("depthEffect", DEPTH_EFFECT)

        // 色散
        shader.setFloatUniform("chromaticAberration",
            if (chromaticAberration) DISPERSION else 0f)

        // 冷白着色
        shader.setFloatUniform("tintColor", TINT_R, TINT_G, TINT_B)
        shader.setFloatUniform("tintAlpha", TINT_ALPHA)

        // 高光（重力驱动）
        shader.setFloatUniform("highlightAngle", gravityAngle)
        shader.setFloatUniform("highlightFalloff", HIGHLIGHT_FALLOFF)
        shader.setFloatUniform("highlightStrength", HIGHLIGHT_STRENGTH)
    }

    /** 设置圆角 */
    fun setRadii(shader: RuntimeShader, tl: Float, tr: Float = tl, br: Float = tl, bl: Float = tl) {
        shader.setFloatUniform("cornerRadii", tl, tr, br, bl)
    }

    /** 直角/斜切形态（四角都 0）*/
    fun setRadiiSharp(shader: RuntimeShader) {
        shader.setFloatUniform("cornerRadii", 0f, 0f, 0f, 0f)
    }

    // ============================================================
    // 重力传感器角度换算
    // ============================================================

    /**
     * 把重力传感器的 x/y 转成高光角度
     *
     * 物理直觉：光从「上方」来，手机倾斜时上方在屏幕坐标里变了。
     *   gravity[0] = x 轴重力（左右倾斜）
     *   gravity[1] = y 轴重力（前后倾斜）
     *
     * @return 弧度，用于 highlightAngle
     */
    fun gravityToAngle(gravityX: Float, gravityY: Float): Float {
        // 注意：SensorManager 的坐标系里 y 向下为正，
        // 我们想要「重力的反方向」作为光源方向
        return kotlin.math.atan2(-gravityY, -gravityX)
    }
}
