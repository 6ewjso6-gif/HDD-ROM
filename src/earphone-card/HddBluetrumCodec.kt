/*
 * HDD 耳机卡片 —— 中科蓝讯 AB 系协议适配器（音贝奇 / 漫步者花再）
 *
 * 来源：YINPAGE-LINK/app/src/main/java/com/yinpage/link/protocol/bluetrum/
 *       (自有项目，已修正到 v0.18)
 *
 * 本文件是「协议 → HddPodCodec 接口」的桥接层。
 * 原实现面向独立 App（自有 Transport 抽象），这里改造成可直接嵌进 ROM 的形态。
 *
 * ⚠ 协议关键点（PROTOCOL.md §1.1.1 实测确证，不能改）：
 *   1. 传输：经典蓝牙 SPP，UUID 00001101-...，insecure socket
 *   2. 分包：250 字节 payload（先 setMaxPacketSize(255)，再按 MTU 响应回填 值-5）
 *   3. seq：按【物理帧】递增 (x+1)&0x0F，不是按消息
 *   4. 握手：严格串行，发一条等一条响应（10s 超时）
 *   5. DEVICE_INFO 响应是 TLV：[infoId][len][data...]，必须读 len 字节
 *   6. 发送队列间隔 15ms
 *
 * 帧格式：
 *   [0]  seq       bits0-3 发送序号 0..15
 *   [1]  command   命令码
 *   [2]  type      1=request 2=response 3=notify
 *   [3]  totalChunks
 *   [4]  chunkIndex
 *   [5]  chunkSize（本帧 payload 长度）
 *   [6..] payload
 *   共 6 字节头（HEADER_SIZE）
 */
package com.hdd.earbud

import java.util.UUID

/** 中科蓝讯 AB 系协议实现 */
class HddBluetrumCodec : HddPodCodec {

    companion object {
        private const val TAG = "HddBluetrum"

        /** SPP 串口 UUID（官方 APK 唯一使用） */
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        /** 帧头长度 */
        const val HEADER_SIZE = 6

        /** 初始分包大小（先发 255 让耳机回 MTU，再回填） */
        var INITIAL_CHUNK_SIZE = 250
            private set

        // ---- 命令码（PROTOCOL.md §2 实测）----
        const val CMD_DEVICE_INFO = 0x27
        const val CMD_ANC_MODE   = 0x2C
        const val CMD_NOTIFY      = 0x28
        const val CMD_EQ         = 0x20

        // ---- 类型 ----
        const val TYPE_REQUEST  = 1
        const val TYPE_RESPONSE = 2
        const val TYPE_NOTIFY   = 3

        // ---- DEVICE_INFO 的 infoId（实测确证）----
        const val INFO_DEVICE_POWER = 0x01   // 电量
        const val INFO_ANC_STATE    = 0x02   // 降噪状态
        const val INFO_VERSION      = 0x07
    }

    override val id: String = "hdd-bluetrum-ab"

    /** 分帧器状态：seq 必须跨帧保持 */
    private var seq: Int = 0
    private var chunkSize: Int = INITIAL_CHUNK_SIZE

    /** 收包缓冲（处理半包） */
    private val rxBuffer = ArrayList<Byte>(512)

    /** 最近一次解析到的状态（补齐只上报单耳的场合） */
    private var lastLeft: Int? = null
    private var lastRight: Int? = null
    private var lastCase: Int? = null

    override fun serviceUuid(model: HddEarbudModel): UUID = SPP_UUID

    override fun reset() {
        seq = 0
        chunkSize = INITIAL_CHUNK_SIZE
        rxBuffer.clear()
        lastLeft = null; lastRight = null; lastCase = null
    }

    /**
     * 握手帧
     *
     * ⚠ PROTOCOL.md：连上后只做「注册 MTU 回调 + 发 DeviceInfoRequest(0xFF)」
     * 不是一次发 6 条（v0.15 的错误）
     */
    override fun handshakeFrames(): List<ByteArray> {
        seq = 0
        // 只发一条 DEVICE_INFO 查询（0xFF = 全部）
        return encodeFrame(CMD_DEVICE_INFO, TYPE_REQUEST, intArrayOf(0xFF))
    }

    /** 查询电量 */
    override fun encodeBatteryQuery(): List<ByteArray> =
        encodeFrame(CMD_DEVICE_INFO, TYPE_REQUEST, intArrayOf(INFO_DEVICE_POWER))

    /**
     * 设置降噪
     *
     * 音贝奇只有三档：OFF / ON(ANC) / TRANSPARENCY
     * 无「强度」概念（OPPO 才有 oppoMask）
     */
    override fun encodeNoise(mode: HddNoiseMode, strength: HddNoiseStrength?): List<ByteArray>? {
        // ADAPTIVE 蓝讯不支持 → 映射到 ANC
        val deviceValue = when (mode) {
            HddNoiseMode.OFF          -> 0
            HddNoiseMode.ANC          -> 1
            HddNoiseMode.TRANSPARENCY -> 2
            HddNoiseMode.ADAPTIVE     -> 1   // 降级
        }
        return encodeFrame(CMD_ANC_MODE, TYPE_REQUEST, intArrayOf(deviceValue))
    }

