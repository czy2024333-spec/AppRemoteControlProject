package com.vrxfusion.remote.ui.screens.control

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vrxfusion.remote.ui.design.ControlStageStrip
import com.vrxfusion.remote.ui.design.ProtectionText
import com.vrxfusion.remote.ui.design.SafetyDock
import com.vrxfusion.remote.ui.motionPress
import com.vrxfusion.remote.ui.state.ControlStep
import com.vrxfusion.remote.ui.state.ControlUi
import com.vrxfusion.remote.ui.state.NoticeTone
import com.vrxfusion.remote.ui.state.headerStatus
import com.vrxfusion.remote.ui.theme.*

@Composable
internal fun CockpitActionBar(
    control: ControlUi,
    simulated: Boolean,
    deviceLabel: String?,
    modeLabel: String?,
    sourceLabel: String?,
    wide: Boolean,
    narrowHeader: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onPrimary: () -> Unit,
    onStop: () -> Unit,
    onProtect: () -> Unit
) {
    val notice = control.notice
    val status = control.headerStatus()
    val modeText = when (modeLabel) {
        "HOLD" -> "悬停模式"
        "ACTIVE" -> "运动模式"
        "PROTECTED" -> "保护模式"
        else -> modeLabel
    }
    val modeColor = when (modeLabel) {
        "PROTECTED" -> ProtectionText
        "HOLD" -> if (status.tone == NoticeTone.GOOD) VirtualGreen else TextSecondary
        else -> TextSecondary
    }

    @Composable fun buttons(modifier: Modifier) {
        val primarySource = remember { MutableInteractionSource() }
        SafetyDock(control.stopEnabled, control.protectEnabled, onStop, onProtect,
            modifier.testTag("critical-actions"), compact = true,
            pressEffect = { source -> Modifier.motionPress(source) }) {
            Button(
                onClick = onPrimary, enabled = notice.actionEnabled, interactionSource = primarySource,
                modifier = Modifier.weight(1f).height(48.dp).motionPress(primarySource).testTag("flight-primary"),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (status.tone == NoticeTone.DANGER) SurfaceCard else ControlFill,
                    contentColor = if (status.tone == NoticeTone.DANGER) TextPrimary else ControlText,
                    disabledContainerColor = Color.Transparent, disabledContentColor = TextSecondary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(notice.actionLabel, maxLines = 1, fontSize = 12.sp)
            }
        }
    }

    Row(
        Modifier.fillMaxWidth().height(48.dp).background(cockpitBarSurface, RoundedCornerShape(20.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("flight-back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回首页", tint = TextPrimary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(deviceLabel ?: "独立操纵", color = TextPrimary, fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                if (deviceLabel != null) {
                    // 优先保留来源标记，窄屏只截短设备编号。
                    Text(if (simulated) "仿真" else "来源未确认", color = TextSecondary, fontSize = 10.sp,
                        lineHeight = 14.sp, maxLines = 1, modifier = Modifier.testTag("aircraft-source"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                // 控制权、运行模式和通路独立显示，文字同帧更新。
                ControlStageStrip(
                    status.step?.ordinal, ControlStep.entries.size, status.label, stageColor(status.tone),
                    Modifier.testTag("control-stage-strip")
                )
                if (!narrowHeader && modeText != null) CockpitTag(modeText, modeColor)
                if (!narrowHeader && modeText != null && sourceLabel != null) CockpitTag(sourceLabel, TextSecondary)
            }
        }
        if (wide) {
            buttons(Modifier.width(if (narrowHeader) 224.dp else 274.dp))
            Spacer(Modifier.width(8.dp))
        }
        IconButton(onClick = onSettings, modifier = Modifier.testTag("flight-settings")) {
            Icon(Icons.Default.Settings, contentDescription = "飞行设置", tint = TextPrimary)
        }
    }
    if (!wide) buttons(Modifier.fillMaxWidth())
}

// 半透明深灰提供字底，同时让视频在顶栏边缘自然透出。
private val cockpitBarSurface = HudSurface.copy(alpha = .82f)

@Composable
private fun CockpitTag(label: String, color: Color) {
    Text(label, color = color, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 60.dp).background(TertiaryFill.copy(alpha = .35f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp))
}

private fun stageColor(tone: NoticeTone) = when (tone) {
    NoticeTone.NORMAL -> ControlText
    NoticeTone.GOOD -> VirtualGreen
    NoticeTone.WARNING -> WarnAmber
    NoticeTone.DANGER -> ProtectionText
}
