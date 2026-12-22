package com.vrxfusion.remote

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 验证安装包使用的 Activity 入口：横屏启动画面过渡到首页，重建后保留当前路由。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w892dp-h412dp-land-xhdpi")
class AppEntryTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun activityPlaysLaunchTransitionToHomeAndPreservesNavigationOnRecreation() {
        rule.waitUntil(5000) {
            rule.onAllNodesWithTag("launch-screen").fetchSemanticsNodes().isEmpty()
        }
        rule.onNodeWithTag("flight-home-title").assertIsDisplayed()
        rule.onNodeWithText("连接与设备管理").performScrollTo().performClick()
        rule.onNodeWithTag("management-back").assertIsDisplayed()

        // 重建后保留所在管理页且不重播启动页，返回按钮仍回到首页。
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("launch-screen").assertDoesNotExist()
        rule.onNodeWithTag("management-back").assertIsDisplayed().performClick()
        rule.onNodeWithTag("flight-home-title").assertIsDisplayed()
    }
}
