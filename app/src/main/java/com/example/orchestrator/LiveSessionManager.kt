package com.example.orchestrator

import android.content.Context
import android.util.Log
import com.example.comment.*
import com.example.data.*
import com.example.playback.*
import com.example.repository.LiveAssistantRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

enum class LiveSessionStatus {
    IDLE,
    RUNNING,
    PAUSED,
    MANUAL_TAKEOVER,
    EMERGENCY_MUTED,
    STOPPED
}

enum class CadenceLevel(val displayName: String, val idleIntervalMs: Long) {
    QUIET("安静 (3分钟)", 180000L),
    NORMAL("正常 (1.5分钟)", 90000L),
    ACTIVE("活跃 (45秒)", 45000L),
    PEAK("高峰 (20秒)", 20000L)
}

enum class ReplyMode(val displayName: String) {
    AUTO("全自动回复"),
    SEMI_AUTO("半自动确认"),
    TIPS_ONLY("仅弹幕提示")
}

data class LiveState(
    val status: LiveSessionStatus = LiveSessionStatus.IDLE,
    val mode: String = "A1", // "A1" or "A2"
    val selectedDishes: List<DishEntity> = emptyList(),
    val currentDishIndex: Int = 0,
    val currentDish: DishEntity? = null,
    val cadenceLevel: CadenceLevel = CadenceLevel.NORMAL,
    val replyMode: ReplyMode = ReplyMode.SEMI_AUTO,
    val isMuted: Boolean = false,
    val livePlatform: String = "抖音直播"
)

