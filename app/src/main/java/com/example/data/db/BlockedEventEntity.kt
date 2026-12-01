package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_events")
data class BlockedEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val domain: String,
    val category: String,
    val queryType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val estimatedSavedBytes: Long = 48_500L
)
