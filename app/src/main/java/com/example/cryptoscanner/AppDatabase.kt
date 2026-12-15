package com.example.cryptoscanner

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chart_rows")
data class ChartRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val timeframe: String,
    val isDefault: Boolean = false,
    val isChosen: Boolean = false,
    val firstCheckDate: String = "", val firstCheckTime: String = "",
    val nextCheckDate: String = "", val nextCheckTime: String = "",
    val alarmTime: String = "", val alarmPrice: String = "",
    val alarmRsi: String = "", val alarmStoch: String = "",
    val alarmMacd: String = "", val alarmMom: String = "",
    val regularCheckNum: String = "", 
    val timesDate: String = "", val timesTime: String = "",
    val numbers: String = "",
    val periods: String = "",
    val hasTriggeredAlarm: Boolean = false 
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val timeframe: String,
    val alarmName: String,
    val timestamp: Long = System.currentTimeMillis()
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

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<NotificationEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)
}

@Database(entities = [ChartRowEntity::class, NotificationEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chartRowDao(): ChartRowDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext, 
                    AppDatabase::class.java, 
                    "trade_app_database"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
