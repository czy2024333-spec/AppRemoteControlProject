package com.vrxfusion.remote

import com.vrxfusion.remote.diagnostics.FlightDiagnostics
import com.vrxfusion.remote.rotorpy.AckStats
import com.vrxfusion.remote.rotorpy.PerformanceStats
import com.vrxfusion.remote.rotorpy.RotorPyClient
import com.vrxfusion.remote.ui.p95ReadoutText
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import kotlinx.serialization.json.*

/** 短时验证采样和落盘，不宣称替代真实终端4小时运行。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class DiagnosticsTest {
    @Test fun recordsResourcesLifecycleAndCanExportWithoutCredentials()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val d=FlightDiagnostics(RuntimeEnvironment.getApplication(),scope)
        val client=RotorPyClient(token="secret-must-not-appear")
        try {
            d.conditions="API34 synthetic test"
            d.start(client)
            client.performance.record(22.2,true); client.performance.record(2500.0,false)
            d.foreground(false); d.foreground(true)
            delay(10_700)
            d.finish()
            val output=ByteArrayOutputStream(); d.exportTo(output)
            val text=output.toString("UTF-8")
            val records=text.lineSequence().filter { it.isNotBlank() }.map { Json.parseToJsonElement(it).jsonObject }.toList()
            assertTrue(records.any { it["type"]?.jsonPrimitive?.content=="sample" })
            assertTrue(records.any { it["type"]?.jsonPrimitive?.content=="end" })
            // 导出的JSONL必须自带P95汇总，审核时不能回读采样反推，也不能依赖真机日志。
            val end=records.single { it["type"]?.jsonPrimitive?.content=="end" }
            assertEquals(2.0,end["ack_attempts_total"]!!.jsonPrimitive.double,0.0)
            assertEquals(1.0,end["ack_successes_total"]!!.jsonPrimitive.double,0.0)
            assertEquals(1.0,end["ack_failures_total"]!!.jsonPrimitive.double,0.0)
            assertEquals(23.0,end["ack_p95_upper_ms"]!!.jsonPrimitive.double,0.0)
            assertEquals(22.2,end["ack_max_ms"]!!.jsonPrimitive.double,1e-9)
            assertTrue(text.contains("pss_kb")); assertTrue(text.contains("cpu_one_core_percent"))
            assertFalse(text.contains("secret-must-not-appear")); assertFalse(d.view.value.active)
            assertTrue(d.view.value.elapsedS<60); assertTrue(d.view.value.note.contains("审核"))
            assertEquals(1L,d.view.value.interruptions)
        } finally { d.close(); scope.cancel() }
    }
    @Test fun abandonedRecordIsMarkedUnfinishedOnNextInstance()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val app=RuntimeEnvironment.getApplication()
        val d=FlightDiagnostics(app,scope)
        try {
            d.start(RotorPyClient()); d.close()
            val next=FlightDiagnostics(app,scope)
            assertTrue(next.view.value.note.contains("未正常结束"))
            assertFalse(next.view.value.active)
        } finally { scope.cancel() }
    }
    /** 面板无样本时不能显示0ms；失败数必须与成功P95同时可见，不能只报好看的数。 */
    @Test fun p95ReadoutSeparatesNoSampleFromZeroAndKeepsFailuresVisible() {
        val empty=p95ReadoutText(AckStats(0,0,0,null,0.0))
        assertEquals("指令回执P95 —",empty.latency)
        assertEquals("样本 0 · 尚无有效运动回执",empty.samples)
        val stats=PerformanceStats()
        stats.record(12.0,true); stats.record(31.0,true); stats.record(2500.0,false)
        val text=p95ReadoutText(stats.snapshot())
        assertEquals("指令回执P95 31 ms（上界）· 最大（成功）31 ms",text.latency)
        assertEquals("样本 2 成功 · 1 失败 · 共 3 次",text.samples)
    }
}
