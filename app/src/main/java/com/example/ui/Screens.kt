package com.example.ui

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import android.util.Log
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.playback.PlayTask
import androidx.navigation.NavController
import com.example.AutoLiveApplication
import com.example.comment.IntentType
import com.example.comment.ReplyResult
import com.example.data.*
import com.example.orchestrator.CadenceLevel
import com.example.orchestrator.LiveSessionStatus
import com.example.orchestrator.ReplyMode
import com.example.playback.PlaybackStatus
import com.example.service.LiveAssistantService
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

// ==========================================
// 1. DASHBOARD / HOME SCREEN
// ==========================================
private fun isAccessibilityServiceEnabled(context: android.content.Context, serviceClass: Class<*>): Boolean {
    val expectedId = "${context.packageName}/${serviceClass.name}"
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledServices.split(':').any { it.equals(expectedId, ignoreCase = true) }
}

private fun isOverlayPermissionEnabled(context: android.content.Context): Boolean {
    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else {
        true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavController) {
    val context = LocalContext.current
    val app = AutoLiveApplication.instance
    val profile by app.repository.storeProfile.collectAsStateWithLifecycle(initialValue = null)
    val dishes by app.repository.allDishes.collectAsStateWithLifecycle(initialValue = emptyList())
    val faqs by app.repository.allQAItems.collectAsStateWithLifecycle(initialValue = emptyList())
    val playLogs by app.repository.allPlayLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val commentLogs by app.repository.allCommentLogs.collectAsStateWithLifecycle(initialValue = emptyList())

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    var accessibilityEnabled by remember { mutableStateOf(false) }
    var overlayEnabled by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isAccessibilityServiceEnabled(context, com.example.service.LiveAccessibilityService::class.java)
                overlayEnabled = isOverlayPermissionEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = profile?.storeName ?: "我的餐厅",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Text(
                            text = profile?.address ?: "未配置店铺地址",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Stats Cards Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard(
                    title = "在售菜品",
                    value = "${dishes.size}",
                    icon = Icons.Default.List,
                    modifier = Modifier.weight(1f),
                    color = GourmetOrange
                )
                StatCard(
                    title = "知识问答",
                    value = "${faqs.size}",
                    icon = Icons.Default.Email,
                    modifier = Modifier.weight(1f),
                    color = FlameAmber
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard(
                    title = "总播报",
                    value = "${playLogs.size}次",
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.weight(1f),
                    color = AccentTeal
                )
                StatCard(
                    title = "拦截弹幕",
                    value = "${commentLogs.size}条",
                    icon = Icons.Default.Email,
                    modifier = Modifier.weight(1f),
                    color = LightAmber
                )
            }

            // CTA: Start Broadcasting Banner
            Card(
                onClick = { navController.navigate("setup") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_broadcast_btn"),
                colors = CardDefaults.cardColors(containerColor = GourmetOrange),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "开启自动助播",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Text(
                            text = "配置A1/A2模式，启动智能直播讲解与回复",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Start",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Quick Operations Grid
            Text(
                text = "系统素材与知识配置",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MenuButton(
                    title = "菜品素材库",
                    desc = "添加菜品与讲解音频",
                    icon = Icons.Default.List,
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate("dishes") }
                )
                MenuButton(
                    title = "智能问答库",
                    desc = "配置弹幕常见解答",
                    icon = Icons.Default.Info,
                    modifier = Modifier.weight(1f),
                    onClick = { navController.navigate("faqs") }
                )
            }

            // System Authorization Check
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateGrey),
                border = BorderStroke(1.dp, BorderGrey)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "服务运行授权",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PermissionStatusRow(
                        title = "无障碍采集权限 (Douyin/Kuaishou 弹幕提取)",
                        isEnabled = accessibilityEnabled,
                        onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                Toast.makeText(context, "请在列表中找到‘餐饮门店自动助播助手’并开启", Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "无法跳转，请手动开启无障碍权限", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Divider(color = BorderGrey, modifier = Modifier.padding(vertical = 8.dp))
                    PermissionStatusRow(
                        title = "悬浮窗叠加权限 (多程序控制悬浮窗)",
                        isEnabled = overlayEnabled,
                        onClick = {
                            try {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        android.net.Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                } else {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "无法跳转，请手动开启悬浮窗权限", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            // Recent Broadcast logs review
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "最近播报记录",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )
                if (playLogs.isNotEmpty()) {
                    TextButton(onClick = {
                        app.applicationScope.launch {
                            app.repository.clearLogs()
                        }
                    }) {
                        Text("清空记录", color = AlertRed, fontSize = 12.sp)
                    }
                }
            }

            if (playLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .background(SlateGrey, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂无播报记录，开启助播后将在此处记录", color = Color.Gray, fontSize = 12.sp)
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateGrey)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        playLogs.take(5).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.text,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${log.taskType} • ${log.title}",
                                        color = GourmetOrange,
                                        fontSize = 10.sp
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Done",
                                    tint = AccentTeal,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .padding(start = 4.dp)
                                )
                            }
                            Divider(color = BorderGrey)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    color: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SlateGrey),
        border = BorderStroke(1.dp, BorderGrey)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = title, fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun MenuButton(
    title: String,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(100.dp),
        colors = CardDefaults.cardColors(containerColor = SlateGrey),
        border = BorderStroke(1.dp, BorderGrey)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = GourmetOrange, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(text = desc, fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PermissionStatusRow(
    title: String,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 12.sp, color = Color.LightGray, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isEnabled) "已授权" else "点击授权",
                color = if (isEnabled) AccentTeal else AlertRed,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Authorize",
                tint = Color.Gray,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// ==========================================
// 2. DISHES MANAGEMENT SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishesScreen(navController: NavController) {
    val app = AutoLiveApplication.instance
    val dishes by app.repository.allDishes.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("菜品素材库", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = GourmetOrange,
                contentColor = Color.White
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Dish")
            }
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        if (dishes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("空空如也，点击右下方添加一道招牌菜吧！", color = Color.Gray)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(dishes) { dish ->
                    DishCard(dish = dish, onClick = {
                        navController.navigate("dish_detail/${dish.dishId}")
                    })
                }
            }
        }

        if (showAddDialog) {
            AddDishDialog(onDismiss = { showAddDialog = false }) { newDish ->
                app.applicationScope.launch {
                    app.repository.saveDish(newDish)
                    // Create default standard script outline for quick editing
                    app.repository.saveAudioScript(AudioScriptEntity(
                        scriptId = "script_${newDish.dishId}_intro",
                        dishId = newDish.dishId,
                        text = "大家看我们新上的${newDish.name}，大火现点现做，价格只要${newDish.price ?: "实惠价"}哦！",
                        scriptType = "INTRO_NORMAL"
                    ))
                    app.repository.saveAudioScript(AudioScriptEntity(
                        scriptId = "script_${newDish.dishId}_selling",
                        dishId = newDish.dishId,
                        text = "家人们戳小黄车下单，这款${newDish.name}分量十足，全场立享特价折扣！",
                        scriptType = "SELLING"
                    ))
                }
                showAddDialog = false
            }
        }
    }
}

@Composable
fun DishCard(dish: DishEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp),
        colors = CardDefaults.cardColors(containerColor = SlateGrey),
        border = BorderStroke(1.dp, if (dish.isSignature) GourmetOrange else BorderGrey)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dish.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (dish.isSignature) {
                        Box(
                            modifier = Modifier
                                .background(GourmetOrange, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("招牌", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${dish.category} • ${dish.price ?: "未定价"}",
                    color = FlameAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (dish.tasteTags.isNotEmpty()) dish.tasteTags.joinToString("、") else "暂无标签",
                fontSize = 10.sp,
                color = Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dish.portion ?: "单人份",
                    fontSize = 10.sp,
                    color = Color.Gray
                )
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit",
                    tint = Color.Gray,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun AddDishDialog(onDismiss: () -> Unit, onSave: (DishEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("热菜") }
    var portion by remember { mutableStateOf("") }
    var tasteTagsText by remember { mutableStateOf("") }
    var sellingPointsText by remember { mutableStateOf("") }
    var isSignature by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateGrey),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "新增菜品资料",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("菜品名称 *") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("价格 (如: 98元) *") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = portion,
                    onValueChange = { portion = it },
                    label = { Text("分量 (如: 适合2-3人)") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tasteTagsText,
                    onValueChange = { tasteTagsText = it },
                    label = { Text("口味标签 (多口味用顿号分隔)") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = sellingPointsText,
                    onValueChange = { sellingPointsText = it },
                    label = { Text("卖点说明") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isSignature,
                        onCheckedChange = { isSignature = it },
                        colors = CheckboxDefaults.colors(checkedColor = GourmetOrange)
                    )
                    Text("标记为推荐招牌菜", color = Color.White, fontSize = 13.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                    Button(
                        onClick = {
                            if (name.isNotEmpty() && price.isNotEmpty()) {
                                val dish = DishEntity(
                                    dishId = "dish_${UUID.randomUUID()}",
                                    name = name,
                                    category = category,
                                    price = price,
                                    portion = portion.ifEmpty { "单人份" },
                                    tasteTags = tasteTagsText.split("、", ",").filter { it.isNotEmpty() },
                                    sellingPoints = sellingPointsText.split("、", ",").filter { it.isNotEmpty() },
                                    isSignature = isSignature
                                )
                                onSave(dish)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GourmetOrange)
                    ) {
                        Text("保存", color = Color.White)
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. DISH DETAIL & SCRIPT EDITOR SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishDetailScreen(dishId: String, navController: NavController) {
    val app = AutoLiveApplication.instance
    val coroutineScope = rememberCoroutineScope()
    var dish by remember { mutableStateOf<DishEntity?>(null) }
    var scripts by remember { mutableStateOf<List<AudioScriptEntity>>(emptyList()) }

    LaunchedEffect(dishId) {
        dish = app.repository.getDishById(dishId)
        app.repository.getScriptsForDishFlow(dishId).collect {
            scripts = it
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(dish?.name ?: "菜品素材详情", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        coroutineScope.launch {
                            dish?.let {
                                app.repository.deleteDishById(it.dishId)
                                navController.navigateUp()
                            }
                        }
                    }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = AlertRed)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            dish?.let { currentDish ->
                // Basic info card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateGrey),
                    border = BorderStroke(1.dp, BorderGrey)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("基本信息", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GourmetOrange)
                        Spacer(modifier = Modifier.height(12.dp))
                        DetailRow(label = "价格", value = currentDish.price ?: "未配置")
                        DetailRow(label = "分量", value = currentDish.portion ?: "未配置")
                        DetailRow(label = "口味", value = currentDish.tasteTags.joinToString("、").ifEmpty { "未配置" })
                        DetailRow(label = "亮点", value = currentDish.sellingPoints.joinToString("、").ifEmpty { "未配置" })
                    }
                }

                // Scripts List section
                Text(
                    text = "直播讲解话术 (音频绑定)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )

                scripts.forEach { script ->
                    ScriptPlayCard(script = script, onUpdateText = { updatedText ->
                        coroutineScope.launch {
                            app.repository.saveAudioScript(script.copy(text = updatedText))
                        }
                    })
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color.Gray, fontSize = 12.sp)
        Text(text = value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ScriptPlayCard(script: AudioScriptEntity, onUpdateText: (String) -> Unit) {
    var isEditing by remember { mutableStateOf(false) }
    var currentText by remember { mutableStateOf(script.text) }
    val app = AutoLiveApplication.instance
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var audioAsset by remember { mutableStateOf<com.example.data.AudioAssetEntity?>(null) }
    LaunchedEffect(script.audioAssetId) {
        script.audioAssetId?.let { assetId ->
            audioAsset = app.repository.getAudioAsset(assetId)
        } ?: run {
            audioAsset = null
        }
    }

    // Recording states
    var showRecorder by remember { mutableStateOf(false) }
    val recordingController = remember { com.example.playback.AudioRecordingController(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordTimer by remember { mutableStateOf(0) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordTimer = 0
            while (isRecording) {
                delay(1000)
                recordTimer++
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateGrey),
        border = BorderStroke(1.dp, BorderGrey)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (script.scriptType) {
                            "INTRO_NORMAL" -> "标准介绍话术"
                            "INTRO_SHORT" -> "短介绍话术"
                            "SELLING" -> "引导促单话术"
                            else -> "其他讲解"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = FlameAmber
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (audioAsset != null) {
                        Surface(
                            color = AccentTeal.copy(0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "已绑真人音",
                                color = AccentTeal,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Surface(
                            color = Color.White.copy(0.1f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "自动合成",
                                color = Color.LightGray,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = {
                    if (isEditing) {
                        onUpdateText(currentText)
                    }
                    isEditing = !isEditing
                }) {
                    Icon(
                        imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = AccentTeal,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isEditing) {
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { currentText = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = script.text,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (showRecorder) {
                // Expanded Custom Sound Recording Board
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
                    border = BorderStroke(1.dp, BorderGrey)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isRecording) "正在录制您的真人原声... 00:${String.format("%02d", recordTimer)}" else "真人原声离线录音棚",
                            color = if (isRecording) AlertRed else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isRecording) {
                                Button(
                                    onClick = {
                                        val path = recordingController.startRecording("script_${script.scriptId}.m4a")
                                        if (path != null) {
                                            isRecording = true
                                        } else {
                                            Toast.makeText(context, "录音初始化失败", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Record", tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("开始录制", fontSize = 11.sp, color = Color.White)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        isRecording = false
                                        val duration = recordingController.stopRecording()
                                        if (duration > 0) {
                                            coroutineScope.launch {
                                                val assetId = "asset_${script.scriptId}"
                                                val asset = com.example.data.AudioAssetEntity(
                                                    audioAssetId = assetId,
                                                    localPath = File(context.filesDir, "script_${script.scriptId}.m4a").absolutePath,
                                                    text = script.text,
                                                    durationMs = duration,
                                                    generatedBy = "RECORD"
                                                )
                                                app.repository.saveAudioAsset(asset)
                                                app.repository.saveAudioScript(script.copy(audioAssetId = assetId))
                                                Toast.makeText(context, "真人音频录制并绑定成功！", Toast.LENGTH_SHORT).show()
                                                showRecorder = false
                                            }
                                        } else {
                                            Toast.makeText(context, "录音时间过短或录制失败", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Warning, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("停止录制", fontSize = 11.sp, color = Color.White)
                                }
                            }

                            Button(
                                onClick = { showRecorder = false },
                                colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("取消", fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Recording actions
                if (audioAsset != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    app.repository.saveAudioScript(script.copy(audioAssetId = null))
                                    Toast.makeText(context, "已解除音频绑定，恢复为自动播报", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AlertRed),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("解除绑定", color = AlertRed, fontSize = 10.sp)
                        }

                        Button(
                            onClick = { showRecorder = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("重录原声", color = Color.White, fontSize = 10.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = { showRecorder = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Mic", tint = AccentTeal, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("录入真人原声", color = AccentTeal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Play / Preview action
                Button(
                    onClick = {
                        app.playbackController.play(
                            com.example.playback.PlayTask(
                                taskType = "DISH_INTRO",
                                text = script.text,
                                priority = 50,
                                audioPath = audioAsset?.localPath
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GourmetOrange),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Listen", tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (audioAsset != null) "试听真人录音" else "听音试听 (TTS)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// 4. FAQ KNOWLEDGE BASE SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaqsScreen(navController: NavController) {
    val app = AutoLiveApplication.instance
    val faqs by app.repository.allQAItems.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("智能知识问答库", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = GourmetOrange,
                contentColor = Color.White
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add FAQ")
            }
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        if (faqs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("暂无问答匹配规则，点击下方加号添加！", color = Color.Gray)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(faqs) { faq ->
                    FaqCard(faq = faq, onDelete = {
                        app.applicationScope.launch {
                            app.repository.deleteQAItemById(faq.qaId)
                        }
                    })
                }
            }
        }

        if (showAddDialog) {
            AddFaqDialog(onDismiss = { showAddDialog = false }) { newFaq ->
                app.applicationScope.launch {
                    app.repository.saveQAItem(newFaq)
                }
                showAddDialog = false
            }
        }
    }
}

@Composable
fun FaqCard(faq: QAItemEntity, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateGrey),
        border = BorderStroke(1.dp, BorderGrey)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "意图: ${faq.intent}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = FlameAmber
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = AlertRed, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Keyword triggers
            Row(verticalAlignment = Alignment.Top) {
                Text("匹配词: ", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = faq.questionPatterns.joinToString(" / "),
                    color = Color.White,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text("播报回复内容:", color = Color.Gray, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = faq.answerText,
                color = Color.LightGray,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun AddFaqDialog(onDismiss: () -> Unit, onSave: (QAItemEntity) -> Unit) {
    var intent by remember { mutableStateOf(IntentType.PRICE.name) }
    var patternsText by remember { mutableStateOf("") }
    var answerText by remember { mutableStateOf("") }

    val intents = IntentType.values().map { it.name }.filter { it != "UNKNOWN" }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateGrey),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "添加知识库问答",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )

                Text("关联问题分类 (意图):", color = Color.White, fontSize = 12.sp)
                var expanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(intent, color = Color.White)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(SlateGrey)
                    ) {
                        intents.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item, color = Color.White) },
                                onClick = {
                                    intent = item
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = patternsText,
                    onValueChange = { patternsText = it },
                    label = { Text("弹幕匹配词 (用顿号“、”分隔，如：多少钱、价格)") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = answerText,
                    onValueChange = { answerText = it },
                    label = { Text("标准回答口播文本") },
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                    Button(
                        onClick = {
                            if (patternsText.isNotEmpty() && answerText.isNotEmpty()) {
                                onSave(
                                    QAItemEntity(
                                        qaId = "qa_${UUID.randomUUID()}",
                                        scope = "STORE",
                                        scopeId = null,
                                        questionPatterns = patternsText.split("、", ",").filter { it.isNotEmpty() },
                                        intent = intent,
                                        answerText = answerText,
                                        audioAssetId = null
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GourmetOrange)
                    ) {
                        Text("保存", color = Color.White)
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. BROADCASTING SETUP SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(navController: NavController) {
    val context = LocalContext.current
    val app = AutoLiveApplication.instance
    val dishes by app.repository.availableDishes.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedMode by remember { mutableStateOf("A1") } // "A1" or "A2"
    var selectedDishIds = remember { mutableStateListOf<String>() }
    var selectedCadence by remember { mutableStateOf(CadenceLevel.NORMAL) }
    var selectedReplyMode by remember { mutableStateOf(ReplyMode.SEMI_AUTO) }
    var selectedPlatform by remember { mutableStateOf("抖音直播") }
    val playState by app.playbackController.state.collectAsStateWithLifecycle()

    val templates = listOf("日常门店直播", "午餐高峰专场", "晚餐聚餐推荐", "新店开业全折")
    var selectedTemplate by remember { mutableStateOf(templates.first()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("开播控制策略配置", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mode choice
            Text("1. 选择助播模式", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    onClick = {
                        selectedMode = "A1"
                        selectedDishIds.clear()
                    },
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = if (selectedMode == "A1") GourmetOrange else SlateGrey),
                    border = BorderStroke(1.dp, if (selectedMode == "A1") GourmetOrange else BorderGrey)
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.List, contentDescription = "A1", tint = Color.White)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("A1 单菜品播放", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                        Text("循环播报单一主推产品", fontSize = 10.sp, color = Color.White.copy(0.8f))
                    }
                }

                Card(
                    onClick = { selectedMode = "A2" },
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = if (selectedMode == "A2") GourmetOrange else SlateGrey),
                    border = BorderStroke(1.dp, if (selectedMode == "A2") GourmetOrange else BorderGrey)
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "A2", tint = Color.White)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("A2 多菜品顺播", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                        Text("顺序循环播报一桌多菜", fontSize = 10.sp, color = Color.White.copy(0.8f))
                    }
                }
            }

            // Dish choices
            Text(
                text = if (selectedMode == "A1") "2. 选择要推荐的主推菜品 (多选一)" else "2. 选择播报轮流的菜品队列 (多选多)",
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 14.sp
            )

            if (dishes.isEmpty()) {
                Text("暂无菜品素材，请先到菜品库添加！", color = AlertRed, fontSize = 12.sp)
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateGrey),
                    border = BorderStroke(1.dp, BorderGrey)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        dishes.forEach { dish ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (selectedMode == "A1") {
                                            selectedDishIds.clear()
                                            selectedDishIds.add(dish.dishId)
                                        } else {
                                            if (selectedDishIds.contains(dish.dishId)) {
                                                selectedDishIds.remove(dish.dishId)
                                            } else {
                                                selectedDishIds.add(dish.dishId)
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(dish.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("${dish.category} • ${dish.price}", color = FlameAmber, fontSize = 11.sp)
                                }
                                Checkbox(
                                    checked = selectedDishIds.contains(dish.dishId),
                                    onCheckedChange = { isChecked ->
                                        if (selectedMode == "A1") {
                                            selectedDishIds.clear()
                                            if (isChecked) selectedDishIds.add(dish.dishId)
                                        } else {
                                            if (isChecked) selectedDishIds.add(dish.dishId) else selectedDishIds.remove(dish.dishId)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = GourmetOrange)
                                )
                            }
                            Divider(color = BorderGrey)
                        }
                    }
                }
            }

            // Live Template Choice
            Text("3. 选择直播模板", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                templates.forEach { temp ->
                    val isSelected = selectedTemplate == temp
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) GourmetOrange else SlateGrey)
                            .border(1.dp, if (isSelected) GourmetOrange else BorderGrey, RoundedCornerShape(8.dp))
                            .clickable { selectedTemplate = temp }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(temp, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Cadence rhythm Level
            Text("4. 选择播报节奏档位", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CadenceLevel.values().forEach { level ->
                    val isSelected = selectedCadence == level
                    Card(
                        onClick = { selectedCadence = level },
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = if (isSelected) GourmetOrange else SlateGrey),
                        border = BorderStroke(1.dp, if (isSelected) GourmetOrange else BorderGrey)
                    ) {
                        Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = level.name,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Reply Mode Selection
            Text("5. 弹幕答复确认模式", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateGrey, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
            ) {
                ReplyMode.values().forEach { mode ->
                    val isSelected = selectedReplyMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReplyMode = mode }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.displayName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = when (mode) {
                                    ReplyMode.AUTO -> "弹幕匹配高置信度回答后直接中断播放解答"
                                    ReplyMode.SEMI_AUTO -> "弹幕匹配解答后悬浮窗提示，一键点击播报回复"
                                    ReplyMode.TIPS_ONLY -> "仅在悬浮窗中显示建议文本，不自动发声播报"
                                },
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedReplyMode = mode },
                            colors = RadioButtonDefaults.colors(selectedColor = GourmetOrange)
                        )
                    }
                    Divider(color = BorderGrey)
                }
            }

            // Voice Synthesis & Engine configurations
            Text("5. 语音引擎 & 播报声音配置", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateGrey),
                border = BorderStroke(1.dp, BorderGrey)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // TTS Diagnostic Banner & Settings Redirection
                    playState.ttsInitError?.let { errorMsg ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = AlertRed.copy(0.15f)),
                            border = BorderStroke(1.dp, AlertRed.copy(0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Warning, contentDescription = "TTS Warning", tint = AlertRed, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("系统内置 TTS 故障/无声音提示", color = AlertRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(errorMsg, color = Color.LightGray, fontSize = 11.sp)
                                Button(
                                    onClick = { app.playbackController.openSystemTtsSettings() },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("打开手机系统 TTS (文字转语音) 输出设置", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } ?: run {
                        // General entry to System TTS Settings for convenience (especially on domestic ROMs like Redmi/Xiaomi)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
                            border = BorderStroke(1.dp, BorderGrey)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.0f)) {
                                    Text("手机本地内置 TTS 音箱管理", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("若本地合成语速太慢、卡顿或无声，可手动切换默认引擎并下载离线中文包。", color = Color.Gray, fontSize = 10.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { app.playbackController.openSystemTtsSettings() },
                                    colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("系统语音设置", color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    // Engine Picker
                    Text("播报音频源模式：", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.example.playback.TtsEngineMode.values().forEach { mode ->
                            val isSelected = playState.ttsEngineMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { app.playbackController.setTtsEngineMode(mode) }
                                    .background(if (isSelected) DeepCharcoal else Color.Transparent, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { app.playbackController.setTtsEngineMode(mode) },
                                    colors = RadioButtonDefaults.colors(selectedColor = GourmetOrange)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(mode.displayName, color = Color.White, fontSize = 13.sp)
                                    Text(
                                        text = when (mode) {
                                            com.example.playback.TtsEngineMode.SYSTEM_TTS -> "使用手机内置 TextToSpeech (依赖设备中文语音包)"
                                            com.example.playback.TtsEngineMode.ONLINE_MOCK -> "火山引擎/百度 API 风格高拟真声音 (支持音色和在线接口切换)"
                                            com.example.playback.TtsEngineMode.SYSTEM_NOTIFICATION -> "通过系统底层合成蜂鸣音 (极低延迟，物理响铃，测试音响极佳)"
                                            com.example.playback.TtsEngineMode.SILENT_SIMULATION -> "仅动画文字不外放声音 (夜间或无人直播推荐)"
                                        },
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    Divider(color = BorderGrey)

                    // Voice Persona Selector
                    Text("播报主播音色款式：", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val voices = listOf(
                            "sweet_female" to "甜美少女",
                            "energetic_female" to "热情女装",
                            "warm_male" to "成熟暖男",
                            "energetic_male" to "活力男声"
                        )
                        voices.forEach { (key, label) ->
                            val isSelected = playState.voiceType == key
                            Card(
                                onClick = { app.playbackController.setVoiceType(key) },
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) GourmetOrange else DeepCharcoal
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Divider(color = BorderGrey)

                    // Prompt Chime Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("开启播报前置提示音 (Ding-Dong)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("每次讲解话术前播放提示音，可瞬间聚拢直播间人气并方便确认扬声器工作状态", color = Color.Gray, fontSize = 11.sp)
                        }
                        Switch(
                            checked = playState.promptChimeEnabled,
                            onCheckedChange = { app.playbackController.setPromptChimeEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = GourmetOrange, checkedTrackColor = GourmetOrange.copy(0.4f))
                        )
                    }
                }
            }

            // Volume Test section (音量测试)
            Text("6. 播报音量测试", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateGrey),
                border = BorderStroke(1.dp, BorderGrey)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("模拟一段开播前扬声器播报测试句", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            app.playbackController.play(
                                com.example.playback.PlayTask(
                                    taskType = "TRANSITION",
                                    text = "这是直播助播音量测试，如果直播间麦克风能够听清这句话，说明当前手机媒体音量合适！",
                                    priority = 90
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BorderGrey),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Test Voice", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("音量测试", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }

            // CTA Launch Assistant
            Button(
                onClick = {
                    if (selectedDishIds.isEmpty()) {
                        Toast.makeText(context, "请选择至少一个菜品素材来进行讲解开播！", Toast.LENGTH_SHORT).show()
                    } else {
                        // Gather entities
                        val selectedList = dishes.filter { selectedDishIds.contains(it.dishId) }
                        app.sessionManager.startSession(
                            mode = selectedMode,
                            selectedDishes = selectedList,
                            cadence = selectedCadence,
                            reply = selectedReplyMode,
                            platform = selectedPlatform
                        )
                        // Launch Live service for real overlay
                        try {
                            val serviceIntent = Intent(context, LiveAssistantService::class.java)
                            context.startService(serviceIntent)
                        } catch (e: Exception) {
                            Log.e("SetupScreen", "Could not start Foreground Service: ${e.message}")
                        }
                        navController.navigate("live_room")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("launch_session_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = GourmetOrange),
                shape = RoundedCornerShape(25.dp)
            ) {
                Text("启动自动助播 & 进入模拟直播室", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
        }
    }
}

// ==========================================
// 6. SIMULATED LIVE STREAMING ROOM SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveRoomScreen(navController: NavController) {
    val app = AutoLiveApplication.instance
    val liveState by app.sessionManager.liveState.collectAsStateWithLifecycle()
    val playState by app.playbackController.state.collectAsStateWithLifecycle()
    val comments by app.sessionManager.comments.collectAsStateWithLifecycle()
    val pendingReplies by app.sessionManager.pendingReplies.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    var commentInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AccentTeal)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("直播助播演示模拟室", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        app.sessionManager.stopSession()
                        navController.navigateUp()
                    }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SlateGrey)
            )
        },
        containerColor = DeepCharcoal
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Feed Simulation View (Visual Assets & Polish)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF2C2C2C), DeepCharcoal)
                        )
                    )
                    .border(1.dp, BorderGrey, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Wave pulsing background simulation
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(GourmetOrange.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Live Video View",
                            tint = GourmetOrange,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "川渝人家直播间 • 实时高清画面收录中",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "正在讲解: ${liveState.currentDish?.name ?: "欢迎新进直播间的朋友们"}",
                        color = FlameAmber,
                        fontSize = 11.sp
                    )
                }
            }

            // Interactive HOVERING CONTROL PANEL (Embedded in simulation screen for direct validation!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SlateGrey),
                border = BorderStroke(2.dp, GourmetOrange) // Accent highlighting
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💡 直播悬浮控制器",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    if (liveState.status == LiveSessionStatus.RUNNING) AccentTeal.copy(0.1f) else AlertRed.copy(0.1f),
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = when (liveState.status) {
                                    LiveSessionStatus.RUNNING -> "智能助播中"
                                    LiveSessionStatus.MANUAL_TAKEOVER -> "人工接管中"
                                    LiveSessionStatus.EMERGENCY_MUTED -> "静音中"
                                    else -> "暂停中"
                                },
                                fontSize = 10.sp,
                                color = if (liveState.status == LiveSessionStatus.RUNNING) AccentTeal else AlertRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Player state panel
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
                        border = BorderStroke(1.dp, BorderGrey)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = playState.currentTask?.let { "正在播报: ${it.dishName ?: "通用播报"}" } ?: "当前静音/等待间隔中...",
                                color = FlameAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = playState.currentTask?.text ?: "当达到节奏间隔时，助手会自动播放菜品卖点或引导福利",
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { playState.speechProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = GourmetOrange,
                                trackColor = BorderGrey,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Media control buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Play/Pause toggle
                        Button(
                            onClick = { app.sessionManager.toggleTakeover() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (liveState.status == LiveSessionStatus.MANUAL_TAKEOVER) AlertRed else GourmetOrange
                            )
                        ) {
                            Icon(
                                imageVector = if (liveState.status == LiveSessionStatus.MANUAL_TAKEOVER) Icons.Default.Warning else Icons.Default.PlayArrow,
                                contentDescription = "Takeover",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (liveState.status == LiveSessionStatus.MANUAL_TAKEOVER) "恢复助播" else "人工接管",
                                fontSize = 11.sp
                            )
                        }

                        // Mute button
                        Button(
                            onClick = { app.sessionManager.setMute(!liveState.isMuted) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BorderGrey)
                        ) {
                            Icon(
                                imageVector = if (liveState.isMuted) Icons.Default.Warning else Icons.Default.PlayArrow,
                                contentDescription = "Mute",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (liveState.isMuted) "取消静音" else "紧急静音", fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // "一键促单" section (One-click Promotion panel)
                    Text("⚡️ 一键促单快捷广播", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    val promos = listOf("优惠", "地址", "套餐", "收藏", "互动", "预订")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        promos.forEach { type ->
                            Button(
                                onClick = { app.sessionManager.triggerPromo(type) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SlateGrey),
                                border = BorderStroke(1.dp, BorderGrey),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(type, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Dynamic Pending Replies (半自动确认 / Pending Answers dialog)
            AnimatedVisibility(
                visible = pendingReplies.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val reply = pendingReplies.firstOrNull()
                if (reply != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SlateGrey),
                        border = BorderStroke(1.dp, AccentTeal)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🙋 请确认以下匹配弹幕播报回复", color = AccentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("来源: ${reply.source}", color = Color.Gray, fontSize = 10.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${reply.commentText}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = reply.replyText,
                                color = Color.LightGray,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { app.sessionManager.ignorePendingReply(reply) }) {
                                    Text("忽略", color = Color.Gray, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { app.sessionManager.confirmPendingReply(reply) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentTeal),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("确认播报", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Scrolling chat / commentary feed section
            Text("💬 弹幕滚动流 (实时模拟测试)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = SlateGrey),
                border = BorderStroke(1.dp, BorderGrey)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    reverseLayout = true
                ) {
                    items(comments) { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${comment.userName}: ",
                                color = FlameAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = comment.text,
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                        Divider(color = BorderGrey, thickness = 0.5.dp)
                    }
                }
            }

            // Input to post custom simulated comments immediately for test validation
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("在此输入测试弹幕...", fontSize = 12.sp) },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.LightGray),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (commentInput.isNotEmpty()) {
                            coroutineScope.launch {
                                app.sessionManager.postComment("测试粉丝", commentInput)
                                commentInput = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GourmetOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("发送", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}
