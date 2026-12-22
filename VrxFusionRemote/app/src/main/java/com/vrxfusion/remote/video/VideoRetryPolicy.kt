package com.vrxfusion.remote.video

/**
 * 电脑画面断流后的有限次自动重连策略。
 *
 * 契约要求 0.3s / 1s / 2s 退避、单轮最多 3 次。只有收到一帧完整可显示的画面
 * 才算真正恢复并清零计数，避免「连上又立刻断」被当成持续可用而耗尽重试额度。
 * 纯逻辑、不依赖 Android，便于本地单元测试。
 */
class VideoRetryPolicy(private val delaysMs: LongArray = longArrayOf(300L, 1000L, 2000L)) {
    init {
        require(delaysMs.isNotEmpty() && delaysMs.all { it >= 0 }) { "重连退避序列不能为空，且延迟不得为负" }
    }
    private var used = 0

    /** 取下一次重连的等待毫秒数；返回 null 表示本轮额度已用尽，应停止自动重连并提示人工处理。 */
    fun nextDelayMs(): Long? = if (used >= delaysMs.size) null else delaysMs[used++]

    /** 收到完整可显示帧：链路已恢复，下一轮重新从最短退避开始。 */
    fun onFrame() { used = 0 }
    fun reset() { used = 0 }
    val attemptsUsed get() = used
    val maxAttempts get() = delaysMs.size
}
