package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        StoreProfileEntity::class,
        DishEntity::class,
        AudioScriptEntity::class,
        AudioAssetEntity::class,
        QAItemEntity::class,
        ActivityItemEntity::class,
        PlayLogEntity::class,
        CommentLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "auto_live_assistant_db"
                )
                .fallbackToDestructiveMigration() // Simple for prototype/MVP
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
