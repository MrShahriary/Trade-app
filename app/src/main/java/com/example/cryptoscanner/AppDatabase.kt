package com.example.cryptoscanner

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "symbols")
data class SymbolEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    
    // Default Charts (5 TFs)
    val d5m: Boolean = false, val d15m: Boolean = false, val d1h: Boolean = false, val d4h: Boolean = false, val d1d: Boolean = false,
    // Chosen Charts (5 TFs)
    val c5m: Boolean = false, val c15m: Boolean = false, val c1h: Boolean = false, val c4h: Boolean = false, val c1d: Boolean = false,
    
    // Times
    val firstCheckDate: String = "", val firstCheckTime: String = "",
    val nextCheckDate: String = "", val nextCheckTime: String = "",
    
    // Alarms
    val alarmTime: String = "",
    val alarmPrice: String = "",
    val alarmRsi: String = "", val alarmRsiAfterClose: Boolean = true,
    val alarmStoch: String = "", val alarmStochAfterClose: Boolean = true,
    val alarmMacd: String = "", val alarmMacdAfterClose: Boolean = true,
    val alarmMom: String = "", val alarmMomAfterClose: Boolean = true,
    
    // Journal
    val overChecksCount: Int = 0,
    val overChecksTimes: String = ""
)

@Dao
interface SymbolDao {
    @Query("SELECT * FROM symbols ORDER BY id ASC")
    fun getAll(): Flow<List<SymbolEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(symbol: SymbolEntity)

    @Update
    suspend fun update(symbol: SymbolEntity)

    @Delete
    suspend fun delete(symbol: SymbolEntity)
}

@Database(entities = [SymbolEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun symbolDao(): SymbolDao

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
