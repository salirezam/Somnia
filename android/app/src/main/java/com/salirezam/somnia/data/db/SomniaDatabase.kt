package com.salirezam.somnia.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StoryEntity::class,
        StorySceneEntity::class,
        StoryVoiceTrackEntity::class,
        VoiceProfileEntity::class,
        VoiceMoodSampleEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SomniaDatabase : RoomDatabase() {
    abstract fun storyDao(): StoryDao
    abstract fun voiceDao(): VoiceDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var instance: SomniaDatabase? = null

        fun getInstance(context: Context): SomniaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SomniaDatabase::class.java,
                    "somnia.db"
                ).build().also { instance = it }
            }
    }
}
