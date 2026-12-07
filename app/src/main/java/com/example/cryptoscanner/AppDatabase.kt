package com.example.cryptoscanner

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chart_rows")
data class ChartRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val timeframe: String, // "5m", "15m", "1h", "4h", "1d"
    val isDefault: Boolean = false,
    val isChosen: Boolean = false,
    val firstCheckDate: String = "", val firstCheckTime: String = "",
    val nextCheckDate: String = "", val nextCheckTime: String = "",
    val alarmTime: String = "", val alarmPrice: String = "",
    val alarmRsi: String = "", val alarmStoch: String = "",
    val alarmMacd: String = "", val alarmMom: String = "",
    val overChecksNum: Int = 0, val overChecksTimes: String = "",
    val newsHeadline: String = "", val redNewsTime: String = ""
)

@Dao
interface ChartRowDao {
    @Query("SELECT * FROM chart_rows ORDER BY symbol ASC, id ASC")
    fun getAll(): Flow<List<ChartRowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: ChartRowEntity)

    @Update
    suspend fun update(row: ChartRowEntity)

    @Query("DELETE FROM chart_rows WHERE symbol = :symbol")
    suspend fun deleteBySymbol(symbol: String)

    @Query("SELECT COUNT(*) FROM chart_rows")
    suspend fun getCount(): Int
}

@Database(entities = [ChartRowEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chartRowDao(): ChartRowDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE chart_rows ADD COLUMN newsHeadline TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE chart_rows ADD COLUMN redNewsTime TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "trade_app_database"
                ).addMigrations(MIGRATION_1_2).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
