package com.vrxfusion.remote

import com.vrxfusion.remote.ui.shouldAutoConnectCluster
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-01 回归：总览页只在「未连接且不在连接中」时自行发起只读订阅。
 * 已连接时重复 connect 会 releaseAll 并打断操纵页的控制订阅，必须避免。
 */
class ClusterAutoConnectTest {

    @Test
    fun `断开态进入总览需要自动只读连接`() {
        assertTrue(shouldAutoConnectCluster(connected = false, running = false))
    }

    @Test
    fun `已连接时不再重复连接`() {
        assertFalse(shouldAutoConnectCluster(connected = true, running = false))
    }

    @Test
    fun `连接进行中不插入第二次握手`() {
        assertFalse(shouldAutoConnectCluster(connected = false, running = true))
        assertFalse(shouldAutoConnectCluster(connected = true, running = true))
    }
}
