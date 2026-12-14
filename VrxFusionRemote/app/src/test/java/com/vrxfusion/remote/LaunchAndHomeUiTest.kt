package com.vrxfusion.remote

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vrxfusion.remote.ui.FlightHomeScreen
import com.vrxfusion.remote.ui.HomeConnectionStatus
import com.vrxfusion.remote.ui.LaunchScreen
import com.vrxfusion.remote.ui.theme.VrxTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w892dp-h412dp-land-xhdpi")
class LaunchAndHomeUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun launchScreenCompletesAfterReadyAndHonorsReduceMotion() {
        val ready = mutableStateOf(false)
        var finished = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            VrxTheme {
                LaunchScreen(
                    ready = ready.value,
                    onFinished = { finished = true },
                    reduceMotion = true
                )
            }
        }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithTag("launch-screen").assertIsDisplayed()
        rule.onNodeWithTag("launch-mark").assertIsDisplayed()
        rule.onNodeWithTag("launch-brand-name").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(300)
        assertFalse(finished)
        rule.runOnIdle {
            ready.value = true
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        assertTrue(finished)
    }

    @Test fun launchScreenPlaysFastRotorSequenceAndFinishes() {
        var finished = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            VrxTheme {
                LaunchScreen(
                    ready = true,
                    onFinished = { finished = true },
                    reduceMotion = false,
                    fastPreset = true
                )
            }
        }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithTag("launch-screen").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(900)
        assertFalse(finished)
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        assertTrue(finished)
    }

    @Test @Config(qualifiers = "zh-rCN-w800dp-h360dp-land-xhdpi")
    fun landscapeHomeFitsMinimumCanvasAndDistinguishesConnectionModes() {
        val status = mutableStateOf(HomeConnectionStatus.Disconnected)
        val notice = mutableStateOf<String?>("部分自检项未就绪")
        var manageClicks = 0
        rule.setContent {
            VrxTheme {
                FlightHomeScreen(
                    onSingle = {},
                    onCluster = {},
                    onManageConnections = { manageClicks++ },
                    connectionStatus = status.value,
                    notice = notice.value,
                    onDismissNotice = { notice.value = null }
                )
            }
        }
        rule.onNodeWithTag("flight-home-title").assertIsDisplayed()
        rule.onNodeWithText("v${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        rule.onNodeWithTag("home-card-single").assertIsDisplayed()
        rule.onNodeWithTag("home-card-cluster").assertIsDisplayed()
        rule.onNodeWithTag("home-card-manage").assertIsDisplayed()
        rule.onNodeWithTag("home-launch-notice").assertIsDisplayed()
        rule.onNodeWithText("未连接").assertIsDisplayed()

        rule.runOnIdle { status.value = HomeConnectionStatus.RealConnected }
        rule.onNodeWithText("真机 · 已连接").assertIsDisplayed()

        rule.runOnIdle { status.value = HomeConnectionStatus.SimConnected }
        rule.onNodeWithText("仿真 · 已连接").assertIsDisplayed()

        rule.runOnIdle { status.value = HomeConnectionStatus.Error }
        rule.onNodeWithText("连接异常").assertIsDisplayed()

        rule.onNodeWithTag("home-connection-chip").performClick()
        assertEquals(1, manageClicks)

        rule.onNodeWithTag("home-first-use").performScrollTo().performClick()
        rule.onNodeWithText("确认目标设备或服务与手机在同一局域网").performScrollTo().assertIsDisplayed()
    }
}
