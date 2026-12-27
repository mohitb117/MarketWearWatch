package com.marketwear.indices.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.marketwear.shared.model.DailyPerformanceEntry

/**
 * Room table storing one aggregated daily portfolio performance row per ISO-8601 date (`YYYY-MM-DD`).
 * Added via non-destructive migration (`MIGRATION_2_3`) so existing `index_quotes` rows are preserved.
 */
@Entity(tableName = "daily_performance")
data class DailyPerformanceEntity(
    @PrimaryKey
    val dateIso: String,
    val normalizedPercentChange: Double,
    val rawPercentChange: Double,
    val normalizedScore: Double,
    val rawScore: Double,
    val lastUpdatedMillis: Long
) {
    fun toDomainModel(): DailyPerformanceEntry = DailyPerformanceEntry(
        dateIso = dateIso,
        normalizedPercentChange = normalizedPercentChange,
        rawPercentChange = rawPercentChange,
        normalizedScore = normalizedScore,
        rawScore = rawScore,
        lastUpdatedMillis = lastUpdatedMillis
    )

    companion object {
        fun fromDomainModel(entry: DailyPerformanceEntry): DailyPerformanceEntity =
            DailyPerformanceEntity(
                dateIso = entry.dateIso,
                normalizedPercentChange = entry.normalizedPercentChange,
                rawPercentChange = entry.rawPercentChange,
                normalizedScore = entry.normalizedScore,
                rawScore = entry.rawScore,
                lastUpdatedMillis = entry.lastUpdatedMillis
            )
    }
}
