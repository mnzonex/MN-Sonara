package com.mnzonex.sonara.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [LocalTrackEntity::class], version = 1, exportSchema = true)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun localTrackDao(): LocalTrackDao

    companion object {
        @Volatile private var instance: SonaraDatabase? = null

        fun getInstance(context: Context): SonaraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonaraDatabase::class.java,
                    "sonara.db"
                ).build().also { instance = it }
            }
        }
    }
}
