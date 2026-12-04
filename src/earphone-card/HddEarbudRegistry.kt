/*
 * HDD 耳机卡片 —— 协议注册与调度
 *
 * 融合来源：
 *   · 注册表模式：YINPAGE-LINK ProtocolRegistry（自有）
 *   · 型号识别：NativeComplements EarbudModel.identify()（Apache 2.0）
 *
 * 设计：新增一个耳机品牌 = 实现一个 HddPodCodec + 在 MODELS 加一条
 */
package com.hdd.earbud

import android.bluetooth.BluetoothDevice

/** 协议注册表 */
object HddPodCodecRegistry {

    private val codecs = linkedMapOf<String, HddPodCodec>()

    /** 启动时注册（在 HddEarbudInit.init() 里调） */
    fun registerAll() {
        if (codecs.isNotEmpty()) return
        register(HddBluetrumCodec())
        // 后续可加：
        // register(HddOppoCodec())
        // register(HddVivoCodec())
    }

    fun register(codec: HddPodCodec) {
        codecs[codec.id] = codec
    }

    fun byId(id: String): HddPodCodec? = codecs[id]

    fun all(): List<HddPodCodec> = codecs.values.toList()

    /**
     * 按型号选协议
     */
    fun forModel(model: HddEarbudModel): HddPodCodec? = when (model.family) {
        HddProtocolFamily.BLUETRUM_AB -> byId("hdd-bluetrum-ab")
        // OPPO/vivo 待实现
        else -> null
    }
}

/**
 * 耳机卡片总入口
 *
 * 用法（在 SystemUI 或设置里）：
 * ```
 * val card = HddEarbudCard(context)
 * val list = card.scan()      // 扫已连接的耳机
 * card.query(model, device) { snapshot -> updateUi(snapshot) }
 * ```
 */
class HddEarbudCard(private val context: android.content.Context) {

    private val control = HddEarbudControl(context)

    init {
        HddPodCodecRegistry.registerAll()
    }

    /**
     * 扫描当前已连接的耳机
     *
     * @return 识别出的 (设备, 型号) 列表
     */
    fun scan(): List<Pair<BluetoothDevice, HddEarbudModel>> {
        val result = mutableListOf<Pair<BluetoothDevice, HddEarbudModel>>()
        try {
            val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter() ?: return result
            if (!adapter.isEnabled) return result

            // 取已连接的 A2DP 设备
            val headset = adapter.getProfileProxy(
                context,
                object : android.bluetooth.BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: android.bluetooth.BluetoothProfile?) {}
                    override fun onServiceDisconnected(profile: Int) {}
                },
                android.bluetooth.BluetoothProfile.A2DP
            )

            // 简化版：遍历已配对设备，按名称/UUID 匹配
            for (d in adapter.bondedDevices.orEmpty()) {
                val name = try { d.name } catch (e: SecurityException) { null }
                val uuids = try { d.uuids?.map { it.uuid.toString() } ?: emptyList() } catch (e: SecurityException) { emptyList() }
                val model = HddEarbudRegistry.identify(name, uuids) ?: continue
                if (HddPodCodecRegistry.forModel(model) != null) {
                    result.add(d to model)
                }
            }
        } catch (e: SecurityException) {
            android.util.Log.w("HddEarbudCard", "缺少蓝牙权限", e)
        }
        return result
    }

    /**
     * 查询耳机状态
     */
    fun query(
        device: BluetoothDevice,
        model: HddEarbudModel,
        onResult: (HddEarbudSnapshot) -> Unit
    ): HddEarbudJob? {
        val codec = HddPodCodecRegistry.forModel(model) ?: run {
            onResult(HddEarbudSnapshot(HddBattery(), null, error = "该型号暂不支持"))
            return null
        }
        return control.query(device, model, codec, complete = onResult)
    }

    /**
     * 设置降噪模式
     */
    fun setNoise(
        device: BluetoothDevice,
        model: HddEarbudModel,
        mode: HddNoiseMode,
        strength: HddNoiseStrength? = null,
        onResult: (HddEarbudSnapshot) -> Unit
    ): HddEarbudJob? {
        val codec = HddPodCodecRegistry.forModel(model) ?: run {
            onResult(HddEarbudSnapshot(HddBattery(), null, error = "该型号暂不支持"))
            return null
        }
        return control.query(
            device, model, codec,
            desiredNoise = mode,
            desiredStrength = strength,
            complete = onResult
        )
    }

    fun shutdown() = control.shutdown()
}
