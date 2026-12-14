package com.vrxfusion.remote.ui

import com.vrxfusion.remote.rotorpy.AckStats
import java.util.Locale

/**
 * P95 面板文案：与组件分离，纯函数便于单测，也不把 Compose 运行时带进读数口径的验证。
 * 口径与 [com.vrxfusion.remote.rotorpy.PerformanceStats] 一致，按1ms上取整，属保守上界。
 */
internal data class P95ReadoutText(val latency: String, val samples: String)

/**
 * 无成功样本时显示“—”，不能显示0ms：0会被误读成“时延为0”，与“尚未取样”必须区分。
 * 失败数单独可见，避免只用成功P95掩盖超时（PERF-001）。
 */
internal fun p95ReadoutText(stats: AckStats): P95ReadoutText {
    fun ms(value: Double)=String.format(Locale.ROOT,"%.0f",value)
    val p95=stats.p95Ms
    val latency=if (p95==null) "指令回执P95 —"
        else "指令回执P95 ${ms(p95)} ms（上界）· 最大（成功）${ms(stats.maxMs)} ms"
    val samples=if (stats.attempts==0L) "样本 0 · 尚无有效运动回执"
        else "样本 ${stats.successes} 成功 · ${stats.failures} 失败 · 共 ${stats.attempts} 次"
    return P95ReadoutText(latency,samples)
}
