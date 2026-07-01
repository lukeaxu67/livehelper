package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "store_profile")
data class StoreProfileEntity(
    @PrimaryKey val storeId: String = "default_store",
    val storeName: String,
    val address: String?,
    val navigationText: String?,
    val businessHours: String?,
    val reservationInfo: String?,
    val parkingInfo: String?,
    val phone: String?,
    val discountInfo: String?,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dishes")
data class DishEntity(
    @PrimaryKey val dishId: String,
    val name: String,
    val category: String,
    val price: String?,
    val portion: String?,
    val tasteTags: List<String>,
    val sellingPoints: List<String>,
    val isSignature: Boolean = false,
    val isAvailable: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_scripts")
data class AudioScriptEntity(
    @PrimaryKey val scriptId: String,
    val dishId: String?, // Null if general store/promotion script
    val text: String,
    val scriptType: String, // "INTRO_NORMAL", "INTRO_SHORT", "SELLING", "PROMO", "STORE_INFO", "TRANSITION", "IDLE_FILLER"
    val audioAssetId: String? = null, // Null if TTS-only or not yet recorded
    val durationMs: Long = 0,
    val minIntervalSec: Int = 60,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_assets")
data class AudioAssetEntity(
    @PrimaryKey val audioAssetId: String,
    val localPath: String, // path to the recorded/generated file
    val text: String?,
    val durationMs: Long,
    val generatedBy: String, // "RECORD", "SYSTEM_TTS", "GEMINI_TTS"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "qa_items")
data class QAItemEntity(
    @PrimaryKey val qaId: String,
    val scope: String, // "STORE" or "DISH"
    val scopeId: String?, // dishId if scope is "DISH"
    val questionPatterns: List<String>, // list of keywords/regex patterns
    val intent: String, // "PRICE", "TASTE", "PORTION", "LOCATION", "HOURS", "PROMOTION", "TAKEOUT", "RECOMMEND"
    val answerText: String,
    val audioAssetId: String?,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_items")
data class ActivityItemEntity(
    @PrimaryKey val activityId: String,
    val activityName: String,
    val description: String,
    val claimMethod: String?,
    val priority: Int = 1,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_logs")
data class PlayLogEntity(
    @PrimaryKey val logId: String,
    val sessionId: String,
    val taskType: String,
    val title: String,
    val text: String,
    val dishId: String?,
    val startTime: Long,
    val endTime: Long? = null,
    val completed: Boolean = true,
    val interrupted: Boolean = false,
    val interruptReason: String? = null
)

@Entity(tableName = "comment_logs")
data class CommentLogEntity(
    @PrimaryKey val commentId: String,
    val sessionId: String,
    val platform: String,
    val userName: String?,
    val text: String,
    val intent: String?,
    val replied: Boolean = false,
    val replyText: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
