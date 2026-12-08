package me.kavishdevar.librepods.database

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import me.kavishdevar.librepods.database.app.AppSettingsDao
import me.kavishdevar.librepods.database.app.AppSettingsEntity
import me.kavishdevar.librepods.database.app.AppStateDao
import me.kavishdevar.librepods.database.app.AppStateEntity
import me.kavishdevar.librepods.database.apple.AppleDao
import me.kavishdevar.librepods.database.apple.AppleEntity

@ColumnTypeConverters(Converters::class)
@Database(
    entities = [
        AppleEntity::class,
        AppSettingsEntity::class,
        AppStateEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LibrePodsDatabase: RoomDatabase() {
    abstract fun appleDao(): AppleDao

    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun appStateDao(): AppStateDao
}
