package com.vrxfusion.remote.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vrxfusion.remote.R
import com.vrxfusion.remote.ui.theme.AccentBlue
import com.vrxfusion.remote.ui.theme.BgDark
import com.vrxfusion.remote.ui.theme.TextPrimary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// 标志几何坐标（对应 splash_mark 104x104 画布）：中心 (52,52)，四个机翼顺时针 左上 → 右上 → 右下 → 左下
private val HubCenter = Offset(52f, 52f)
private val RotorCenters = listOf(
    Offset(38f, 38f),
    Offset(66f, 38f),
    Offset(66f, 66f),
    Offset(38f, 66f)
)
private const val HubRadius = 5f
private const val RotorRingRadius = 7f
private const val ArmShare = 0.36f

private val MotionEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val RotorEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * 横屏启动过渡页：黑色底板标志居中，四个机翼沿各自机臂与旋翼环线条路线依次蓝色填充，
 * 全部就位后中心点亮并升起径向光晕，随即柔和放大淡出进入首页。
 */
@Composable
internal fun LaunchScreen(
    ready: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    fastPreset: Boolean = true
) {
    val currentReady by rememberUpdatedState(ready)
    val horizon = remember { Animatable(0f) }
    val horizonBreath = remember { Animatable(0.12f) }
    val name = remember { Animatable(0f) }
    val wingProgress = remember { List(4) { Animatable(0f) } }
    val fillAlpha = remember { Animatable(1f) }
    val dot = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        delay(2500)
        if (!currentReady) {
            horizonBreath.animateTo(
                targetValue = 0.24f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        val currentOnFinished = onFinished
        coroutineScope {
            launch {
                if (reduceMotion) {
                    horizon.snapTo(1f)
                    name.snapTo(1f)
                    return@launch
                }
                delay(150) // 首帧静止，与系统闪屏无缝接力
                if (fastPreset) {
                    coroutineScope {
                        launch { horizon.animateTo(1f, tween(450, easing = MotionEase)) }
                        launch { delay(200); name.animateTo(1f, tween(350, easing = MotionEase)) }
                        wingProgress.forEachIndexed { i, anim ->
                            launch {
                                delay(200L + i * 90L)
                                anim.animateTo(1f, tween(400, easing = RotorEase))
                            }
                        }
                        launch {
                            delay(870)
                            launch { dot.animateTo(1f, tween(130, easing = RotorEase)) }
                            glow.animateTo(1f, tween(130, easing = RotorEase))
                        }
                        launch {
                            delay(1030)
                            launch { fillAlpha.animateTo(0f, tween(220, easing = RotorEase)) }
                            launch { dot.animateTo(0f, tween(220, easing = RotorEase)) }
                            glow.animateTo(0f, tween(220, easing = RotorEase))
                        }
                    }
                } else {
                    coroutineScope {
                        launch { horizon.animateTo(1f, tween(500, easing = MotionEase)) }
                        launch { delay(250); name.animateTo(1f, tween(400, easing = MotionEase)) }
                        wingProgress.forEachIndexed { i, anim ->
                            launch {
                                delay(300L + i * 130L)
                                anim.animateTo(1f, tween(520, easing = RotorEase))
                            }
                        }
                        launch {
                            delay(1210)
                            launch { dot.animateTo(1f, tween(160, easing = RotorEase)) }
                            glow.animateTo(1f, tween(160, easing = RotorEase))
                        }
                        launch {
                            delay(1450)
                            launch { fillAlpha.animateTo(0f, tween(300, easing = RotorEase)) }
                            launch { dot.animateTo(0f, tween(300, easing = RotorEase)) }
                            glow.animateTo(0f, tween(300, easing = RotorEase))
                        }
                    }
                }
            }
            launch { snapshotFlow { currentReady }.first { it } }
        }
        val exitMs = if (reduceMotion) 150 else if (fastPreset) 350 else 400
        exit.animateTo(1f, tween(exitMs, easing = MotionEase))
        currentOnFinished()
    }

    val launchDescription = stringResource(R.string.launch_content_description)
    Box(
        modifier
            .fillMaxSize()
            .background(BgDark)
            .graphicsLayer {
                val scale = if (reduceMotion) 1f else 1f + 0.04f * exit.value
                scaleX = scale
                scaleY = scale
                alpha = 1f - exit.value
            }
            .semantics { contentDescription = launchDescription }
            .testTag("launch-screen")
    ) {
        // 光晕位于标志与地平线下层，采用径向渐变保证全 Android 版本一致
        Canvas(
            Modifier
                .align(Alignment.Center)
                .size(360.dp)
        ) {
            val ramp = 0.12f * wingProgress.map { it.value }.average().toFloat() * fillAlpha.value
            val alpha = (ramp + 0.14f * glow.value).coerceIn(0f, 0.26f)
            if (alpha > 0f) {
                val r = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(AccentBlue.copy(alpha = alpha), Color.Transparent),
                        radius = r
                    ),
                    radius = r
                )
            }
        }

        // 地平线从中心向两侧展开，末端渐隐；中段由上层标志底板自然遮盖
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val half = minOf(size.width * 0.42f, 360.dp.toPx())
            val reach = half * horizon.value
            if (reach > 0f) {
                val line = Color.White.copy(alpha = horizonBreath.value)
                drawLine(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.35f to line,
                        0.65f to line,
                        1f to Color.Transparent,
                        startX = cx - reach,
                        endX = cx + reach
                    ),
                    start = Offset(cx - reach, cy),
                    end = Offset(cx + reach, cy),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        // 标志层：104dp 居中，沿四条机臂及各自旋翼环路线依次蓝色填充
        Box(
            Modifier
                .align(Alignment.Center)
                .size(104.dp)
                .testTag("launch-mark")
        ) {
            Image(
                painter = painterResource(R.drawable.splash_mark),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(Modifier.fillMaxSize()) {
                val u = 1.dp.toPx()
                val traceAlpha = fillAlpha.value
                val traceColor = AccentBlue.copy(alpha = traceAlpha)
                val tipColor = Color(0xFF8FC4F5).copy(alpha = 0.9f * traceAlpha)

                RotorCenters.forEachIndexed { i, rotorCenter ->
                    val p = wingProgress[i].value
                    if (p > 0f && traceAlpha > 0f) {
                        val dx = rotorCenter.x - HubCenter.x
                        val dy = rotorCenter.y - HubCenter.y
                        val dist = hypot(dx, dy)
                        val armStart = Offset(
                            HubCenter.x + dx * (HubRadius / dist),
                            HubCenter.y + dy * (HubRadius / dist)
                        )
                        val armEnd = Offset(
                            HubCenter.x + dx * ((dist - RotorRingRadius) / dist),
                            HubCenter.y + dy * ((dist - RotorRingRadius) / dist)
                        )
                        val armT = (p / ArmShare).coerceIn(0f, 1f)
                        val currentArmEnd = lerp(armStart, armEnd, armT)

                        // 阶段 1：沿当前机翼的机臂线从中心向外填充至旋翼环交点
                        drawLine(
                            color = traceColor,
                            start = armStart * u,
                            end = currentArmEnd * u,
                            strokeWidth = 2.6f * u,
                            cap = StrokeCap.Round
                        )

                        // 阶段 2：抵达旋翼环后，从交点角度出发沿圆环路径扫满一圈
                        val ringT = ((p - ArmShare) / (1f - ArmShare)).coerceIn(0f, 1f)
                        val entryAngle = Math.toDegrees(
                            atan2((HubCenter.y - rotorCenter.y).toDouble(), (HubCenter.x - rotorCenter.x).toDouble())
                        ).toFloat()
                        if (ringT > 0f) {
                            drawArc(
                                color = traceColor,
                                startAngle = entryAngle,
                                sweepAngle = 360f * ringT,
                                useCenter = false,
                                topLeft = (rotorCenter - Offset(RotorRingRadius, RotorRingRadius)) * u,
                                size = Size(RotorRingRadius * 2f * u, RotorRingRadius * 2f * u),
                                style = Stroke(width = 2.1f * u, cap = StrokeCap.Round)
                            )
                        }

                        // 行进中的线条前端微高光，增强路径引导感
                        if (p in 0.02f..0.98f) {
                            val tipPos = if (ringT <= 0f) {
                                currentArmEnd
                            } else {
                                val rad = Math.toRadians((entryAngle + 360f * ringT).toDouble())
                                Offset(
                                    rotorCenter.x + RotorRingRadius * cos(rad).toFloat(),
                                    rotorCenter.y + RotorRingRadius * sin(rad).toFloat()
                                )
                            }
                            drawCircle(color = tipColor, radius = 1.5f * u, center = tipPos * u)
                        }
                    }
                }

                if (dot.value > 0f) {
                    drawCircle(
                        color = AccentBlue.copy(alpha = dot.value),
                        radius = HubRadius * u,
                        center = HubCenter * u
                    )
                }
            }
        }

        // 品牌名：标志下方 82dp，淡入并上移 6dp
        Text(
            text = stringResource(R.string.app_name),
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 3.sp,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 82.dp)
                .graphicsLayer {
                    alpha = name.value
                    translationY = if (reduceMotion) 0f else (1f - name.value) * 6.dp.toPx()
                }
                .testTag("launch-brand-name")
        )
    }
}
