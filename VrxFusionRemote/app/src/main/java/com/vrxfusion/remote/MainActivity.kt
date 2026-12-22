package com.vrxfusion.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vrxfusion.remote.ui.*
import com.vrxfusion.remote.ui.theme.VrxTheme
import com.vrxfusion.remote.ui.theme.BgDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Vrx_Base)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { it.remove() }
        }
        enableEdgeToEdge()
        setContent { VrxTheme { App(showLaunch = true) } }
    }
}

@Composable
fun App(initialPage: String = "home", motionEnabled: Boolean? = null, showLaunch: Boolean = false) {
    val vm: MainViewModel = viewModel()
    var launchDone by rememberSaveable { mutableStateOf(!showLaunch) }
    var page by rememberSaveable { mutableStateOf(initialPage) }
    var managementReturn by rememberSaveable { mutableStateOf("home") }
    var forward by rememberSaveable { mutableStateOf(true) }
    val animate=motionEnabled ?: rememberSystemMotionEnabled()
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    val repoConnected by vm.flightGateway.repository.connected.collectAsState()
    val repoError by vm.flightGateway.repository.error.collectAsState()
    val repoInfo by vm.flightGateway.repository.info.collectAsState()
    val repoDirectory by vm.flightGateway.repository.directory.collectAsState()
    val hasConnectedBefore by vm.hasConnectedBefore.collectAsState()
    val launchNotice by vm.launchNotice.collectAsState()
    val homeStatus = remember(repoConnected, repoError, repoInfo, repoDirectory) {
        when {
            repoConnected -> {
                val targetId = repoInfo?.controlDeviceId()
                val devices = repoDirectory?.devices.orEmpty()
                val targetDevice = targetId?.let { id -> devices.find { it.device_id == id } }
                val isReal = targetDevice?.reality == "REAL" || (targetDevice == null && devices.any { it.reality == "REAL" })
                if (isReal) HomeConnectionStatus.RealConnected else HomeConnectionStatus.SimConnected
            }
            repoError != null -> HomeConnectionStatus.Error
            else -> HomeConnectionStatus.Disconnected
        }
    }
    val owner = LocalLifecycleOwner.current
    val activity = LocalContext.current.findActivity()
    val view = LocalView.current
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    // 统一按操控界面的沉浸逻辑隐藏系统状态栏与底部导航栏；切出操控页后重新隐藏以防被旧逻辑恢复。
    FlightImmersiveMode(activity)
    LaunchedEffect(activity, page, launchDone) {
        if (page != "single") {
            activity?.window?.let {
                WindowCompat.getInsetsController(it, it.decorView).hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    DisposableEffect(view, page) {
        val wasAwake = view.keepScreenOn
        if (page == "single") view.keepScreenOn = true
        onDispose { view.keepScreenOn = wasAwake }
    }
    fun navigate(next: String,back: Boolean=next=="home") {
        if (next==page) return
        if (page == "single" && next != "single") { vm.pauseRotor(); vm.stopVideo(); vm.serverLogs.clear() }
        if (page == "cluster" && next != "cluster") vm.pauseRotor()
        focus.clearFocus();keyboard?.hide()
        // 必须先停流，再取内存预览；图片不包含控件或会话，动画结束即可释放引用。
        preview=if (animate) captureMotionPreview(view) else null
        // 管理页只建立观察连接，回首页时可复用；离开操纵页仍按原规则停流并释放控制。
        forward=!back
        page = next
    }
    fun openManagement() {
        managementReturn = page.takeIf { it == "single" || it == "cluster" } ?: "home"
        vm.serverLogs.clear()
        // 离开操纵页继续执行停流与释放；连接页只观察，返回后不能恢复旧控制。
        navigate("devices")
    }
    fun closeManagement() {
        val destination = managementReturn.takeIf { it == "single" || it == "cluster" } ?: "home"
        managementReturn = "home"
        navigate(destination,back=true)
    }
    // 系统返回与页面按钮走同一路径，避免从连接页返回时丢失原入口。
    BackHandler(page != "home") {
        if (page == "devices" || page == "legacy") closeManagement() else navigate("home")
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) vm.diagnostics.foreground(true)
            if (event == Lifecycle.Event.ON_STOP) { vm.diagnostics.foreground(false); vm.pauseAll() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    CompositionLocalProvider(LocalAppMotionEnabled provides animate) {
    Box(Modifier.fillMaxSize().background(BgDark)) {
        MotionContentHost(page,forward,modifier=Modifier.fillMaxSize().background(BgDark),preview=preview,onFinished={preview=null}) { shown -> when (shown) {
            "single" -> RotorPyScreen(vm,onBack={ navigate("home") },onManageConnection={ openManagement() })
            "cluster" -> ClusterMonitorScreen(vm,onBack={ navigate("home") },onManageConnection={ openManagement() })
            // 兼容覆盖升级时恢复出的旧路由，但不再启动旧WebSocket目录或本地演示机。
            "devices", "legacy" -> {
                // 保留退出画面的原返回文案，避免返回状态先被重置导致动画中途闪字。
                val returnForThisPage=remember(shown) { managementReturn }
                BackendManagementScreen(vm,onBack={ closeManagement() },returnLabel=when(returnForThisPage) {
                    "single" -> "返回操纵"; "cluster" -> "返回总览"; else -> "返回首页"
                })
            }
            else -> FlightHomeScreen(
                onSingle={ navigate("single") },
                onCluster={ navigate("cluster") },
                onManageConnections={ openManagement() },
                connectionStatus=homeStatus,
                notice=launchNotice,
                onDismissNotice=vm::dismissLaunchNotice,
                hasConnectedBefore=hasConnectedBefore,
                announceHome=showLaunch && launchDone
            )
        } }
        if (!launchDone) {
            LaunchScreen(
                ready=true,
                onFinished={ launchDone = true },
                reduceMotion=!animate
            )
            MotionInputShield(Modifier.matchParentSize())
        }
    }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
