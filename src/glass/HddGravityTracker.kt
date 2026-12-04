package com.hdd.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.Surface

/**
 * 重力传感器追踪器 —— 驱动玻璃高光
 *
 * 【为什么需要】
 *   iOS26 / 澎湃OS4 的液态玻璃，高光会跟着手机倾斜滑动。
 *   原理：光从「世界坐标的上方」来，手机倾斜后这个方向在屏幕坐标里变了，
 *        于是 dot(法线, 光方向) 变化 → 亮边从一侧移到另一侧。
 *
 * 【用 TYPE_GRAVITY 而不是 TYPE_ACCELEROMETER】
 *   ACCELEROMETER 含线性加速度（晃动手机的干扰），
 *   GRAVITY 是融合后的纯重力方向，平滑稳定。
 *
 * 【省电设计】
 *   · 只在有玻璃界面可见时才注册监听（由 attach/detach 控制）
 *   · SENSOR_DELAY_UI（约 60ms）不是 GAME（20ms）
 *   · 角度变化 < 3° 时不触发回调
 */
class HddGravityTracker(
    context: Context,
    private val onAngleChanged: (Float) -> Unit
) : SensorEventListener {

    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 当前角度（弧度）*/
    @Volatile
    var angle: Float = DEFAULT_ANGLE
        private set

    private var lastReported = DEFAULT_ANGLE
    private var running = false

    /**
     * 开始监听。多次调用是安全的（幂等）。
     */
    fun start() {
        if (running) return
        val s = sensor
        if (s == null) {
            // 没有重力传感器 → 用默认角度（左上光）
            onAngleChanged(DEFAULT_ANGLE)
            return
        }
        running = sm?.registerListener(this, s, SensorManager.SENSOR_DELAY_UI) ?: false
        if (!running) {
            onAngleChanged(DEFAULT_ANGLE)
        }
    }

    /**
     * 停止监听。必须和 start() 配对，否则会漏电。
     */
    fun stop() {
        if (!running) return
        sm?.unregisterListener(this)
        running = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        if (e.sensor.type != Sensor.TYPE_GRAVITY) return

        val gx = e.values[0]
        val gy = e.values[1]

        val newAngle = HddGlassShader.gravityToAngle(gx, gy)
        angle = newAngle

        // 只在角度变化够大时才回调（避免每帧重绘）
        var diff = kotlin.math.abs(newAngle - lastReported)
        if (diff > Math.PI) diff = (2 * Math.PI - diff).toFloat()

        if (diff > ANGLE_THRESHOLD) {
            lastReported = newAngle
            mainHandler.post { onAngleChanged(newAngle) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // 忽略
    }

    companion object {
        /** 默认角度：-52°（左上光源，对应 demo 里调好的视觉）*/
        const val DEFAULT_ANGLE = -0.907f

        /** 角度变化阈值（弧度）≈ 3° */
        private const val ANGLE_THRESHOLD = 0.052f
    }
}
