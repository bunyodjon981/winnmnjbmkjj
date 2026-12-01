package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CategoryStat(
    val category: String,
    val count: Int
)

@Dao
interface AdBlockDao {
    @Query("SELECT * FROM blocked_events ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentEvents(): Flow<List<BlockedEventEntity>>

    @Query("SELECT COUNT(*) FROM blocked_events")
    fun observeTotalBlockedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM blocked_events WHERE timestamp >= :sinceMs")
    fun observeBlockedCountSince(sinceMs: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(estimatedSavedBytes), 0) FROM blocked_events")
    fun observeTotalSavedBytes(): Flow<Long>

    @Query("SELECT category, COUNT(*) as count FROM blocked_events GROUP BY category ORDER BY count DESC")
    fun observeCategoryStats(): Flow<List<CategoryStat>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedEvent(event: BlockedEventEntity)

    @Query("DELETE FROM blocked_events")
    suspend fun clearBlockedEvents()

    @Query("SELECT * FROM filter_rules ORDER BY createdAt DESC")
    fun observeAllRules(): Flow<List<FilterRuleEntity>>

    @Query("SELECT * FROM filter_rules")
    suspend fun getAllRulesOnce(): List<FilterRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: FilterRuleEntity)

    @Query("DELETE FROM filter_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM filter_rules WHERE domain = :domain")
    suspend fun deleteRuleByDomain(domain: String)
}
