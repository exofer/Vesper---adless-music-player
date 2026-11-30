package com.vesper.player.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [TrackEntity::class, FolderEntity::class, PlaylistEntity::class],
    version = 2,
    exportSchema = false
)
abstract class VesperDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun folderDao(): FolderDao
    abstract fun playlistDao(): PlaylistDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideVesperDatabase(
        @ApplicationContext context: Context
    ): VesperDatabase = Room.databaseBuilder(
        context,
        VesperDatabase::class.java,
        "vesper.db"
    ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideTrackDao(db: VesperDatabase): TrackDao = db.trackDao()

    @Provides
    fun provideFolderDao(db: VesperDatabase): FolderDao = db.folderDao()

    @Provides
    fun providePlaylistDao(db: VesperDatabase): PlaylistDao = db.playlistDao()
}
