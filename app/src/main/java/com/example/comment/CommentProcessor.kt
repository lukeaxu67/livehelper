package com.example.comment

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.*
import com.example.repository.LiveAssistantRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class IntentType {
    PRICE,
    TASTE,
    PORTION,
    LOCATION,
    HOURS,
    PROMOTION,
    TAKEOUT,
    RECOMMEND,
    GENERAL_CHAT,
    UNKNOWN
}

data class Comment(
    val id: String,
    val userName: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class ReplyResult(
    val commentId: String,
    val commentText: String,
    val replyText: String,
    val intent: IntentType,
    val confidence: Float,
    val source: String, // "LOCAL_FAQ", "GEMINI_AI", "DISH_DETAILS", "STORE_PROFILE", "DOUYIN_MOCK"
    val shouldAutoPlay: Boolean
)

class CommentProcessor(
    private val repository: LiveAssistantRepository,
    private val context: Context
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    // 1. Classify Intent based on simple, robust keyword rules
    fun classifyIntent(text: String): IntentType {
        val lower = text.lowercase()
        return when {
            lower.contains("几钱") || lower.contains("多少钱") || lower.contains("价格") || lower.contains("多少米") || lower.contains("贵不贵") || lower.contains("便宜") || lower.contains("怎么卖") -> IntentType.PRICE
            lower.contains("辣") || lower.contains("味道") || lower.contains("咸") || lower.contains("甜") || lower.contains("清淡") || lower.contains("酸不酸") || lower.contains("口味") -> IntentType.TASTE
            lower.contains("几人") || lower.contains("分量") || lower.contains("几口") || lower.contains("够吃") || lower.contains("够几个人") || lower.contains("多大") || lower.contains("大小") -> IntentType.PORTION
            lower.contains("在哪") || lower.contains("地址") || lower.contains("位置") || lower.contains("怎么走") || lower.contains("导航") || lower.contains("哪里") || lower.contains("哪个区") -> IntentType.LOCATION
            lower.contains("几点") || lower.contains("营业") || lower.contains("开门") || lower.contains("关门") || lower.contains("打烊") || lower.contains("早市") || lower.contains("晚市") -> IntentType.HOURS
            lower.contains("优惠") || lower.contains("折扣") || lower.contains("活动") || lower.contains("便宜点") || lower.contains("券") || lower.contains("福利") || lower.contains("打折") -> IntentType.PROMOTION
            lower.contains("外卖") || lower.contains("打包") || lower.contains("自提") || lower.contains("送货") -> IntentType.TAKEOUT
            lower.contains("推荐") || lower.contains("招牌") || lower.contains("吃什么") || lower.contains("点什么") || lower.contains("最好吃") -> IntentType.RECOMMEND
            lower.contains("你好") || lower.contains("支持") || lower.contains("老板") || lower.contains("加油") || lower.contains("主播") -> IntentType.GENERAL_CHAT
            else -> IntentType.UNKNOWN
        }
    }

    // 2. Resolve target dish from current playing context and text
    fun resolveTargetDish(text: String, dishes: List<DishEntity>, currentDish: DishEntity?): DishEntity? {
        // Look for exact matches in the text first
        for (dish in dishes) {
            if (text.contains(dish.name) || dish.name.contains(text)) {
                return dish
            }
        }
        // Fall back to current presented dish
        return currentDish
    }

    // 3. Match Knowledge Base (Local DB FAQ, Store Profile, or Dish detail)
    suspend fun matchKnowledge(
        comment: Comment,
        intent: IntentType,
        targetDish: DishEntity?,
        selectedDishes: List<DishEntity>
    ): ReplyResult? = withContext(Dispatchers.IO) {
        val text = comment.text
        val profile = repository.getStoreProfileDirect()
        val allFaqs = repository.getEnabledQAItems()

        // Match 1: Check Local FAQ questions
        var bestFaq: QAItemEntity? = null
        var maxFaqScore = 0f
        for (faq in allFaqs) {
            var score = 0f
            // If intent matches, baseline score is 0.5
            if (faq.intent == intent.name) {
                score += 0.4f
            }
            // Check keyword patterns
            for (pattern in faq.questionPatterns) {
                if (text.contains(pattern)) {
                    score += 0.5f
                    break
                }
            }
            if (score > maxFaqScore) {
                maxFaqScore = score
                bestFaq = faq
            }
        }

        if (bestFaq != null && maxFaqScore >= 0.7f) {
            // Found high-confidence local FAQ!
            return@withContext ReplyResult(
                commentId = comment.id,
                commentText = comment.text,
                replyText = replacePlaceholders(bestFaq.answerText, targetDish, profile),
                intent = intent,
                confidence = maxFaqScore.coerceIn(0f, 1f),
                source = "LOCAL_FAQ",
                shouldAutoPlay = maxFaqScore >= 0.8f
            )
        }

        // Match 2: Try to resolve dynamically based on intent + structured entities
        if (targetDish != null) {
            when (intent) {
                IntentType.PRICE -> {
                    targetDish.price?.let { price ->
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "咱们家这道${targetDish.name}价格是${price}哦，现在直播间下单还有限时福利！",
                            intent = intent,
                            confidence = 0.9f,
                            source = "DISH_DETAILS",
                            shouldAutoPlay = true
                        )
                    }
                }
                IntentType.TASTE -> {
                    if (targetDish.tasteTags.isNotEmpty()) {
                        val tastes = targetDish.tasteTags.joinToString("、")
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "这道${targetDish.name}的口味是${tastes}的，点单的时候还可以跟店员备注微辣或者免辣哦！",
                            intent = intent,
                            confidence = 0.9f,
                            source = "DISH_DETAILS",
                            shouldAutoPlay = true
                        )
                    }
                }
                IntentType.PORTION -> {
                    targetDish.portion?.let { portion ->
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "告诉大家，我们这盘${targetDish.name}分量是${portion}，两个人点一个菜完全够吃啦！",
                            intent = intent,
                            confidence = 0.9f,
                            source = "DISH_DETAILS",
                            shouldAutoPlay = true
                        )
                    }
                }
                else -> {}
            }
        }

        // Match 3: Dynamic Store Profile Queries
        if (profile != null) {
            when (intent) {
                IntentType.LOCATION -> {
                    profile.address?.let { address ->
                        val nav = profile.navigationText ?: ""
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "咱们店地址在：${address}，${nav}。想过来尝鲜的朋友可以用高德地图直接导航，店名是${profile.storeName}哦！",
                            intent = intent,
                            confidence = 0.95f,
                            source = "STORE_PROFILE",
                            shouldAutoPlay = true
                        )
                    }
                }
                IntentType.HOURS -> {
                    profile.businessHours?.let { hours ->
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "我们店每天营业时间是 ${hours}，下午厨房不打烊，大家随时可以安排好时间过来就餐哈！",
                            intent = intent,
                            confidence = 0.95f,
                            source = "STORE_PROFILE",
                            shouldAutoPlay = true
                        )
                    }
                }
                IntentType.PROMOTION -> {
                    profile.discountInfo?.let { discount ->
                        return@withContext ReplyResult(
                            commentId = comment.id,
                            commentText = comment.text,
                            replyText = "对的！今天的折扣力度特别大：${discount}，想吃的朋友赶紧囤一张双人餐团购券吧！",
                            intent = intent,
                            confidence = 0.9f,
                            source = "STORE_PROFILE",
                            shouldAutoPlay = true
                        )
                    }
                }
                else -> {}
            }
        }

        // Match 4: Moderate confidence FAQ Match (Needs confirmation)
        if (bestFaq != null && maxFaqScore >= 0.4f) {
            return@withContext ReplyResult(
                commentId = comment.id,
                commentText = comment.text,
                replyText = replacePlaceholders(bestFaq.answerText, targetDish, profile),
                intent = intent,
                confidence = maxFaqScore,
                source = "LOCAL_FAQ",
                shouldAutoPlay = false // Semi-automatic (requires clicking play)
            )
        }

        // Match 5: Fallback to Gemini AI if API key is configured
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val responseText = callGeminiApi(comment.text, targetDish, selectedDishes, profile, apiKey)
                if (responseText.isNotEmpty()) {
                    return@withContext ReplyResult(
                        commentId = comment.id,
                        commentText = comment.text,
                        replyText = responseText,
                        intent = intent,
                        confidence = 0.85f,
                        source = "GEMINI_AI",
                        shouldAutoPlay = true
                    )
                }
            } catch (e: Exception) {
                Log.e("CommentProcessor", "Gemini API Call failed: ${e.message}")
            }
        }

        // Match 6: Default fallback answer
        val defaultText = when (intent) {
            IntentType.RECOMMEND -> "欢迎朋友！我们家的招牌菜是老坛酸菜鱼和香辣跳跳蛙，到店必点！都是精选鲜活食材现做的，味道绝对让你惊艳！"
            IntentType.TAKEOUT -> "我们支持美团和饿了么外卖下单，也可以在小程序里自提哦，搜索‘川渝人家’就能下单啦！"
            IntentType.GENERAL_CHAT -> "欢迎来到直播间！点点关注不迷路，进店就餐送玫瑰红糖冰粉一份哦！"
            else -> "欢迎这位进入直播间的朋友，关于就餐和优惠，可以点击屏幕下方小黄车查看或者询问主播哦！"
        }

        ReplyResult(
            commentId = comment.id,
            commentText = comment.text,
            replyText = defaultText,
            intent = intent,
            confidence = 0.5f,
            source = "DOUYIN_MOCK",
            shouldAutoPlay = false
        )
    }

    private fun replacePlaceholders(answer: String, dish: DishEntity?, profile: StoreProfileEntity?): String {
        var text = answer
        if (dish != null) {
            text = text.replace("{DISH_NAME}", dish.name)
                .replace("{DISH_PRICE}", dish.price ?: "")
                .replace("{DISH_PORTION}", dish.portion ?: "")
        }
        if (profile != null) {
            text = text.replace("{STORE_NAME}", profile.storeName)
                .replace("{STORE_ADDRESS}", profile.address ?: "")
                .replace("{STORE_HOURS}", profile.businessHours ?: "")
        }
        return text
    }

    private suspend fun callGeminiApi(
        commentText: String,
        targetDish: DishEntity?,
        selectedDishes: List<DishEntity>,
        profile: StoreProfileEntity?,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        val dishesInfo = selectedDishes.joinToString("; ") { dish ->
            "${dish.name}(价格:${dish.price},口味:${dish.tasteTags.joinToString(",")},分量:${dish.portion},卖点:${dish.sellingPoints.joinToString(",")})"
        }
        val storeInfo = profile?.let {
            "店名:${it.storeName},地址:${it.address},营业时间:${it.businessHours},优惠折扣:${it.discountInfo}"
        } ?: ""

        val systemInstruction = """
            你是餐饮门店直播助播AI助手，负责帮主播回答观众的弹幕。
            你必须仅基于以下提供的门店资料和菜品信息进行简短、口语化的语音回答。
            门店信息：$storeInfo
            在售菜品列表：$dishesInfo
            当前展示推荐的菜品：${targetDish?.name ?: "无"}
            
            规则：
            1. 答案必须限制在40字以内，非常适合语音口播，亲切自然。
            2. 不要编造价格、优惠、地址、营业时间。如果不确定，说“这个问题需要到店跟服务员确认一下哈”。
            3. 拒绝回答与餐饮、美食、本店铺完全无关的闲聊或敏感话题，回答“欢迎来到直播间，多关注我们的美食哈”。
        """.trimIndent()

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val jsonRequest = JSONObject().apply {
            put("contents", org.json.JSONArray().put(JSONObject().apply {
                put("parts", org.json.JSONArray().put(JSONObject().apply {
                    put("text", commentText)
                }))
            }))
            put("systemInstruction", JSONObject().apply {
                put("parts", org.json.JSONArray().put(JSONObject().apply {
                    put("text", systemInstruction)
                }))
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.5)
                put("maxOutputTokens", 80)
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonRequest.toString().toRequestBody(mediaType)

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext ""
            val responseBodyString = response.body?.string() ?: return@withContext ""
            val jsonResponse = JSONObject(responseBodyString)
            val candidates = jsonResponse.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val content = candidates.getJSONObject(0).optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    return@withContext parts.getJSONObject(0).optString("text").trim()
                }
            }
            return@withContext ""
        }
    }
}
