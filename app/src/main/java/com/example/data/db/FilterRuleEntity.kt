package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "filter_rules",
    indices = [Index(value = ["domain"], unique = true)]
)
data class FilterRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val domain: String,
    val isAllowlist: Boolean,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
