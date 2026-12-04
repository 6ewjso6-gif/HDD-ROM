/*
 * LHDC 注册到 A2DP codec 配置表
 *
 * 放进：packages/modules/Bluetooth/system/stack/a2dp/a2dp_codec_config.cc
 *       在 codec 列表里加一行
 */

/* 在 a2dp_codec_source_configs[] 或对应表里加：
 *
 *     {BTAV_CODEC_ID_LHDC, "LHDC", &a2dp_codec_source_lhdc},
 *
 * 在 a2dp_codec_sink_configs[] 里加：
 *
 *     {BTAV_CODEC_ID_LHDC, "LHDC", &a2dp_codec_sink_lhdc},
 */

/* ===== 需要改的四处在 a2dp_codec_config.cc ===== */
/*
 * ① 头文件：
 *    #include "a2dp_codec_lhdc.h"
 *
 * ② codec ID 定义（在 a2dp_codec_api.h）：
 *    #define BTAV_CODEC_ID_LHDC 0x0A
 *
 * ③ 源配置表：
 *    static const tA2DP_CODEC_CONFIG a2dp_codec_source_configs[] = {
 *        ...,
 *        {BTAV_CODEC_ID_LHDC, "LHDC", &a2dp_codec_source_lhdc},
 *    };
 *
 * ④ 能力上报：
 *    static void a2dp_codec_source_lhdc(...) {
 *        // 上报支持的采样率/位深/码率
 *        p_config->bits_per_sample = 24;
 *        p_config->sample_rate = 96000;
 *        p_config->bitrate = 900;
 *    }
 */
