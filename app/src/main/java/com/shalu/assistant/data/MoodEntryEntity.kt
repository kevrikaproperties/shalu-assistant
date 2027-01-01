package com.shalu.assistant.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mood_entries")
data class MoodEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mood: String,
    val response: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
