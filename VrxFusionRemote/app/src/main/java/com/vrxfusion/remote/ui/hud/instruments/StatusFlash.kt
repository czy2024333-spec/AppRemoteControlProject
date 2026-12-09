package com.vrxfusion.remote.ui.hud.instruments

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vrxfusion.remote.ui.AppMotion
import com.vrxfusion.remote.ui.LocalAppMotionEnabled
import com.vrxfusion.remote.ui.theme.AccentBlue
import com.vrxfusion.remote.ui.theme.HudSurface
import com.vrxfusion.remote.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * 数值变化后返回 1f，并在 [AppMotion.READOUT_FLASH_MS] 内回落到 0f。
 *
 * 首次组合不触发；减弱动效时不渐变，但同样保留 250 ms 的颜色变化再复位，
 * 保证关闭动画后仍能看见"这个数刚变过"。
 */
@Composable
internal fun rememberFlashAmount(key: Any): Float {
    val enabled = LocalAppMotionEnabled.current
    val amount = remember { Animatable(0f) }
    var previous by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key == previous) return@LaunchedEffect
        previous = key
        amount.snapTo(1f)
        if (enabled) {
            amount.animateTo(0f, tween(AppMotion.READOUT_FLASH_MS))
        } else {
            delay(AppMotion.READOUT_FLASH_MS.toLong())
            amount.snapTo(0f)
        }
    }
    return amount.value
}

/**
 * FMA 状态格：值变化时描边，保持 900 ms 后 300 ms 淡回，合计 1.2 s。
 *
 * 直接读取动画值而不是缓存快照，减弱动效时也能读到描边颜色。
 */
@Composable
internal fun FmaChip(
    label: String,
    value: String,
    color: Color,
    tag: String,
    modifier: Modifier = Modifier
) {
    val enabled = LocalAppMotionEnabled.current
    val border = remember { Animatable(0f) }
    var previous by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value == previous) return@LaunchedEffect
        previous = value
        border.snapTo(1f)
        if (enabled) {
            delay(AppMotion.FMA_BORDER_HOLD_MS.toLong())
            border.animateTo(0f, tween(AppMotion.FMA_BORDER_FADE_MS))
        } else {
            delay(AppMotion.FMA_BORDER_MS.toLong())
            border.snapTo(0f)
        }
    }
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier.background(HudSurface, shape)
            .border(1.dp, AccentBlue.copy(alpha = border.value), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$label ", color = TextSecondary, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
        Text(value, color = color, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}
