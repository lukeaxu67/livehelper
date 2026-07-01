package com.example.repository

import com.example.data.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class LiveAssistantRepository(private val dao: AppDao) {

    val storeProfile: Flow<StoreProfileEntity?> = dao.getStoreProfileFlow()
    val allDishes: Flow<List<DishEntity>> = dao.getAllDishesFlow()
    val availableDishes: Flow<List<DishEntity>> = dao.getAvailableDishesFlow()
    val allAudioScripts: Flow<List<AudioScriptEntity>> = dao.getAllAudioScriptsFlow()
    val allQAItems: Flow<List<QAItemEntity>> = dao.getAllQAItemsFlow()
    val allActivityItems: Flow<List<ActivityItemEntity>> = dao.getAllActivityItemsFlow()
    val allPlayLogs: Flow<List<PlayLogEntity>> = dao.getAllPlayLogsFlow()
    val allCommentLogs: Flow<List<CommentLogEntity>> = dao.getAllCommentLogsFlow()

    fun getCommentLogsForSession(sessionId: String): Flow<List<CommentLogEntity>> {
        return dao.getCommentLogsForSessionFlow(sessionId)
    }

    fun getPlayLogsForSession(sessionId: String): Flow<List<PlayLogEntity>> {
        return dao.getPlayLogsForSessionFlow(sessionId)
    }

    suspend fun getStoreProfileDirect(): StoreProfileEntity? {
        return dao.getStoreProfile()
    }

    suspend fun saveStoreProfile(profile: StoreProfileEntity) {
        dao.insertStoreProfile(profile)
    }

    suspend fun getDishById(dishId: String): DishEntity? {
        return dao.getDishById(dishId)
    }

    suspend fun saveDish(dish: DishEntity) {
        dao.insertDish(dish)
    }

    suspend fun deleteDishById(dishId: String) {
        dao.deleteDishById(dishId)
    }

    fun getScriptsForDishFlow(dishId: String): kotlinx.coroutines.flow.Flow<List<AudioScriptEntity>> {
        return dao.getScriptsForDishFlow(dishId)
    }

    suspend fun getScriptsForDish(dishId: String): List<AudioScriptEntity> {
        return dao.getScriptsForDish(dishId)
    }

    suspend fun getGeneralScripts(): List<AudioScriptEntity> {
        return dao.getGeneralScripts()
    }

    suspend fun saveAudioScript(script: AudioScriptEntity) {
        dao.insertAudioScript(script)
    }

    suspend fun deleteAudioScriptById(scriptId: String) {
        dao.deleteAudioScriptById(scriptId)
    }

    suspend fun getAudioAsset(audioAssetId: String): AudioAssetEntity? {
        return dao.getAudioAsset(audioAssetId)
    }

    suspend fun saveAudioAsset(asset: AudioAssetEntity) {
        dao.insertAudioAsset(asset)
    }

    suspend fun saveQAItem(qaItem: QAItemEntity) {
        dao.insertQAItem(qaItem)
    }

    suspend fun deleteQAItemById(qaId: String) {
        dao.deleteQAItemById(qaId)
    }

    suspend fun getEnabledQAItems(): List<QAItemEntity> {
        return dao.getEnabledQAItems()
    }

    suspend fun saveActivityItem(activity: ActivityItemEntity) {
        dao.insertActivityItem(activity)
    }

    suspend fun deleteActivityItemById(activityId: String) {
        dao.deleteActivityItemById(activityId)
    }

    suspend fun getEnabledActivityItems(): List<ActivityItemEntity> {
        return dao.getEnabledActivityItems()
    }

    suspend fun savePlayLog(log: PlayLogEntity) {
        dao.insertPlayLog(log)
    }

    suspend fun saveCommentLog(log: CommentLogEntity) {
        dao.insertCommentLog(log)
    }

    suspend fun clearLogs() {
        dao.clearPlayLogs()
        dao.clearCommentLogs()
    }

    suspend fun checkAndPrepulateIfNeeded() {
        val currentProfile = dao.getStoreProfile()
        if (currentProfile == null) {
            // 1. Store Profile
            val profile = StoreProfileEntity(
                storeId = "川渝人家_001",
                storeName = "川渝人家招牌酸菜鱼 (五角场店)",
                address = "上海市杨浦区翔殷路1099号合生汇4楼L4-12",
                navigationText = "合生汇商场4楼，靠近西侧观光电梯直达",
                businessHours = "11:00 - 22:00",
                reservationInfo = "午市无需预约，晚市建议在 17:30 前到店或在线取号",
                parkingInfo = "商场地下停车场，凭就餐消费小票可兑换2小时免费停车券",
                phone = "021-65432109",
                discountInfo = "直播间专属福利：双人酸菜鱼套餐原价188元，直播抢购价只需128元！"
            )
            dao.insertStoreProfile(profile)

            // 2. Sample Dishes
            val dish1 = DishEntity(
                dishId = "dish_suancaiyu",
                name = "金牌老坛酸菜鱼",
                category = "招牌热菜",
                price = "98元",
                portion = "适合2-3人食用",
                tasteTags = listOf("微辣", "酸爽", "鲜美"),
                sellingPoints = listOf("活鱼现杀", "老坛泡菜发酵220天", "鱼片嫩滑无刺"),
                isSignature = true
            )
            val dish2 = DishEntity(
                dishId = "dish_niuwaguo",
                name = "香辣跳跳蛙锅",
                category = "特色干锅",
                price = "128元",
                portion = "适合2-4人食用",
                tasteTags = listOf("中辣", "麻辣", "鲜香"),
                sellingPoints = listOf("精选健壮肉蛙", "现点现炒", "配菜丰富入味"),
                isSignature = true
            )
            val dish3 = DishEntity(
                dishId = "dish_koushuiji",
                name = "川味口水鸡",
                category = "精美凉菜",
                price = "38元",
                portion = "适合2-3人分享",
                tasteTags = listOf("微辣", "红油香", "冰爽"),
                sellingPoints = listOf("皮黄肉嫩", "秘制红油酱汁", "花生碎芝麻提香"),
                isSignature = false
            )
            val dish4 = DishEntity(
                dishId = "dish_bingfen",
                name = "手工玫瑰红糖冰粉",
                category = "甜品饮品",
                price = "12元",
                portion = "单人份",
                tasteTags = listOf("香甜", "冰凉", "玫瑰清香"),
                sellingPoints = listOf("手工搓制手洗冰粉", "老红糖慢熬", "配料足（山楂、葡萄干、芝麻）"),
                isSignature = false
            )

            dao.insertDish(dish1)
            dao.insertDish(dish2)
            dao.insertDish(dish3)
            dao.insertDish(dish4)

            // 3. Audio Scripts for dish1 (Suancaiyu)
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_scy_intro",
                dishId = "dish_suancaiyu",
                text = "正在给大家展示的是我们店的镇店之宝——金牌老坛酸菜鱼！精选2斤左右新鲜活黑鱼，现点现杀。鱼片切得薄如蝉翼，下锅汆水10秒即捞，保证入口滑嫩、没有一点鱼刺！",
                scriptType = "INTRO_NORMAL",
                audioAssetId = null
            ))
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_scy_short",
                dishId = "dish_suancaiyu",
                text = "来看这道热腾腾的酸菜鱼，金黄的鱼汤配上特制的老坛泡椒，香气扑鼻！一口鱼片一口酸汤，酸爽过瘾，简直是下饭神器！",
                scriptType = "INTRO_SHORT",
                audioAssetId = null
            ))
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_scy_selling",
                dishId = "dish_suancaiyu",
                text = "家人们，这款金牌酸菜鱼今天在直播间里有超大福利！平时店里单点要98元，今天直播间双人套餐包含这大盘鱼加上精美小菜和饮品，才128元！赶紧戳右下角小黄车下单，过期不候哦！",
                scriptType = "SELLING",
                audioAssetId = null
            ))

            // Scripts for dish2 (Niuwaguo)
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_nw_intro",
                dishId = "dish_niuwaguo",
                text = "喜欢吃牛蛙的朋友们千万不能错过！我们的香辣跳跳蛙锅，精选健壮优质肉蛙，个个肉质饱满、大腿肉爆满。配合大明火现炒，蛙肉超级鲜嫩、极其入味，麻辣鲜香直冲天花板！",
                scriptType = "INTRO_NORMAL",
                audioAssetId = null
            ))
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_nw_short",
                dishId = "dish_niuwaguo",
                text = "看看这爆满的蛙大腿，裹满红油，香辣诱人！底下的配菜有青笋、魔芋和土豆片，煮得越久越有味！",
                scriptType = "INTRO_SHORT",
                audioAssetId = null
            ))
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_nw_selling",
                dishId = "dish_niuwaguo",
                text = "这道跳跳蛙单点128元，今天直播间有蛙蛙专享双人优惠券，折后只要88元！只有最后20张，手慢无，点击屏幕下方链接直接抢购！",
                scriptType = "SELLING",
                audioAssetId = null
            ))

            // Scripts for dish3 (Koushuiji)
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_ksj_intro",
                dishId = "dish_koushuiji",
                text = "来，咱们上个凉菜——川味口水鸡！选用三黄鸡慢火浸熟后迅速冰镇，鸡皮Q弹有嚼劲，鸡肉鲜嫩多汁。淋上我们主厨秘制的红油辣椒油，麻辣香甜，一瞬间勾起你的食欲！",
                scriptType = "INTRO_NORMAL",
                audioAssetId = null
            ))

            // General Scripts
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_gen_welcome",
                dishId = null,
                text = "欢迎各位新进直播间的朋友们！咱们川渝人家是一家地道的老字号川菜馆，目前在上海、杭州都有门店，主打活鱼现杀酸菜鱼和香辣牛蛙，味道绝对巴适！点击上方关注主播，带你吃遍川渝美味！",
                scriptType = "TRANSITION",
                audioAssetId = null
            ))
            dao.insertAudioScript(AudioScriptEntity(
                scriptId = "script_gen_promo",
                dishId = null,
                text = "家人们，凡是今天在直播间消费并关注我们的朋友，到店出示直播间关注画面，每桌均可免费赠送手工玫瑰红糖冰粉一份！冰爽解辣，千万不要错过！",
                scriptType = "PROMO",
                audioAssetId = null
            ))

            // 4. Sample FAQ / QA Items
            dao.insertQAItem(QAItemEntity(
                qaId = "qa_price",
                scope = "STORE",
                scopeId = null,
                questionPatterns = listOf("价格", "多少钱", "多少米", "套餐价", "折后", "单点"),
                intent = "PRICE",
                answerText = "大家问价格哈，我们招牌酸菜鱼平时单点98，现在直播间专属双人套餐只要128，包含酸菜鱼、凉菜和米饭，非常划算，大家戳小黄车就可以看到详细价格啦！",
                audioAssetId = null
            ))
            dao.insertQAItem(QAItemEntity(
                qaId = "qa_taste",
                scope = "STORE",
                scopeId = null,
                questionPatterns = listOf("辣不辣", "微辣", "重辣", "口味", "辣吗", "味道"),
                intent = "TASTE",
                answerText = "关于口味，我们家酸菜鱼默认是微辣微麻，特别符合大众口味。不吃辣的朋友我们也有番茄鱼和清汤鱼，味道同样鲜美。干锅跳跳蛙则偏向中辣，喜欢吃辣的朋友一定会爱上！",
                audioAssetId = null
            ))
            dao.insertQAItem(QAItemEntity(
                qaId = "qa_location",
                scope = "STORE",
                scopeId = null,
                questionPatterns = listOf("地址", "在哪", "位置", "怎么走", "店面", "导航"),
                intent = "LOCATION",
                answerText = "我们店的地址在上海市杨浦区翔殷路1099号合生汇商场的4楼。坐地铁10号线到五角场站，从5号口出来直接上商场4楼，靠近西侧观光电梯这边就是啦，欢迎到店品尝！",
                audioAssetId = null
            ))
            dao.insertQAItem(QAItemEntity(
                qaId = "qa_portion",
                scope = "STORE",
                scopeId = null,
                questionPatterns = listOf("几个人", "分量", "够吃", "大不大", "多少克"),
                intent = "PORTION",
                answerText = "咱们招牌鱼分量非常足，一盆大概有两到三人的量。如果是两个人吃，点一个招牌酸菜鱼套餐绝对够吃！如果是三四个人，建议加个牛蛙干锅或者两个冷盘哦！",
                audioAssetId = null
            ))
            dao.insertQAItem(QAItemEntity(
                qaId = "qa_hours",
                scope = "STORE",
                scopeId = null,
                questionPatterns = listOf("营业时间", "几点", "几点开门", "几点打烊", "关门", "中午"),
                intent = "HOURS",
                answerText = "我们的营业时间是上午11点到晚上22点。午市厨房14点半休息，晚市建议在21点前下单，欢迎大家挑选合适的时间过来就餐哈！",
                audioAssetId = null
            ))

            // 5. Sample Activities
            dao.insertActivityItem(ActivityItemEntity(
                activityId = "act_discount",
                activityName = "双人招牌套餐特惠",
                description = "招牌老坛酸菜鱼双人套餐，包含招牌酸菜鱼、口水鸡半份、米饭2碗、精美冰粉2份，原价188元，直播抢购价128元！",
                claimMethod = "在直播间右下角小黄车购买团购券，到店核销使用即可",
                priority = 2
            ))
            dao.insertActivityItem(ActivityItemEntity(
                activityId = "act_free_dessert",
                activityName = "关注直播间送冰粉",
                description = "直播间点亮粉丝灯牌，或分享直播间给好友，到店堂食出示截图，免费获得手工玫瑰红糖冰粉1份",
                claimMethod = "到店点单前向店员出示关注及灯牌截图",
                priority = 1
            ))
        }
    }
}
