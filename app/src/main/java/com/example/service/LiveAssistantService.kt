package com.example.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.AutoLiveApplication
import com.example.MainActivity
import com.example.R
import com.example.orchestrator.LiveSessionStatus
import com.example.orchestrator.ReplyMode
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LiveAssistantService : Service() {

    private lateinit var windowManager: WindowManager
    private var composeView: ComposeView? = null
    private var lifecycleOwner: ServiceLifecycleOwner? = null
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var stateCollectJob: Job? = null

    // Window Layout Params
    private lateinit var overlayParams: WindowManager.LayoutParams
    
    // Floating Window Size
    private var isMinimized = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "STOP_SERVICE") {
            AutoLiveApplication.instance.sessionManager.stopSession()
            hideFloatingWindow()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // Setup Foreground Notification
        setupForegroundNotification()

        // Start collecting live state to update overlay
        startStateCollection()

        return START_STICKY
    }

    private fun setupForegroundNotification() {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, LiveAssistantService::class.java).apply {
            setAction("STOP_SERVICE")
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("餐饮店自动助播助手")
            .setContentText("正在后台为您进行直播讲解与弹幕解答...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止助播", stopPendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startStateCollection() {
        stateCollectJob?.cancel()
        stateCollectJob = serviceScope.launch {
            AutoLiveApplication.instance.sessionManager.liveState.collectLatest { state ->
                if (state.status != LiveSessionStatus.STOPPED && state.status != LiveSessionStatus.IDLE) {
                    showFloatingWindow()
                } else {
                    hideFloatingWindow()
                    stopSelf()
                }
            }
        }
    }

    private fun showFloatingWindow() {
        if (composeView != null) return // Already showing

        // Create overlay lifecycle owner
        val owner = ServiceLifecycleOwner().apply { start() }
        lifecycleOwner = owner

        // Set layout parameters
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 250
        }

        // Setup Compose View
        composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                MyApplicationTheme {
                    FloatingOverlayUI(
                        onMinimizeToggle = { toggleMinimize() },
                        onStopAssistant = {
                            AutoLiveApplication.instance.sessionManager.stopSession()
                            stopSelf()
                        }
                    )
                }
            }
        }

        try {
            windowManager.addView(composeView, overlayParams)
        } catch (e: Exception) {
            Log.e("LiveAssistantService", "Failed to add floating window: ${e.message}")
            Toast.makeText(this, "悬浮窗启动失败，请先授予悬浮窗权限！", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleMinimize() {
        isMinimized = !isMinimized
        updateFloatingWindowSize()
    }

    private fun updateFloatingWindowSize() {
        val view = composeView ?: return
        if (isMinimized) {
            overlayParams.width = WindowManager.LayoutParams.WRAP_CONTENT
            overlayParams.height = WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            overlayParams.width = WindowManager.LayoutParams.WRAP_CONTENT
            overlayParams.height = WindowManager.LayoutParams.WRAP_CONTENT
        }
        try {
            windowManager.updateViewLayout(view, overlayParams)
        } catch (e: Exception) {
            Log.e("LiveAssistantService", "Failed to update layout params: ${e.message}")
        }
    }

    private fun hideFloatingWindow() {
        composeView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                Log.e("LiveAssistantService", "Failed to remove view: ${e.message}")
            }
        }
        composeView = null
        lifecycleOwner?.stop()
        lifecycleOwner = null
    }

    @Composable
    private fun FloatingOverlayUI(
        onMinimizeToggle: () -> Unit,
        onStopAssistant: () -> Unit
    ) {
        val sessionManager = AutoLiveApplication.instance.sessionManager
        val state by sessionManager.liveState.collectAsState()
        val comments by sessionManager.comments.collectAsState()
        val pendingReplies by sessionManager.pendingReplies.collectAsState()

        var minimizedState by remember { mutableStateOf(isMinimized) }

        // Update local minimize state
        LaunchedEffect(isMinimized) {
            minimizedState = isMinimized
        }

        if (minimizedState) {
            // Minimized Bubble Style
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xE6111111))
                    .border(2.dp, Color(0xFFFF6D00), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            overlayParams.x += dragAmount.x.toInt()
                            overlayParams.y += dragAmount.y.toInt()
                            composeView?.let { windowManager.updateViewLayout(it, overlayParams) }
                        }
                    }
                    .clickable {
                        onMinimizeToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Expand",
                        tint = Color(0xFFFF6D00),
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "助播中",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            // Expanded Semi-Transparent Sleek Window Panel
            Card(
                modifier = Modifier
                    .width(300.dp)
                    .wrapContentHeight()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            overlayParams.x += dragAmount.x.toInt()
                            overlayParams.y += dragAmount.y.toInt()
                            composeView?.let { windowManager.updateViewLayout(it, overlayParams) }
                        }
                    },
                colors = CardDefaults.cardColors(containerColor = Color(0xD9121212)), // Sleek 85% opacity dark
                border = BorderStroke(1.2.dp, Color(0xFFFF6D00).copy(alpha = 0.7f)), // glowing orange accent border
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    // Header Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (state.status) {
                                            LiveSessionStatus.RUNNING -> Color(0xFF00BFA5)
                                            LiveSessionStatus.MANUAL_TAKEOVER -> Color(0xFFFFAB00)
                                            else -> Color.Gray
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "助播悬浮台",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            // Mode Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF2C2C2C))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = state.mode,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF6D00)
                                )
                            }
                        }

                        // Header Window actions
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { onMinimizeToggle() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Minimize",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onStopAssistant() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Stop",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Status Text Line
                    Text(
                        text = when (state.status) {
                            LiveSessionStatus.RUNNING -> "正在进行全自动循环播报讲解..."
                            LiveSessionStatus.MANUAL_TAKEOVER -> "【人工接管中】自动播报已暂停"
                            LiveSessionStatus.PAUSED -> "自动播报已暂停"
                            else -> "助手空闲中"
                        },
                        fontSize = 11.sp,
                        color = Color.LightGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Real-time comments list (shows last 2)
                    Text(
                        text = "实地弹幕提取 (无障碍监听)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33000000))
                            .border(0.5.dp, Color.White.copy(0.15f), RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        if (comments.isEmpty()) {
                            Text(
                                "暂无弹幕采集，可在本地模拟直播间发送弹幕进行测试",
                                color = Color.Gray,
                                fontSize = 10.sp
                            )
                        } else {
                            LazyColumn {
                                items(comments.take(2)) { comment ->
                                    Row(modifier = Modifier.padding(vertical = 1.dp)) {
                                        Text(
                                            "${comment.userName}: ",
                                            color = Color(0xFFFFAB00),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            comment.text,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Semi-Auto Reply Queue (Critical PRD matching)
                    val firstReply = pendingReplies.firstOrNull()
                    if (state.replyMode == ReplyMode.SEMI_AUTO && firstReply != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0x33FF6D00)), // translucent orange background
                            border = BorderStroke(1.dp, Color(0xFFFF6D00)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Alert",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "智能问答待播 (半自动确认)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "匹配弹幕: ${firstReply.commentText}",
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "建议回答: ${firstReply.replyText}",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { sessionManager.ignorePendingReply(firstReply) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("忽略", color = Color.LightGray, fontSize = 11.sp)
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Button(
                                        onClick = { sessionManager.confirmPendingReply(firstReply) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text("一键播报", color = Color(0xFFFF6D00), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // One-click Promo Actions (一键促销引导)
                    Text(
                        text = "一键促单引导",
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val promos = listOf("优惠", "地址", "收藏", "互动")
                        promos.forEach { promo ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF2C2C2C))
                                    .clickable { sessionManager.triggerPromo(promo) }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when(promo) {
                                        "优惠" -> "券促单"
                                        "地址" -> "报地址"
                                        "收藏" -> "送冰粉"
                                        else -> "扣互动"
                                    },
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bottom Controls Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { sessionManager.toggleTakeover() },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(32.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.status == LiveSessionStatus.MANUAL_TAKEOVER) Color(0xFFFF6D00) else Color(0xFF2C2C2C)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (state.status == LiveSessionStatus.MANUAL_TAKEOVER) Icons.Default.PlayArrow else Icons.Default.Warning,
                                    contentDescription = "Takeover",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (state.status == LiveSessionStatus.MANUAL_TAKEOVER) "恢复自动助播" else "一键人工接管",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = { sessionManager.setMute(!state.isMuted) },
                            modifier = Modifier
                                .weight(0.8f)
                                .height(32.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isMuted) Color(0xFF2C2C2C) else Color(0xFF2C2C2C)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (state.isMuted) Icons.Default.Warning else Icons.Default.PlayArrow,
                                    contentDescription = "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (state.isMuted) "已静音" else "一键静音",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        hideFloatingWindow()
        stateCollectJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "直播助播运行通道",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    companion object {
        const val CHANNEL_ID = "live_assistant_channel"
        const val NOTIFICATION_ID = 1001
    }
}

class ServiceLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val viewModelStoreOwner = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = viewModelStoreOwner

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun start() {
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }
}
