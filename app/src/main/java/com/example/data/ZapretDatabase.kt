package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.model.DesyncMethod
import com.example.model.FilterRuleEntity
import com.example.model.ListCategory
import com.example.model.StrategyEntity
import kotlinx.coroutines.flow.Flow

class ZapretConverters {
  @TypeConverter
  fun fromDesyncMethod(value: DesyncMethod): String = value.name

  @TypeConverter
  fun toDesyncMethod(value: String): DesyncMethod =
    DesyncMethod.entries.firstOrNull { it.name == value } ?: DesyncMethod.FAKE_TLS_SPLIT

  @TypeConverter
  fun fromListCategory(value: ListCategory): String = value.name

  @TypeConverter
  fun toListCategory(value: String): ListCategory =
    ListCategory.entries.firstOrNull { it.name == value } ?: ListCategory.GENERAL
}

@Dao
interface StrategyDao {
  @Query("SELECT * FROM strategies ORDER BY sortOrder ASC, name ASC")
  fun observeAll(): Flow<List<StrategyEntity>>

  @Query("SELECT * FROM strategies ORDER BY sortOrder ASC, name ASC")
  suspend fun getAll(): List<StrategyEntity>

  @Query("SELECT * FROM strategies WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): StrategyEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(strategy: StrategyEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(strategies: List<StrategyEntity>)

  @Query("DELETE FROM strategies WHERE id = :id AND isCustom = 1")
  suspend fun deleteCustom(id: String)

  @Query("SELECT COUNT(*) FROM strategies")
  suspend fun count(): Int
}

@Dao
interface FilterRuleDao {
  @Query("SELECT * FROM filter_rules ORDER BY category ASC, id DESC")
  fun observeAll(): Flow<List<FilterRuleEntity>>

  @Query("SELECT * FROM filter_rules WHERE enabled = 1")
  suspend fun getAllEnabled(): List<FilterRuleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(rule: FilterRuleEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(rules: List<FilterRuleEntity>)

  @Query("UPDATE filter_rules SET enabled = :enabled WHERE id = :id")
  suspend fun setEnabled(id: Long, enabled: Boolean)

  @Query("DELETE FROM filter_rules WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM filter_rules")
  suspend fun clearAll()

  @Query("SELECT COUNT(*) FROM filter_rules")
  suspend fun count(): Int
}

@Database(
  entities = [StrategyEntity::class, FilterRuleEntity::class],
  version = 1,
  exportSchema = false,
)
@TypeConverters(ZapretConverters::class)
abstract class ZapretDatabase : RoomDatabase() {
  abstract fun strategyDao(): StrategyDao
  abstract fun filterRuleDao(): FilterRuleDao

  companion object {
    @Volatile private var INSTANCE: ZapretDatabase? = null

    fun getInstance(context: Context): ZapretDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                ZapretDatabase::class.java,
                "zapret_db",
              )
              .fallbackToDestructiveMigration(true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