    /**
     * 解码收到的字节
     *
     * 帧可能不完整（TCP 流式），先攒到 rxBuffer 再按帧切
     */
    override fun decode(
        chunk: ByteArray,
        onBattery: (HddBattery) -> Unit,
        onNoise: (HddNoiseMode) -> Unit
    ): Boolean {
        var got = false

        synchronized(rxBuffer) {
            for (b in chunk) rxBuffer.add(b)

            while (true) {
                if (rxBuffer.size < HEADER_SIZE) break

                val totalChunks = rxBuffer[3].toInt() and 0xFF
                val chunkIdx = rxBuffer[4].toInt() and 0xFF
                val chunkSize = rxBuffer[5].toInt() and 0xFF

                if (chunkSize <= 0 || chunkSize > 255) {
                    // 脏数据，丢掉一字节重同步
                    rxBuffer.removeAt(0)
                    continue
                }
                val frameLen = HEADER_SIZE + chunkSize
                if (rxBuffer.size < frameLen) break

                val frame = ByteArray(frameLen) { rxBuffer[it] }
                repeat(frameLen) { rxBuffer.removeAt(0) }

                if (parseFrame(frame, onBattery, onNoise)) got = true
            }
        }
        return got
    }

    /**
     * 解析单帧
     */
    private fun parseFrame(
        frame: ByteArray,
        onBattery: (HddBattery) -> Unit,
        onNoise: (HddNoiseMode) -> Unit
    ): Boolean {
        if (frame.size < HEADER_SIZE) return false

        val command = frame[1].toInt() and 0xFF
        val type = frame[2].toInt() and 0xFF
        if (type == TYPE_REQUEST) return false    // 我们发的，忽略回显

        val payload = frame.copyOfRange(HEADER_SIZE, frame.size)

        return when (command) {
            CMD_DEVICE_INFO, CMD_NOTIFY -> parseDeviceInfoTlv(payload, onBattery, onNoise)
            else -> false
        }
    }

    /**
     * 解析 DEVICE_INFO / NOTIFY 的 TLV
     *
     * 格式：连续 [infoId][len][data(len)] 直到结束
     *
     * ⚠ 关键：一定要读 len！v0.15 漏了这步，导致电量全错位
     */
    private fun parseDeviceInfoTlv(
        payload: ByteArray,
        onBattery: (HddBattery) -> Unit,
        onNoise: (HddNoiseMode) -> Unit
    ): Boolean {
        var cursor = 0
        var changed = false

        while (cursor + 1 < payload.size) {
            val infoId = payload[cursor].toInt() and 0xFF
            val len = payload[cursor + 1].toInt() and 0xFF
            val start = cursor + 2
            val end = minOf(start + len, payload.size)
            if (end <= start) { cursor = end; continue }

            val data = payload.copyOfRange(start, end)
            when (infoId) {
                INFO_DEVICE_POWER -> {
                    // 电量布局（PROTOCOL.md §3 实测）：[左][右][仓]
                    if (data.isNotEmpty()) lastLeft = data[0].toInt() and 0xFF
                    if (data.size > 1) lastRight = data[1].toInt() and 0xFF
                    if (data.size > 2) lastCase = data[2].toInt() and 0xFF
                    onBattery(HddBattery(
                        left = lastLeft?.takeIf { it in 0..100 },
                        right = lastRight?.takeIf { it in 0..100 },
                        case = lastCase?.takeIf { it in 0..100 }
                    ))
                    changed = true
                }
                INFO_ANC_STATE -> {
                    if (data.isNotEmpty()) {
                        val v = data[0].toInt() and 0xFF
                        val mode = when (v) {
                            0 -> HddNoiseMode.OFF
                            1 -> HddNoiseMode.ANC
                            2 -> HddNoiseMode.TRANSPARENCY
                            else -> null
                        }
                        if (mode != null) { onNoise(mode); changed = true }
                    }
                }
            }
            cursor = end
        }
        return changed
    }

    /**
     * 编码一帧（含自动分包）
     *
     * ⚠ seq 按【物理帧】递增，见 PROTOCOL.md §1.1.1 第 2 条
     */
    private fun encodeFrame(command: Int, type: Int, payload: IntArray): List<ByteArray> {
        val payloadLen = payload.size
        val chunkSize = if (payloadLen == 0) 1 else minOf(250, payloadLen)
        val totalChunks = if (payloadLen == 0) 1 else (payloadLen + chunkSize - 1) / chunkSize

        val frames = ArrayList<ByteArray>(totalChunks)
        for (i in 0 until totalChunks) {
            val start = i * chunkSize
            val end = minOf(start + chunkSize, payloadLen)
            val sliceLen = if (end > start) end - start else 0

            val frame = ByteArray(HEADER_SIZE + sliceLen)
            frame[0] = (seq and 0x0F).toByte()
            frame[1] = command.toByte()
            frame[2] = type.toByte()
            frame[3] = totalChunks.toByte()
            frame[4] = i.toByte()
            frame[5] = sliceLen.toByte()
            for (j in 0 until sliceLen) {
                frame[HEADER_SIZE + j] = payload[start + j].toByte()
            }

            frames.add(frame)

            // ★ 关键：每帧递增
            seq = (seq + 1) and 0x0F
        }
        return frames
    }
}