class LiveSessionManager(
    private val context: Context,
    private val repository: LiveAssistantRepository,
    private val playbackController: AudioPlaybackController,
    private val scope: CoroutineScope
) {
    private val commentProcessor = CommentProcessor(repository, context)

    private val _liveState = MutableStateFlow(LiveState())
    val liveState: StateFlow<LiveState> = _liveState.asStateFlow()

    // Queues
    private val mainQueue = mutableListOf<PlayTask>()
    private val interruptQueue = mutableListOf<PlayTask>()

    // Pending Replies (for Semi-Auto Mode)
    private val _pendingReplies = MutableStateFlow<List<ReplyResult>>(emptyList())
    val pendingReplies: StateFlow<List<ReplyResult>> = _pendingReplies.asStateFlow()

    // Comments & Logs
    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _playHistory = MutableStateFlow<List<PlayLogEntity>>(emptyList())
    val playHistory: StateFlow<List<PlayLogEntity>> = _playHistory.asStateFlow()

    private var sessionId = ""
    private var controlJob: Job? = null
    private var commentGeneratorJob: Job? = null

    // A1 Mode track
    private var lastA1ScriptType = "INTRO_NORMAL"

    init {
        // Wire up finished callbacks
        playbackController.onTaskFinished = { task ->
            scope.launch {
                // Log the played task
                val log = PlayLogEntity(
                    logId = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    taskType = task.taskType,
                    title = task.dishName ?: "通用播报",
                    text = task.text,
                    dishId = task.dishId,
                    startTime = System.currentTimeMillis() - 5000,
                    endTime = System.currentTimeMillis(),
                    completed = true
                )
                repository.savePlayLog(log)
                _playHistory.value = listOf(log) + _playHistory.value

                // If in running state and mainQueue empty, generate next tasks
                if (_liveState.value.status == LiveSessionStatus.RUNNING) {
                    scheduleNextItemDelay()
                }
            }
        }
    }

    fun startSession(
        mode: String,
        selectedDishes: List<DishEntity>,
        cadence: CadenceLevel,
        reply: ReplyMode,
        platform: String
    ) {
        sessionId = UUID.randomUUID().toString()
        _liveState.value = LiveState(
            status = LiveSessionStatus.RUNNING,
            mode = mode,
            selectedDishes = selectedDishes,
            currentDishIndex = 0,
            currentDish = selectedDishes.firstOrNull(),
            cadenceLevel = cadence,
            replyMode = reply,
            isMuted = false,
            livePlatform = platform
        )

        mainQueue.clear()
        interruptQueue.clear()
        _pendingReplies.value = emptyList()
        _comments.value = emptyList()
        _playHistory.value = emptyList()

        // Configure playback speed/rate based on cadence
        playbackController.setSpeed(when (cadence) {
            CadenceLevel.QUIET -> 0.95f
            CadenceLevel.NORMAL -> 1.0f
            CadenceLevel.ACTIVE -> 1.05f
            CadenceLevel.PEAK -> 1.15f
        })

        playbackController.setMute(false)

        // Launch loops
        startLoops()

        // Insert first Welcome task
        scope.launch {
            val welcomeText = "川渝人家直播间开播啦！今天给大家精心准备了我们店的招牌菜和超值套餐。希望各位家人们多多支持，点赞关注哈！"
            val task = PlayTask(
                taskType = "TRANSITION",
                text = welcomeText,
                priority = 60
            )
            playbackController.play(task)
        }
    }

    private fun startLoops() {
        controlJob?.cancel()
        controlJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (_liveState.value.status == LiveSessionStatus.RUNNING &&
                    playbackController.state.value.status == PlaybackStatus.IDLE) {

                    // 1. Check Interrupt Queue (e.g. Approved Comments, One-click Promos)
                    if (interruptQueue.isNotEmpty()) {
                        val task = interruptQueue.removeAt(0)
                        playbackController.play(task)
                    }
                    // 2. Check Main Loop Tasks
                    else if (mainQueue.isNotEmpty()) {
                        val task = mainQueue.removeAt(0)
                        playbackController.play(task)
                    }
                }
            }
        }

        // Simulates realistic incoming Comments to show off the auto-broadcaster capabilities in real-time
        commentGeneratorJob?.cancel()
        commentGeneratorJob = scope.launch {
            val mockUsers = listOf("张三", "王力", "小红", "美食家大李", "吃货小吴", "甜甜圈", "吃香喝辣", "江南烟雨")
            val mockComments = listOf(
                "这个酸菜鱼多少钱？",
                "鱼刺多不多啊？小孩可以吃吗？",
                "辣不辣呀？能不能做不辣的？",
                "你们店地址在哪里？有停车场吗？",
                "营业到几点钟关门？",
                "两个人怎么点比较划算？",
                "现在直播间有折扣吗？怎么购买优惠套餐？",
                "牛蛙是一整锅吗？蛙多大？",
                "外卖可以点到吗？送得快吗？",
                "看起来很有食欲，今天就去吃！",
                "老板关注了，有冰粉送吗？"
            )

            while (isActive) {
                // Wait between 12 to 20 seconds to post a simulated comment
                delay((10000..18000).random().toLong())
                if (_liveState.value.status == LiveSessionStatus.RUNNING) {
                    val user = mockUsers.random()
                    val text = mockComments.random()
                    postComment(user, text)
                }
            }
        }
    }

    private var delayJob: Job? = null
    private fun scheduleNextItemDelay() {
        delayJob?.cancel()
        delayJob = scope.launch {
            // Wait according to cadence level
            val interval = _liveState.value.cadenceLevel.idleIntervalMs
            delay(interval)

            if (_liveState.value.status == LiveSessionStatus.RUNNING &&
                playbackController.state.value.status == PlaybackStatus.IDLE) {

                generateNextMainTask()
            }
        }
    }

    private suspend fun generateNextMainTask() {
        val state = _liveState.value
        if (state.selectedDishes.isEmpty()) return

        if (state.mode == "A1") {
            // Single Dish Loops through intro, standard, selling wordings
            val dish = state.currentDish ?: return
            val scripts = repository.getScriptsForDish(dish.dishId)
            if (scripts.isEmpty()) return

            val nextType = when (lastA1ScriptType) {
                "INTRO_NORMAL" -> "INTRO_SHORT"
                "INTRO_SHORT" -> "SELLING"
                else -> "INTRO_NORMAL"
            }
            lastA1ScriptType = nextType

            val targetScript = scripts.find { it.scriptType == nextType } ?: scripts.first()
            val audioPath = targetScript.audioAssetId?.let { repository.getAudioAsset(it)?.localPath }
            mainQueue.add(PlayTask(
                taskType = targetScript.scriptType,
                text = targetScript.text,
                dishId = dish.dishId,
                dishName = dish.name,
                priority = 50,
                audioPath = audioPath
            ))
        } else {
            // A2 Mode: multi dish loop
            val index = (state.currentDishIndex + 1) % state.selectedDishes.size
            val dish = state.selectedDishes[index]

            _liveState.value = state.copy(
                currentDishIndex = index,
                currentDish = dish
            )

            val scripts = repository.getScriptsForDish(dish.dishId)
            val script = scripts.find { it.scriptType == "INTRO_SHORT" } ?: scripts.firstOrNull()

            if (script != null) {
                // Prepend Transition phrase
                val transition = "下面接着给大家介绍我们店的另一款主打产品——${dish.name}！"
                val audioPath = script.audioAssetId?.let { repository.getAudioAsset(it)?.localPath }
                mainQueue.add(PlayTask(
                    taskType = "TRANSITION",
                    text = transition,
                    dishId = dish.dishId,
                    dishName = dish.name,
                    priority = 50
                ))
                mainQueue.add(PlayTask(
                    taskType = script.scriptType,
                    text = script.text,
                    dishId = dish.dishId,
                    dishName = dish.name,
                    priority = 50,
                    audioPath = audioPath
                ))
            }
        }
    }

    // Manual Promotion triggered via "一键促单" buttons in floating controls
    fun triggerPromo(promoType: String) {
        val state = _liveState.value
        if (state.status != LiveSessionStatus.RUNNING) return

        val text = when (promoType) {
            "优惠" -> "家人们！赶紧关注直播间，右下角一号链接大双人套餐限时特惠，原价188元现在直播抢购立减60元，只需128元！"
            "地址" -> {
                val profile = state.selectedDishes.firstOrNull()?.let { "" } ?: ""
                "大伙问地址看这里：咱们店在上海杨浦区五角场翔殷路1099号合生汇商场4楼西侧！地铁10号线直达，非常方便，周末带家人朋友一起来搓一顿吧！"
            }
            "套餐" -> "隆重推荐我们的招牌超值合家欢套餐，里面有2斤老坛酸菜鱼、特色口水鸡、凉拌木耳，还额外送手工冰粉哦！"
            "收藏" -> "点点关注不迷路！左上角小红心帮忙点到一万，只要关注了我们直播间，到店堂食免费送手工玫瑰红糖冰粉一份！"
            "互动" -> "大家想看哪道菜？可以在公屏上扣字告诉我，招牌酸菜鱼扣1，特色干锅蛙扣2，我马上给你们现场转播讲解！"
            "预订" -> "由于晚市客流较大，建议想晚上就餐的家人们提前在美团上或者拨打电话 021-65432109 线上取号，避免排队等候哦！"
            else -> "欢迎新进来的朋友，点个关注，今天在直播间下单优惠多多！"
        }

        val task = PlayTask(
            taskType = "PROMOTION",
            text = text,
            priority = 90, // Manual actions have high priority!
            canInterrupt = true
        )

        // Insert into front of queue or interrupt current
        interruptQueue.add(0, task)
        playbackController.interrupt(task)
    }

    // Toggle manual takeover (暂停助播 / 人工接管)
    fun toggleTakeover() {
        val state = _liveState.value
        if (state.status == LiveSessionStatus.RUNNING) {
            playbackController.pause()
            _liveState.value = state.copy(status = LiveSessionStatus.MANUAL_TAKEOVER)
        } else if (state.status == LiveSessionStatus.MANUAL_TAKEOVER) {
            _liveState.value = state.copy(status = LiveSessionStatus.RUNNING)
            playbackController.resume()
        }
    }

    // Emergency Mute (一键静音)
    fun setMute(muted: Boolean) {
        _liveState.value = _liveState.value.copy(isMuted = muted)
        playbackController.setMute(muted)
    }

    fun pauseSession() {
        if (_liveState.value.status == LiveSessionStatus.RUNNING) {
            playbackController.pause()
            _liveState.value = _liveState.value.copy(status = LiveSessionStatus.PAUSED)
        }
    }

    fun resumeSession() {
        if (_liveState.value.status == LiveSessionStatus.PAUSED) {
            _liveState.value = _liveState.value.copy(status = LiveSessionStatus.RUNNING)
            playbackController.resume()
        }
    }

    fun stopSession() {
        controlJob?.cancel()
        commentGeneratorJob?.cancel()
        delayJob?.cancel()
        playbackController.stop()
        _liveState.value = _liveState.value.copy(status = LiveSessionStatus.STOPPED)
    }

    // Simulate / Process incoming Comment
    suspend fun postComment(userName: String, text: String) {
        val comment = Comment(
            id = UUID.randomUUID().toString(),
            userName = userName,
            text = text
        )

        // Update active comments list (keep last 30)
        _comments.value = (listOf(comment) + _comments.value).take(30)

        // Classify intent
        val intent = commentProcessor.classifyIntent(text)
        val targetDish = commentProcessor.resolveTargetDish(text, _liveState.value.selectedDishes, _liveState.value.currentDish)

        // Match KB / Generates reply
        val result = commentProcessor.matchKnowledge(
            comment = comment,
            intent = intent,
            targetDish = targetDish,
            selectedDishes = _liveState.value.selectedDishes
        )

        // Store comment in SQLite DB logs
        val commentLog = CommentLogEntity(
            commentId = comment.id,
            sessionId = sessionId,
            platform = _liveState.value.livePlatform,
            userName = userName,
            text = text,
            intent = intent.name,
            replied = result != null,
            replyText = result?.replyText
        )
        repository.saveCommentLog(commentLog)

        if (result != null) {
            val mode = _liveState.value.replyMode
            if (mode == ReplyMode.AUTO || (mode == ReplyMode.SEMI_AUTO && result.shouldAutoPlay)) {
                // Auto speak
                speakCommentReply(result)
            } else if (mode == ReplyMode.SEMI_AUTO) {
                // Push to pending list
                _pendingReplies.value = _pendingReplies.value + result
            }
            // Tips only mode will just display the tips, no audio interruption
        }
    }

    fun confirmPendingReply(reply: ReplyResult) {
        // Remove from pending
        _pendingReplies.value = _pendingReplies.value.filter { it.commentId != reply.commentId }
        // Play reply
        speakCommentReply(reply)
    }

    fun ignorePendingReply(reply: ReplyResult) {
        _pendingReplies.value = _pendingReplies.value.filter { it.commentId != reply.commentId }
    }

    private fun speakCommentReply(reply: ReplyResult) {
        // Build transition hook
        val transitionHook = when (reply.intent) {
            IntentType.PRICE -> "有家人在公屏里问到价格哈，在这里统一回复一下："
            IntentType.LOCATION -> "看到有朋友在弹幕里找咱们店的位置，听好了哈："
            IntentType.HOURS -> "有位朋友问几点营业，店员小姐姐回答你哈："
            IntentType.TASTE -> "有吃货朋友担心口味，我给你说说哈："
            else -> "刚才看到家人的留言了，在这里说明一下哈："
        }

        val fullText = "$transitionHook ${reply.replyText}"
        val task = PlayTask(
            taskType = "COMMENT_REPLY",
            text = fullText,
            dishName = reply.commentText, // show origin comment in player title
            priority = 80,
            canInterrupt = true
        )

        // Stop current audio and speak reply
        playbackController.interrupt(task)
    }

    fun destroy() {
        stopSession()
        playbackController.destroy()
    }
}
