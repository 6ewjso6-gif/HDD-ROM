/*
 * HDD 耳机卡片 —— 统一控制器（融合核心）
 *
 * 融合来源：
 *   · 骨架：NativeComplements EarbudControl.java (Apache 2.0)
 *           —— 提供「连接 → 握手 → 查询 → 写入 → 超时 → 取消」的完整状态机
 *   · 协议：YINPAGE-LINK BluetrumCodec.kt (自有)
 *           —— 中科蓝讯 AB 系，已修正到 v0.18
 *
 * 与 NativeComplements 的关键差异：
 *   1. 它只做 OPPO/vivo（固定 UUID + 固定报文），我们做成协议可插拔
 *   2. 它把协议字节写死在 EarbudControl 里，我们抽成 HddPodCodec 接口
 *   3. 它需要「已配对 + 已连接」才操作，我们允许 SPP 独立建链
 *
 * ⚠ 纪律（从 YINPAGE-LINK 继承）：
 *   1. 每个操作独立 try-catch，协议不支持就静默降级
 *   2. 超时一定关 socket，不能泄漏
 *   3. 不在主线程做 IO
 */
package com.hdd.earbud

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.function.BooleanSupplier
import java.util.function.Consumer

/** 电量快照 */
data class HddBattery(
    val left: Int? = null,
    val right: Int? = null,
    val case: Int? = null
)

/** 一次操作的结果 */
data class HddEarbudSnapshot(
    val battery: HddBattery,
    val noise: HddNoiseMode?,
    val strength: HddNoiseStrength? = null,
    /** 错误文案，空串=成功 */
    val error: String = "",
    val stage: String = ""
)

/**
 * 协议编解码契约
 *
 * 每种耳机协议实现这个接口，控制器不关心具体字节
 */
interface HddPodCodec {
    val id: String

    /** 建链后立即发送的帧（握手 + 首次查询） */
    fun handshakeFrames(): List<ByteArray>

    /** 设置降噪模式要发的帧；null=不支持 */
    fun encodeNoise(mode: HddNoiseMode, strength: HddNoiseStrength?): List<ByteArray>?

    /** 查询电量要发的帧 */
    fun encodeBatteryQuery(): List<ByteArray>

    /**
     * 喂字节流，解析出电量/降噪状态
     * 返回 true 表示解析出了有效状态
     */
    fun decode(chunk: ByteArray, onBattery: (HddBattery) -> Unit, onNoise: (HddNoiseMode) -> Unit): Boolean

    /** 新会话前复位（分帧缓冲/序号） */
    fun reset() {}

    /** 本协议用的 RFCOMM UUID */
    fun serviceUuid(model: HddEarbudModel): UUID
}

/**
 * 统一控制器
 *
 * 用法：
 * ```
 * val ctrl = HddEarbudControl(context)
 * val job = ctrl.query(device, model, codec, readBattery=true, readNoise=true) { snapshot ->
 *     // 回调在主线程
 * }
 * // 需要取消时： job.cancel()
 * ```
 */
class HddEarbudControl(context: Context) {

