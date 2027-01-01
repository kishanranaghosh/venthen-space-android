package dev.venthen.space.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VenthenDatabase : RoomDatabase() {
    abstract fun fileDao(): FileDao
}
