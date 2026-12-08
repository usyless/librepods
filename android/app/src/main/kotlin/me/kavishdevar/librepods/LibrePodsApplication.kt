package me.kavishdevar.librepods

import android.app.Application
import androidx.room3.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import me.kavishdevar.librepods.database.LibrePodsDatabase
import me.kavishdevar.librepods.repository.AppDataRepository
import me.kavishdevar.librepods.repository.AppleRepository

class LibrePodsApplication : Application() {
    lateinit var database: LibrePodsDatabase
        private set

    val appleRepository by lazy { AppleRepository(database.appleDao()) }
    val appDataRepository by lazy { AppDataRepository(database.appSettingsDao(), database.appStateDao()) }

    val deviceManager by lazy {
        DeviceManager(
            context = applicationContext,
            appleRepository = appleRepository,
            appDataRepository = appDataRepository,
        )
    }

    override fun onCreate() {
        super.onCreate()

        System.loadLibrary("hiddenapi")

        database = Room.databaseBuilder(
            applicationContext,
            LibrePodsDatabase::class.java,
            "librepods.db"
        ).fallbackToDestructiveMigration(true).build()

        runBlocking(Dispatchers.IO) {
            appDataRepository.awaitInitialized()
        }
    }
}
