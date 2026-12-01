package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Локальная база данных Room приложения «Сечение ПУЭ».
 * Хранит историю расчётов (CalculationResult) и встроенный справочник ПУЭ (токи, Kt, Kn).
 */
@Database(
    entities = [
        CalculationResult::class,
        PueAmpacityEntity::class,
        PueTempFactorEntity::class,
        PueBundleFactorEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun calculationDao(): CalculationDao
    abstract fun pueReferenceDao(): PueReferenceDao

    companion object {
        private const val DB_NAME = "sechenie_pue.db"

        @Volatile
        private var instance: AppDatabase? = null

        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase {
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch {
                                instance?.let { database ->
                                    seedPueTablesIfEmpty(database.pueReferenceDao())
                                }
                            }
                        }
                    }
                )
                .build()
        }

        internal suspend fun seedPueTablesIfEmpty(pueDao: PueReferenceDao) {
            if (pueDao.getAmpacityCount() == 0) {
                pueDao.insertAmpacityAll(PueDatabaseSeeder.buildAmpacitySeed())
            }
            if (pueDao.getTempFactorCount() == 0) {
                pueDao.insertTempFactorsAll(PueDatabaseSeeder.buildTempFactorsSeed())
            }
            if (pueDao.getBundleFactorCount() == 0) {
                pueDao.insertBundleFactorsAll(PueDatabaseSeeder.buildBundleFactorsSeed())
            }
        }
    }
}
