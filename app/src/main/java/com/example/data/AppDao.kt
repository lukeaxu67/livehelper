package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // --- Store Profile ---
    @Query("SELECT * FROM store_profile LIMIT 1")
    fun getStoreProfileFlow(): Flow<StoreProfileEntity?>

    @Query("SELECT * FROM store_profile LIMIT 1")
    suspend fun getStoreProfile(): StoreProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoreProfile(profile: StoreProfileEntity)

    // --- Dishes ---
    @Query("SELECT * FROM dishes ORDER BY isSignature DESC, name ASC")
    fun getAllDishesFlow(): Flow<List<DishEntity>>

    @Query("SELECT * FROM dishes WHERE isAvailable = 1 ORDER BY isSignature DESC, name ASC")
    fun getAvailableDishesFlow(): Flow<List<DishEntity>>

    @Query("SELECT * FROM dishes WHERE dishId = :dishId")
    suspend fun getDishById(dishId: String): DishEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDish(dish: DishEntity)

    @Delete
    suspend fun deleteDish(dish: DishEntity)

    @Query("DELETE FROM dishes WHERE dishId = :dishId")
    suspend fun deleteDishById(dishId: String)

    // --- Audio Scripts ---
    @Query("SELECT * FROM audio_scripts ORDER BY scriptType ASC")
    fun getAllAudioScriptsFlow(): Flow<List<AudioScriptEntity>>

    @Query("SELECT * FROM audio_scripts WHERE dishId = :dishId AND enabled = 1")
    fun getScriptsForDishFlow(dishId: String): Flow<List<AudioScriptEntity>>

    @Query("SELECT * FROM audio_scripts WHERE dishId = :dishId AND enabled = 1")
    suspend fun getScriptsForDish(dishId: String): List<AudioScriptEntity>

    @Query("SELECT * FROM audio_scripts WHERE dishId IS NULL AND enabled = 1")
    suspend fun getGeneralScripts(): List<AudioScriptEntity>

    @Query("SELECT * FROM audio_scripts WHERE scriptId = :scriptId")
    suspend fun getScriptById(scriptId: String): AudioScriptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioScript(script: AudioScriptEntity)

    @Delete
    suspend fun deleteAudioScript(script: AudioScriptEntity)

    @Query("DELETE FROM audio_scripts WHERE scriptId = :scriptId")
    suspend fun deleteAudioScriptById(scriptId: String)

    // --- Audio Assets ---
    @Query("SELECT * FROM audio_assets WHERE audioAssetId = :audioAssetId")
    suspend fun getAudioAsset(audioAssetId: String): AudioAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioAsset(asset: AudioAssetEntity)

    @Delete
    suspend fun deleteAudioAsset(asset: AudioAssetEntity)

    // --- QA Items (FAQ) ---
    @Query("SELECT * FROM qa_items ORDER BY intent ASC")
    fun getAllQAItemsFlow(): Flow<List<QAItemEntity>>

    @Query("SELECT * FROM qa_items WHERE enabled = 1")
    suspend fun getEnabledQAItems(): List<QAItemEntity>

    @Query("SELECT * FROM qa_items WHERE scope = :scope AND enabled = 1")
    fun getQAItemsForScopeFlow(scope: String): Flow<List<QAItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQAItem(qaItem: QAItemEntity)

    @Delete
    suspend fun deleteQAItem(qaItem: QAItemEntity)

    @Query("DELETE FROM qa_items WHERE qaId = :qaId")
    suspend fun deleteQAItemById(qaId: String)

    // --- Activity Items ---
    @Query("SELECT * FROM activity_items ORDER BY priority DESC")
    fun getAllActivityItemsFlow(): Flow<List<ActivityItemEntity>>

    @Query("SELECT * FROM activity_items WHERE enabled = 1 ORDER BY priority DESC")
    suspend fun getEnabledActivityItems(): List<ActivityItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityItem(activity: ActivityItemEntity)

    @Delete
    suspend fun deleteActivityItem(activity: ActivityItemEntity)

    @Query("DELETE FROM activity_items WHERE activityId = :activityId")
    suspend fun deleteActivityItemById(activityId: String)

    // --- Play Logs ---
    @Query("SELECT * FROM play_logs WHERE sessionId = :sessionId ORDER BY startTime DESC")
    fun getPlayLogsForSessionFlow(sessionId: String): Flow<List<PlayLogEntity>>

    @Query("SELECT * FROM play_logs ORDER BY startTime DESC")
    fun getAllPlayLogsFlow(): Flow<List<PlayLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayLog(log: PlayLogEntity)

    @Query("DELETE FROM play_logs")
    suspend fun clearPlayLogs()

    // --- Comment Logs ---
    @Query("SELECT * FROM comment_logs WHERE sessionId = :sessionId ORDER BY createdAt DESC")
    fun getCommentLogsForSessionFlow(sessionId: String): Flow<List<CommentLogEntity>>

    @Query("SELECT * FROM comment_logs ORDER BY createdAt DESC")
    fun getAllCommentLogsFlow(): Flow<List<CommentLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommentLog(log: CommentLogEntity)

    @Query("DELETE FROM comment_logs")
    suspend fun clearCommentLogs()
}
