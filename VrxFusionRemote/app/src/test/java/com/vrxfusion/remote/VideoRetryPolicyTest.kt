package com.vrxfusion.remote

import com.vrxfusion.remote.video.VideoRetryPolicy
import org.junit.Assert.*
import org.junit.Test

/** 断流自动重连策略：退避序列、额度耗尽、恢复清零，全部按契约验证。 */
class VideoRetryPolicyTest {
    @Test fun backoffFollowsContractAndStopsAfterThreeAttempts() {
        val policy=VideoRetryPolicy()
        assertEquals(3,policy.maxAttempts)
        assertEquals(300L,policy.nextDelayMs())
        assertEquals(1,policy.attemptsUsed)
        assertEquals(1000L,policy.nextDelayMs())
        assertEquals(2,policy.attemptsUsed)
        assertEquals(2000L,policy.nextDelayMs())
        assertEquals(3,policy.attemptsUsed)
        assertNull("单轮 3 次后必须停止自动重连，不能无限重连",policy.nextDelayMs())
        assertNull(policy.nextDelayMs())
    }
    @Test fun aRenderedFrameResetsTheBudgetForANewRound() {
        val policy=VideoRetryPolicy()
        assertEquals(300L,policy.nextDelayMs())
        assertEquals(1000L,policy.nextDelayMs())
        policy.onFrame() // 收到一帧完整画面才算真正恢复
        assertEquals(0,policy.attemptsUsed)
        assertEquals(300L,policy.nextDelayMs())
        assertEquals(1,policy.attemptsUsed)
    }
    @Test fun resetClearsAttemptsEvenWithoutAFrame() {
        val policy=VideoRetryPolicy()
        repeat(3) { assertNotNull(policy.nextDelayMs()) }
        assertNull(policy.nextDelayMs())
        policy.reset()
        assertEquals(0,policy.attemptsUsed)
        assertEquals(300L,policy.nextDelayMs())
    }
    @Test fun customDelaysAreHonoured() {
        val policy=VideoRetryPolicy(longArrayOf(50L,100L))
        assertEquals(50L,policy.nextDelayMs())
        assertEquals(100L,policy.nextDelayMs())
        assertNull(policy.nextDelayMs())
    }
    @Test fun invalidDelaySequencesAreRejected() {
        try { VideoRetryPolicy(longArrayOf()); fail("空序列应被拒绝") } catch (_: IllegalArgumentException) {}
        try { VideoRetryPolicy(longArrayOf(300L,-1L)); fail("负延迟应被拒绝") } catch (_: IllegalArgumentException) {}
    }
}
