package com.vrxfusion.remote.ui.theme

import androidx.compose.ui.graphics.Color

// 参照 iOS 深色外观：纯黑底、分组灰层、系统语义色。色名沿用，所有页面自动套用。
val BgDark = Color(0xFF000000)        // systemBackground
val SurfaceDark = Color(0xFF1C1C1E)   // secondarySystemBackground（分组卡片）
val SurfaceCard = Color(0xFF2C2C2E)   // tertiarySystemBackground（抬高一层）
val AccentBlue = Color(0xFF0A84FF)    // systemBlue
val ControlFill = Color(0xFF0F2F54)   // 蓝色 tinted 按钮底
val ControlText = Color(0xFF64A8FF)
val HudSurface = Color(0xD91C1C1E)    // 叠在视频上的半透明材质
val RealRed = Color(0xFFFF453A)       // systemRed
val VirtualGreen = Color(0xFF30D158)  // systemGreen
val BoundPurple = Color(0xFFBF5AF2)   // systemPurple
val WarnAmber = Color(0xFFFF9F0A)     // systemOrange
val TextPrimary = Color(0xFFFFFFFF)   // label
val TextSecondary = Color(0xFFA1A1A8) // secondaryLabel
val OnlineDot = Color(0xFF30D158)
val OfflineDot = Color(0xFF636366)
val EstopRed = Color(0xFFE03028)      // 实心停止键，白字对比度超过 4.5∶1
val Separator = Color(0xFF38383A)     // separator
val TertiaryFill = Color(0xFF3A3A3C)  // 列表行按下高亮
