package com.vrxfusion.remote.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.widget.ImageView
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vrxfusion.remote.ui.theme.WarnAmber
import com.vrxfusion.remote.video.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** 两种摄像头只替代视频底层，不产生飞行状态，也不访问控制接口。 */
@Composable
fun TestVideoViewport(source: VideoSource,settings: VideoSettings,code: String,onStatus: (String,Boolean)->Unit) {
    val currentStatus by rememberUpdatedState(onStatus)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF141B24),Color(0xFF0D131B))))) {
        when(source) {
            VideoSource.NONE -> Unit
            VideoSource.PHONE -> PhoneVideoPreview(settings.frontCamera,
                { currentStatus("手机摄像头预览中 · 测试画面",false) },{ currentStatus(it,true) })
            VideoSource.PC -> PcVideoPreview(settings.pcUrl,code,
                { currentStatus("电脑摄像头画面播放中 · 测试画面",false) },
                { currentStatus(it,true) },
                { currentStatus(it,false) }) // 重连中是过程提示，不算失败，不弹错误角标
        }
    }
}

@Composable
private fun PhoneVideoPreview(front: Boolean,onStreaming: ()->Unit,onError: (String)->Unit) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val ready by rememberUpdatedState(onStreaming); val failed by rememberUpdatedState(onError)
    val view=remember(context) { PreviewView(context).apply {
        // COMPATIBLE使用TextureView，可与Compose透明HUD正确叠加，避免Surface置顶遮住摇杆。
        implementationMode=PreviewView.ImplementationMode.COMPATIBLE
        scaleType=PreviewView.ScaleType.FILL_CENTER
        isFocusable=false; importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
    } }
    AndroidView(factory={ view },modifier=Modifier.fillMaxSize())
    DisposableEffect(view,owner,front) {
        var disposed=false
        var provider: ProcessCameraProvider?=null
        var camera: androidx.camera.core.Camera?=null
        val cameraObserver=Observer<CameraState> { if (!disposed && it.error!=null)
            failed("手机摄像头暂不可用，请检查镜头、系统权限及其他应用占用") }
        val preview=Preview.Builder().build()
        val main=ContextCompat.getMainExecutor(context)
        val manager=context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val rotation=object: DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) {}
            override fun onDisplayRemoved(id: Int) {}
            override fun onDisplayChanged(id: Int) { preview.targetRotation=view.display?.rotation ?: Surface.ROTATION_0 }
        }
        var playingReported=false
        fun interrupted(message: String) {
            if (!disposed && playingReported) {
                playingReported = false
                failed(message)
            }
        }
        val streamObserver=Observer<PreviewView.StreamState> {
            if (!disposed && it==PreviewView.StreamState.STREAMING) { playingReported=true; ready() }
            else interrupted("手机画面已中断，请重新启用摄像头")
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) interrupted("手机画面已暂停")
        }
        view.previewStreamState.observe(owner,streamObserver)
        owner.lifecycle.addObserver(lifecycleObserver)
        manager.registerDisplayListener(rotation,Handler(Looper.getMainLooper()))
        if (ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            failed("手机相机未授权，请在画面测试中重新启用并允许相机权限")
        } else {
            val future=ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (!disposed) try {
                    val cameraProvider=future.get(); provider=cameraProvider
                    val selector=if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    require(cameraProvider.hasCamera(selector)) { "没有所选摄像头，请切换前置或后置镜头" }
                    preview.targetRotation=view.display?.rotation ?: Surface.ROTATION_0
                    preview.setSurfaceProvider(view.surfaceProvider)
                    camera=cameraProvider.bindToLifecycle(owner,selector,preview)
                    camera?.cameraInfo?.cameraState?.observe(owner,cameraObserver)
                } catch (_: Exception) { failed("手机摄像头无法开启，请检查所选镜头、系统权限及其他应用占用") }
            },main)
        }
        onDispose {
            disposed=true
            manager.unregisterDisplayListener(rotation)
            view.previewStreamState.removeObserver(streamObserver)
            owner.lifecycle.removeObserver(lifecycleObserver)
            camera?.cameraInfo?.cameraState?.removeObserver(cameraObserver)
            // 仅解绑本组件的预览，退出页面、切换画面源都释放本次相机占用。
            provider?.unbind(preview)
        }
    }
}

