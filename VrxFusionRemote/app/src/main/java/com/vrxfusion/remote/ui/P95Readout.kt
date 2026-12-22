package com.vrxfusion.remote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vrxfusion.remote.rotorpy.AckStats
import com.vrxfusion.remote.rotorpy.PerformanceStats
import com.vrxfusion.remote.ui.theme.TextPrimary
import com.vrxfusion.remote.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * P95 出数面板：国产 ROM 常屏蔽 logcat，真机只能靠屏上读数取数（PERF-001）。
 * 只读展示，不参与控制；样本口径与 [PerformanceStats] 一致。
 */
@Composable
internal fun P95Readout(stats: () -> AckStats={ PerformanceStats.instance.snapshot() },
    resetEnabled: Boolean,onReset: () -> Unit,modifier: Modifier=Modifier) {
    val latest by rememberUpdatedState(stats)
    var snapshot by remember { mutableStateOf(stats()) }
    // 每秒刷新，独立成节点：整页重组会连带刷新服务端日志列表，读数不该付这份代价。
    LaunchedEffect(Unit) { while (true) { delay(1000); snapshot=latest() } }
    val text=p95ReadoutText(snapshot)
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(text.latency,color=TextPrimary,fontSize=12.sp,modifier=Modifier.testTag("p95-readout"))
            Text(text.samples,color=TextSecondary,fontSize=11.sp,modifier=Modifier.testTag("p95-samples"))
        }
        // 清零后立即重读，不能等下一次秒级刷新，否则用户会以为按钮没生效。
        TextButton(onClick={ onReset(); snapshot=latest() },enabled=resetEnabled,
            contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp),
            modifier=Modifier.testTag("p95-reset")) { Text("清零统计",fontSize=12.sp) }
    }
}
