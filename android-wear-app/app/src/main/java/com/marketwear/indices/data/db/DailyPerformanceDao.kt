package com.marketwear.indices.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyPerformanceDao {

    @Query("SELECT * FROM daily_performance ORDER BY dateIso ASC")
    fun getAllFlow(): Flow<List<DailyPerformanceEntity>>

    @Query("SELECT * FROM daily_performance ORDER BY dateIso ASC")
    suspend fun getAll(): List<DailyPerformanceEntity>

    @Query("SELECT * FROM daily_performance WHERE dateIso >= :startDateIso ORDER BY dateIso ASC")
    suspend fun getFromDate(startDateIso: String): List<DailyPerformanceEntity>

    @Query("SELECT COUNT(*) FROM daily_performance")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyPerformanceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entries: List<DailyPerformanceEntity>)
}
