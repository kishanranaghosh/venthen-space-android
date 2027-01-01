package dev.venthen.space.di

import android.content.ContentResolver
import android.content.Context
import androidx.room.Room
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.CachePolicy
import dev.venthen.space.data.local.FileDao
import dev.venthen.space.data.local.VenthenDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideVenthenDatabase(@ApplicationContext context: Context): VenthenDatabase {
        return Room.databaseBuilder(
            context,
            VenthenDatabase::class.java,
            "venthen_metadata.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }

    @Provides
    fun provideFileDao(database: VenthenDatabase): FileDao = database.fileDao()

    @Provides
    fun provideContentResolver(@ApplicationContext context: Context): ContentResolver =
        context.contentResolver

    @Provides
    @Singleton
    fun provideMemoryOnlyImageLoader(@ApplicationContext context: Context): ImageLoader {
        // Strictly disable disk cache so no image previews or thumbnails are stored on device.
        return ImageLoader.Builder(context)
            .diskCachePolicy(CachePolicy.DISABLED)
            .diskCache(null as DiskCache?)
            .build()
    }
}
