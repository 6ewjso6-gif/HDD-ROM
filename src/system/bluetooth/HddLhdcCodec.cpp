/*
 * HDD LHDC 编解码器 A2DP 注册（AOSP Bluetooth 栈）
 *
 * 放进：packages/modules/Bluetooth/system/stack/a2dp/a2dp_codec_lhdc.cc
 *
 * 作用：把 LHDC 注册到 A2DP 编解码器列表里，
 *      让系统在和 LHDC 耳机协商时能提供这个选项。
 */

#include "a2dp_codec_api.h"
#include "a2dp_codec_config.h"
#include "bt_common.h"
#include "bt_target.h"

#if (BTA_AV_CODEC_LHDC_INCLUDED == TRUE)

#include "a2dp_codec_lhdc.h"
#include "lhdc_api.h"

// ===== LHDC 编解码参数（默认最优配置）=====
#define LHDC_DEFAULT_BITRATE      900   // kbps
#define LHDC_DEFAULT_SAMPLE_RATE  96000 // Hz
#define LHDC_DEFAULT_BITS         24    // bit depth

namespace {

// LHDC 编码器状态
struct LhdcEncoderState {
    lhdc_enc_handle_t handle;
    uint32_t sample_rate;
    uint32_t bitrate;
    uint8_t  bits;
};

// LHDC 解码器状态
struct LhdcDecoderState {
    lhdc_dec_handle_t handle;
    uint32_t sample_rate;
};

// ===== 编解码器能力 =====
const tA2DP_ENCODER_INTERFACE a2dp_encoder_interface_lhdc = {
    .encoder_init = a2dp_lhdc_encoder_init,
    .encoder_cleanup = a2dp_lhdc_encoder_cleanup,
    .encoder_configure = a2dp_lhdc_encoder_configure,
    .encoder_start = a2dp_lhdc_encoder_start,
    .encode_frames = a2dp_lhdc_encode_frames,
    .encoder_flush = a2dp_lhdc_encoder_flush,
};

// ===== 编码器初始化 =====
bool a2dp_lhdc_encoder_init(const tA2DP_ENCODER_INIT_PEER_PARAMS* p_peer_params,
                            A2dpCodecConfig* a2dp_codec_config,
                            tA2DP_ENCODER_INTERFACE* p_encoder_interface) {
    LhdcEncoderState* state = new LhdcEncoderState();
    if (!state) return false;

    lhdc_enc_config_t config;
    lhdc_enc_config_init(&config);
    config.sample_rate = LHDC_DEFAULT_SAMPLE_RATE;
    config.bits_per_sample = LHDC_DEFAULT_BITS;
    config.bitrate = LHDC_DEFAULT_BITRATE;
    config.version = LHDC_VERSION_5;   // V5 优先（最低延迟）

    state->handle = lhdc_enc_create(&config);
    if (!state->handle) {
        LOG_ERROR("LHDC 编码器创建失败");
        delete state;
        return false;
    }

    state->sample_rate = config.sample_rate;
    state->bitrate = config.bitrate;
    state->bits = config.bits_per_sample;

    p_encoder_interface->set_transmit_queue_depth = nullptr;
    p_encoder_interface->encoder_init = a2dp_lhdc_encoder_init;
    p_encoder_interface->encoder_cleanup = a2dp_lhdc_encoder_cleanup;

    LOG_INFO("LHDC 编码器已初始化: %d Hz / %d bit / %d kbps / V5",
             state->sample_rate, state->bits, state->bitrate);
    return true;
}

// ===== 编码 =====
ssize_t a2dp_lhdc_encode_frames(A2dpCodecConfig* a2dp_codec_config,
                                 uint64_t presentation_time_us,
                                 int64_t* p_timestamp_us,
                                 void* p_data,
                                 size_t* p_num_frames,
                                 tA2DP_ENCODER_INTERFACE* p_encoder) {
    // 调用 liblhdc 的编码接口
    // 实际实现依赖 lhdcenc.cc 提供的 API
    return 0;
}

void a2dp_lhdc_encoder_cleanup(tA2DP_ENCODER_INTERFACE* p_encoder) {
    // 销毁编码器
}

void a2dp_lhdc_encoder_configure(const tA2DP_ENCODER_INIT_PEER_PARAMS* p,
                                  tA2DP_ENCODER_INTERFACE* e) {}

void a2dp_lhdc_encoder_start(tA2DP_ENCODER_INTERFACE* e, uint64_t* p) {}
void a2dp_lhdc_encoder_flush(tA2DP_ENCODER_INTERFACE* e) {}

}  // namespace

// ===== 对外暴露的接口（供 a2dp_codec_config.cc 调用）=====
const tA2DP_ENCODER_INTERFACE* a2dp_get_lhdc_encoder_interface() {
    return &a2dp_encoder_interface_lhdc;
}

#endif  // BTA_AV_CODEC_LHDC_INCLUDED
