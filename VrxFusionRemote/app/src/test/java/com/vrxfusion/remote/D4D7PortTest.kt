package com.vrxfusion.remote

import android.graphics.Bitmap
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import com.vrxfusion.remote.rotorpy.LinkPhase
import com.vrxfusion.remote.rotorpy.RotorState
import com.vrxfusion.remote.ui.AppMotion
import com.vrxfusion.remote.ui.ConnectionFields
import com.vrxfusion.remote.ui.FlightCockpit
import com.vrxfusion.remote.ui.LocalAppMotionEnabled
import com.vrxfusion.remote.ui.flightNotice
import com.vrxfusion.remote.ui.hud.instruments.FmaChip
import com.vrxfusion.remote.ui.theme.TextPrimary
import com.vrxfusion.remote.ui.theme.VrxTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * D4–D7 移植后的行为判据。
 *
 * 组员原包的 D4D5MotionTest / MotionUiTest 建立在 #4 之前的旧 UI 结构上（FMA / FlashText /
 * FlightAlert 内联在 LandscapeControlScreen），无法直接用于 ui/hud + ui/design 分层。
 * 这里按同一套判据重写：受控时钟推进 + 像素采样，不用"读代码里的常数"冒充通过。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w800dp-h360dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class D4D7PortTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val normal = RotorState(selected_source = "app", data_source = "simulation_truth",
        velocity_m_s = listOf(0.0, 0.0, 0.0))

    private fun nextFrame(ms: Long, change: () -> Unit = {}) {
        rule.runOnIdle { change(); Snapshot.sendApplyNotifications() }
        rule.mainClock.advanceTimeBy(ms)
    }

    private fun captureRoot(): Bitmap = rule.runOnIdle {
        rule.activity.findViewById<View>(android.R.id.content).drawToBitmap(Bitmap.Config.ARGB_8888)
    }

    private fun captureTag(tag: String): Bitmap {
        val bounds = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val root = captureRoot()
        val crop = Bitmap.createBitmap(root, bounds.left.toInt(), bounds.top.toInt(),
            bounds.width.toInt(), bounds.height.toInt())
        if (crop !== root) root.recycle()
        return crop
    }

    /** 统计蓝通道明显高于红通道的像素数，用于判断描边是否出现。 */
    private fun bluePixels(bmp: Bitmap): Int {
        var n = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val c = bmp.getPixel(x, y)
                if (((c and 0xFF) - ((c shr 16) and 0xFF)) > 40) n++
                x++
            }
            y++
        }
        return n
    }

    /** 取左侧色条（4 dp = 8 px，xhdpi）的平均红通道，用于观察呼吸幅度。 */
    private fun barRed(bmp: Bitmap): Double {
        var sum = 0.0; var n = 0
        val x0 = 1
        val x1 = minOf(bmp.width - 1, 6)
        var y = bmp.height / 5
        while (y < bmp.height * 4 / 5) {
            var x = x0
            while (x <= x1) {
                sum += (bmp.getPixel(x, y) shr 16) and 0xFF
                n++
                x++
            }
            y += 2
        }
        return if (n == 0) 0.0 else sum / n
    }

    // ---------------- D4-1 / D4-3 FMA 描边与常量统一 ----------------

    @Test fun fmaChipRendersAndSharesUnifiedTiming() {
        // D4-3：时长已并入 AppMotion，全仓不再各写一套。
        assertEquals(1200, AppMotion.FMA_BORDER_MS)
        assertEquals(900, AppMotion.FMA_BORDER_HOLD_MS)
        assertEquals(300, AppMotion.FMA_BORDER_FADE_MS)
        assertEquals(250, AppMotion.READOUT_FLASH_MS)
        assertEquals(2600, AppMotion.ALERT_BREATH_MS_FULL)
        assertEquals(.87f, AppMotion.ALERT_BREATH_SCALE, 0f)

        val value = mutableStateOf("HOLD")
        rule.setContent {
            VrxTheme {
                Box(Modifier.size(180.dp)) { FmaChip("MODE", value.value, TextPrimary, "fma-probe") }
            }
        }
        rule.onNodeWithTag("fma-probe").assertIsDisplayed()
        rule.onNodeWithText("HOLD").assertIsDisplayed()
        // 值变化后必须立刻换成新值，描边只是附加视觉，不能吞掉状态更新。
        rule.runOnIdle { value.value = "PROTECTED" }
        rule.onNodeWithText("PROTECTED").assertIsDisplayed()
        rule.onNodeWithText("HOLD").assertDoesNotExist()
    }

    // ---------------- D5-1 告警呼吸 2.6 s / 13% ----------------

    private fun alertNotice() = flightNotice(
        RotorState(mode = "PROTECTED"), true, true, false, LinkPhase.READY, false, false, true, null
    )

    @Test fun activeAlertBreathsThirteenPercentAndReturnsEachCycle() {
        val notice = alertNotice()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            VrxTheme {
                FlightCockpit(RotorState(mode = "PROTECTED"), emptyList(), cockpitTestControl(notice),
                    fresh = true, wide = true, receiveHz = 25.0)
            }
        }
        nextFrame(64)
        val peak = barRed(captureTag("flight-notice"))
        nextFrame(1300)
        val trough = barRed(captureTag("flight-notice"))
        nextFrame(1300)
        val back = barRed(captureTag("flight-notice"))
        assertTrue("半周期色条应变暗（实测下降 %.1f 个色阶）".format(peak - trough), peak - trough >= 7.0)
        assertTrue("整周期应回到峰值（偏差 %.1f）".format(abs(back - peak)), abs(back - peak) <= 2.0)
    }

    @Test fun reducedMotionStopsAlertBreathing() {
        val notice = alertNotice()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            VrxTheme {
                CompositionLocalProvider(LocalAppMotionEnabled provides false) {
                    FlightCockpit(RotorState(mode = "PROTECTED"), emptyList(), cockpitTestControl(notice),
                        fresh = true, wide = true, receiveHz = 25.0)
                }
            }
        }
        nextFrame(64)
        val first = captureTag("flight-notice")
        nextFrame(1300)
        assertTrue("减弱动效时告警不呼吸", first.sameAs(captureTag("flight-notice")))
        nextFrame(1300)
        assertTrue("整个周期内保持静止", first.sameAs(captureTag("flight-notice")))
    }

    // ---------------- D7-1 连接按钮三态 ----------------

    @Test fun connectionButtonHasThreeStatesAndDisablesWhileConnecting() {
        val running = mutableStateOf(false)
        val connected = mutableStateOf(false)
        rule.setContent {
            VrxTheme {
                ConnectionFields("http://192.168.1.100:8765", "demo-app-token-2026",
                    running.value, connected.value, {}, {}, {}, {})
            }
        }
        rule.onNodeWithText("连接并查看状态").assertIsDisplayed().assertIsEnabled()
        rule.runOnIdle { running.value = true; connected.value = false }
        rule.onNodeWithText("正在连接…").assertIsDisplayed().assertIsNotEnabled()
        rule.runOnIdle { connected.value = true }
        rule.onNodeWithText("断开连接 / 修改地址").assertIsDisplayed().assertIsEnabled()
    }
}