    companion object {
        private const val TAG = "HddEarbud"
        /** 单次操作超时（NativeComplements 用 3200ms） */
        private const val TIMEOUT_MS = 3200L
        /** 读循环单次阻塞上限 */
        private const val READ_TIMEOUT_MS = 800
    }

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "hdd-earbud-io").apply { isDaemon = true }
    }

    /** 发起一次查询/设置 */
    fun query(
        device: BluetoothDevice,
        model: HddEarbudModel,
        codec: HddPodCodec,
        desiredNoise: HddNoiseMode? = null,
        desiredStrength: HddNoiseStrength? = null,
        readBattery: Boolean = true,
        readNoise: Boolean = true,
        active: BooleanSupplier = BooleanSupplier { true },
        complete: Consumer<HddEarbudSnapshot>
    ): HddEarbudJob {
        val job = HddEarbudJob()

        executor.execute {
            main.postDelayed(job.timeoutRunner, TIMEOUT_MS)

            var result = HddEarbudSnapshot(
                battery = HddBattery(),
                noise = null,
                error = if (desiredNoise != null) "耳机未确认切换" else "暂未读取耳机档位",
                stage = "INIT"
            )

            try {
                if (!job.cancelled && active.asBoolean) {
                    result = run(job, device, model, codec, desiredNoise, desiredStrength, readBattery, readNoise, active)
                }
            } catch (e: IOException) {
                result = result.copy(error = "连接失败：${e.message}", stage = job.stage)
                android.util.Log.w(TAG, "IO 失败", e)
            } catch (e: RuntimeException) {
                result = result.copy(error = "协议异常：${e.message}", stage = job.stage)
                android.util.Log.w(TAG, "运行时异常", e)
            }

            val done = result
            main.post {
                main.removeCallbacks(job.timeoutRunner)
                if (!job.cancelled) complete.accept(done)
            }
        }
        return job
    }

    private fun run(
        job: HddEarbudJob,
        device: BluetoothDevice,
        model: HddEarbudModel,
        codec: HddPodCodec,
        desiredNoise: HddNoiseMode?,
        desiredStrength: HddNoiseStrength?,
        readBattery: Boolean,
        readNoise: Boolean,
        active: BooleanSupplier
    ): HddEarbudSnapshot {
        var battery = HddBattery()
        var noise: HddNoiseMode? = null
        var error = ""
        var stage = "CONNECT"

        // ---- 1. 建链 ----
        val uuid: UUID = try {
            codec.serviceUuid(model)
        } catch (e: Exception) {
            return HddEarbudSnapshot(battery, null, error = "协议不支持该型号", stage = "UUID")
        }

        // ⚠ 用 insecure（与官方音贝奇 APK 一致：createInsecureRfcommSocketToServiceRecord）
        val socket: BluetoothSocket = try {
            device.createInsecureRfcommSocketToServiceRecord(uuid)
        } catch (e: Exception) {
            // 回退 secure
            try {
                device.createRfcommSocketToServiceRecord(uuid)
            } catch (e2: Exception) {
                return HddEarbudSnapshot(battery, null, error = "无法创建 socket", stage = "SOCKET")
            }
        }

        if (!job.setSocket(socket)) {
            try { socket.close() } catch (_: Exception) {}
            return HddEarbudSnapshot(battery, null, error = "已取消", stage = stage)
        }

        try {
            socket.connect()
            job.stage = "HANDSHAKE"
            stage = "HANDSHAKE"

            val out = socket.outputStream
            val ins = socket.inputStream

            // ---- 2. 握手 ----
            codec.reset()
            for (frame in codec.handshakeFrames()) {
                if (!job.active()) break
                out.write(frame)
                out.flush()
                // 官方是严格串行：发一条等一条
                Thread.sleep(15)
            }

            // ---- 3. 读响应（有时限） ----
            job.stage = "READ"
            stage = "READ"
            val deadline = System.currentTimeMillis() + TIMEOUT_MS
            val buffer = ByteArray(512)

            while (job.active() && System.currentTimeMillis() < deadline) {
                val avail = try { ins.available() } catch (e: IOException) { -1 }
                if (avail <= 0) {
                    Thread.sleep(20)
                    if (!readBattery && !readNoise && desiredNoise == null) break
                    continue
                }
                val n = try { ins.read(buffer, 0, minOf(avail, buffer.size)) } catch (e: IOException) { -1 }
                if (n <= 0) break

                val chunk = buffer.copyOf(n)
                codec.decode(chunk,
                    { b -> battery = b },
                    { m -> noise = m })
            }

            // ---- 4. 写设置（如果要求改降噪） ----
            if (desiredNoise != null && job.active()) {
                job.stage = "WRITE"
                stage = "WRITE"
                val frames = codec.encodeNoise(desiredNoise, desiredStrength)
                if (frames == null) {
                    error = "该型号不支持此模式"
                } else {
                    for (f in frames) {
                        out.write(f); out.flush(); Thread.sleep(15)
                    }
                    // 等确认
                    val ackDeadline = System.currentTimeMillis() + 1500
                    while (job.active() && System.currentTimeMillis() < ackDeadline) {
                        val a2 = try { ins.available() } catch (e: IOException) { 0 }
                        if (a2 <= 0) { Thread.sleep(20); continue }
                        val n2 = try { ins.read(buffer, 0, minOf(a2, buffer.size)) } catch (e: IOException) { -1 }
                        if (n2 <= 0) break
                        codec.decode(buffer.copyOf(n2), {}, { m -> noise = m })
                        if (noise == desiredNoise) break
                    }
                    if (noise != desiredNoise) error = "耳机未确认切换"
                }
            }

            return HddEarbudSnapshot(
                battery = battery,
                noise = noise,
                strength = desiredStrength,
                error = error,
                stage = stage
            )
        } catch (e: Exception) {
            return HddEarbudSnapshot(battery, noise, error = "操作失败：${e.message}", stage = stage)
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}

/** 可取消的操作句柄 */
class HddEarbudJob {
    @Volatile var cancelled = false
        private set
    @Volatile var stage = "INIT"
    @Volatile private var timedOut = false
    private var socket: BluetoothSocket? = null

    internal val timeoutRunner = Runnable {
        timedOut = true
        closeQuietly()
    }

    internal fun setSocket(s: BluetoothSocket): Boolean = synchronized(this) {
        if (cancelled || timedOut) { try { s.close() } catch (_: Exception) {}; return false }
        socket = s
        true
    }

    internal fun active(): Boolean = !cancelled && !timedOut

    fun cancel() {
        cancelled = true
        closeQuietly()
    }

    private fun closeQuietly() {
        val s = synchronized(this) { socket.also { socket = null } }
        try { s?.close() } catch (_: Exception) {}
    }
}
