package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CartItemEntity::class,
        FavoriteEntity::class,
        OrderEntity::class,
        UserProfileEntity::class,
        AppConfigEntity::class,
        LocalProductEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AgroDatabase : RoomDatabase() {
    abstract fun agroDao(): AgroDao

    companion object {
        @Volatile
        private var INSTANCE: AgroDatabase? = null

        fun getInstance(context: Context): AgroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgroDatabase::class.java,
                    "agrovetbozor_db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
