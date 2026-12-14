package com.vrxfusion.remote

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.vrxfusion.remote.rotorpy.PerformanceStats
import com.vrxfusion.remote.ui.P95Readout
import com.vrxfusion.remote.ui.theme.VrxTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** P95屏上读数是真机唯一出数渠道，须验证文案、空样本与清零行为。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="zh-rCN-w360dp-h780dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P95PanelUiTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Test fun readoutShowsP95MaxAndFailuresAndClearsImmediately() {
        val stats=PerformanceStats()
        stats.record(12.0,true); stats.record(31.0,true); stats.record(2500.0,false)
        var resets=0
        rule.setContent {VrxTheme {P95Readout(stats={stats.snapshot()},resetEnabled=true,
            onReset={stats.reset();resets++})}}
        rule.onNodeWithTag("p95-readout").assertTextEquals("指令回执P95 31 ms（上界）· 最大（成功）31 ms")
        rule.onNodeWithTag("p95-samples").assertTextEquals("样本 2 成功 · 1 失败 · 共 3 次")
        rule.onNodeWithTag("p95-reset").performClick()
        // 清零必须立即反映，不能等下一次秒级刷新。
        rule.onNodeWithTag("p95-readout").assertTextEquals("指令回执P95 —")
        rule.onNodeWithTag("p95-samples").assertTextEquals("样本 0 · 尚无有效运动回执")
        rule.runOnIdle {assertEquals(1,resets)}
    }
    @Test fun emptyReadoutDoesNotClaimZeroLatencyAndResetIsBlockedWhileRecording() {
        val stats=PerformanceStats()
        rule.setContent {VrxTheme {P95Readout(stats={stats.snapshot()},resetEnabled=false,onReset={})}}
        rule.onNodeWithTag("p95-readout").assertTextEquals("指令回执P95 —")
        rule.onNodeWithTag("p95-samples").assertTextEquals("样本 0 · 尚无有效运动回执")
        rule.onNodeWithTag("p95-reset").assertIsNotEnabled()
    }
}
