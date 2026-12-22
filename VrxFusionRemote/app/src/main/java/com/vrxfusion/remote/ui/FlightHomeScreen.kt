package com.vrxfusion.remote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vrxfusion.remote.BuildConfig
import com.vrxfusion.remote.R
import com.vrxfusion.remote.ui.theme.*

enum class HomeConnectionStatus {
    Disconnected,
    RealConnected,
    SimConnected,
    Error
}

/**
 * 横屏功能选择页：左栏品牌 + 连接状态胶囊 + 底部版本号；右栏三张工作台卡片 + 折叠使用指南。
 */
@Composable
fun FlightHomeScreen(
    onSingle: () -> Unit,
    onCluster: () -> Unit,
    onManageConnections: () -> Unit,
    connectionStatus: HomeConnectionStatus = HomeConnectionStatus.Disconnected,
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
    hasConnectedBefore: Boolean = false,
    announceHome: Boolean = false
) {
    Row(
        Modifier
            .fillMaxSize()
            .background(BgDark)
            .windowInsetsPadding(flightSafeInsets())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        // 左栏：品牌标志、标题、说明、状态胶囊与底部版本号
        Column(
            Modifier
                .width(232.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(R.drawable.splash_mark),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = stringResource(R.string.app_name),
                    color = TextPrimary,
                    fontSize = 30.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .testTag("flight-home-title")
                        .semantics {
                            if (announceHome) {
                                liveRegion = LiveRegionMode.Polite
                                stateDescription = "已进入首页"
                            }
                        }
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                ConnectionChip(
                    status = connectionStatus,
                    onClick = onManageConnections
                )
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.testTag("home-version")
            )
        }

        // 右栏：工作台卡片横排 + 可折叠首次使用指南（小屏横屏可垂直滚动兜底）
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val compact = maxWidth < 520.dp
            val cardPadding = if (compact) 14.dp else 18.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                if (notice != null) {
                    HomeLaunchNotice(notice = notice, onDismiss = onDismissNotice)
                }
                Text(
                    text = stringResource(R.string.home_workbench_label),
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FunctionCard(
                        icon = Icons.Default.Flight,
                        tint = AccentBlue,
                        title = stringResource(R.string.home_card_single_title),
                        subtitle = stringResource(R.string.home_card_single_subtitle),
                        hint = stringResource(R.string.home_card_single_hint),
                        cardPadding = cardPadding,
                        onClick = onSingle,
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-card-single")
                    )
                    FunctionCard(
                        icon = Icons.Default.Visibility,
                        tint = VirtualGreen,
                        title = stringResource(R.string.home_card_cluster_title),
                        subtitle = stringResource(R.string.home_card_cluster_subtitle),
                        hint = stringResource(R.string.home_card_cluster_hint),
                        cardPadding = cardPadding,
                        onClick = onCluster,
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-card-cluster")
                    )
                    FunctionCard(
                        icon = Icons.Default.Link,
                        tint = BoundPurple,
                        title = stringResource(R.string.home_card_manage_title),
                        subtitle = stringResource(R.string.home_card_manage_subtitle),
                        hint = stringResource(R.string.home_card_manage_hint),
                        cardPadding = cardPadding,
                        onClick = onManageConnections,
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-card-manage")
                    )
                }
                FirstUseRow(hasConnectedBefore = hasConnectedBefore)
            }
        }
    }
}

@Composable
private fun ConnectionChip(
    status: HomeConnectionStatus,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    val bgColor = when (status) {
        HomeConnectionStatus.RealConnected -> VirtualGreen
        HomeConnectionStatus.SimConnected, HomeConnectionStatus.Disconnected, HomeConnectionStatus.Error -> SurfaceDark
    }
    val borderStroke = when (status) {
        HomeConnectionStatus.SimConnected -> BorderStroke(1.5.dp, VirtualGreen)
        HomeConnectionStatus.Error -> BorderStroke(1.dp, WarnAmber.copy(alpha = 0.6f))
        HomeConnectionStatus.RealConnected, HomeConnectionStatus.Disconnected -> null
    }
    val dotColor = when (status) {
        HomeConnectionStatus.Disconnected -> OfflineDot
        HomeConnectionStatus.RealConnected -> Color(0xFF062912)
        HomeConnectionStatus.SimConnected -> VirtualGreen
        HomeConnectionStatus.Error -> WarnAmber
    }
    val label = when (status) {
        HomeConnectionStatus.Disconnected -> "未连接"
        HomeConnectionStatus.RealConnected -> "真机 · 已连接"
        HomeConnectionStatus.SimConnected -> "仿真 · 已连接"
        HomeConnectionStatus.Error -> "连接异常"
    }
    val textColor = if (status == HomeConnectionStatus.RealConnected) Color(0xFF062912) else TextPrimary

    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(bgColor)
            .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("home-connection-chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FunctionCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    hint: String,
    cardPadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .heightIn(min = 160.dp)
            .motionPress(interaction)
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceDark)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(cardPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Text(hint, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier
                .size(18.dp)
                .align(Alignment.End)
        )
    }
}

@Composable
private fun FirstUseRow(hasConnectedBefore: Boolean) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val surfaceColor = if (hasConnectedBefore) BgDark else SurfaceDark
    val borderModifier = if (hasConnectedBefore) Modifier.border(1.dp, Separator, shape) else Modifier
    val titleColor = if (hasConnectedBefore) TextSecondary else TextPrimary

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .then(borderModifier)
            .testTag("home-first-use")
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.home_first_use_title),
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = Separator)
                val steps = listOf(
                    "确认目标设备或服务与手机在同一局域网",
                    "进入「连接与设备管理」填写地址并选择身份",
                    "核对后端返回的绑定飞机与可写权限",
                    "进入「独立操纵」后先保持双杆中立，再申请控制"
                )
                steps.forEachIndexed { index, text ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(TertiaryFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(text, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLaunchNotice(notice: String, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, WarnAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("home-launch-notice"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(WarnAmber)
        )
        Text(
            text = notice,
            color = TextPrimary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Default.Close, contentDescription = "关闭提示", tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}