@Composable
private fun PcVideoPreview(url: String,code: String,onStreaming: ()->Unit,onError: (String)->Unit,onNotice: (String)->Unit) {
    val context=LocalContext.current; val owner=LocalLifecycleOwner.current
    val ready by rememberUpdatedState(onStreaming); val failed by rememberUpdatedState(onError)
    val notice by rememberUpdatedState(onNotice)
    val view=remember(context) { ImageView(context).apply { scaleType=ImageView.ScaleType.CENTER_CROP; isFocusable=false } }
    val retryLabel=remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory={ view },modifier=Modifier.fillMaxSize())
        // 重连期间保留最后一帧，只叠一个角标，不清空成黑屏。
        retryLabel.value?.let { label ->
            Text(label,color=WarnAmber,fontSize=12.sp,
                modifier=Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color(0xB3000000),RoundedCornerShape(8.dp))
                    .padding(horizontal=10.dp,vertical=6.dp).testTag("video-retry-notice"))
        }
    }
    DisposableEffect(view,url,code,owner) {
        val disposed=AtomicBoolean(false); val posted=AtomicBoolean(false); val latest=AtomicReference<Bitmap?>(null)
        val policy=VideoRetryPolicy()
        val handler=Handler(Looper.getMainLooper())
        var stream: PcVideoStream?=null
        var generation=0
        var lastDecode=0L
        var lastFrameAt=android.os.SystemClock.elapsedRealtime()
        var reconnectPending=false
        var watchdog: Runnable?=null
        var startStream: (()->Unit)?=null

        fun stopAll(message: String,report: Boolean) {
            if (!disposed.compareAndSet(false,true)) return
            handler.removeCallbacksAndMessages(null)
            stream?.close(); stream=null
            latest.set(null); view.setImageDrawable(null); retryLabel.value=null
            if (report) failed(message)
        }
        fun scheduleReconnect() {
            if (disposed.get() || reconnectPending) return
            watchdog?.let { handler.removeCallbacks(it) }
            val delay=policy.nextDelayMs()
            if (delay==null) {
                // 三轮退避都没能恢复，停止自动重连，明确交给人工处理。
                stopAll("电脑画面已断开，请检查IP、端口及摄像头服务后重新启用",true)
                return
            }
            reconnectPending=true
            val label="画面重连中（第 ${policy.attemptsUsed}/${policy.maxAttempts} 次）"
            retryLabel.value=label; notice("电脑$label，正在自动恢复")
            handler.postDelayed({
                reconnectPending=false
                if (!disposed.get()) startStream?.invoke()
            },delay)
        }
        watchdog=object: Runnable {
            override fun run() {
                if (disposed.get() || reconnectPending) return
                // 按完整可显示帧计时，不能被网络零碎字节或缓存画面伪装成持续播放。
                if (android.os.SystemClock.elapsedRealtime()-lastFrameAt>3000) scheduleReconnect()
                else handler.postDelayed(this,250)
            }
        }
        startStream={
            if (!disposed.get()) {
                stream?.close()
                val myGeneration=++generation
                val current=PcVideoStream(url,code)
                stream=current
                // 新连接给完整的 3 秒宽限，不能沿用上一路已经老化的时间戳。
                lastFrameAt=android.os.SystemClock.elapsedRealtime()
                lastDecode=0L; posted.set(false)
                watchdog?.let { handler.removeCallbacks(it); handler.postDelayed(it,250) }
                try { current.start({ bytes ->
                    // 旧连接迟到的帧不能污染新连接，也不能把重试计数误清零。
                    if (!disposed.get() && myGeneration==generation) {
                        val now=System.nanoTime()
                        // 只解码最新画面，最高15fps，防止视频积压拖慢操纵界面。
                        if (now-lastDecode>=66_000_000L) {
                            lastDecode=now
                            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                            require(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192 &&
                                bounds.outWidth.toLong()*bounds.outHeight<=32_000_000L) { "视频分辨率超出测试范围" }
                            val options=BitmapFactory.Options().apply {
                                inPreferredConfig=Bitmap.Config.RGB_565
                                inSampleSize=1
                                while (bounds.outWidth/inSampleSize.coerceAtLeast(1)>1920 || bounds.outHeight/inSampleSize.coerceAtLeast(1)>1080)
                                    inSampleSize=inSampleSize.coerceAtLeast(1)*2
                            }
                            val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,options) ?: error("视频帧解码失败")
                            latest.set(bitmap)
                            if (posted.compareAndSet(false,true)) view.post {
                                posted.set(false)
                                if (!disposed.get() && myGeneration==generation) latest.getAndSet(null)?.let {
                                    lastFrameAt=android.os.SystemClock.elapsedRealtime()
                                    policy.onFrame(); retryLabel.value=null
                                    view.setImageBitmap(it); ready()
                                }
                            }
                        }
                    }
                },{ _ -> view.post { if (!disposed.get() && myGeneration==generation) scheduleReconnect() } }) }
                catch (_: Exception) { stopAll("电脑视频地址或访问码无效",true) }
            }
        }
        val observer=LifecycleEventObserver { _,event ->
            // 进入后台是主动让出画面，不做后台偷跑式重连。
            if (event==Lifecycle.Event.ON_STOP) stopAll("电脑画面已暂停，请重新启用",true)
        }
        owner.lifecycle.addObserver(observer)
        startStream?.invoke()
        onDispose {
            handler.removeCallbacksAndMessages(null)
            disposed.set(true); owner.lifecycle.removeObserver(observer)
            stream?.close(); stream=null
            latest.set(null); view.setImageDrawable(null); retryLabel.value=null
        }
    }
}
