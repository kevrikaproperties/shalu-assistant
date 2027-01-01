package com.shalu.assistant.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodDao {
    @Query("SELECT * FROM mood_entries ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<MoodEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MoodEntryEntity): Long

    @Query("SELECT * FROM mood_entries ORDER BY createdAtMillis DESC")
    suspend fun getAll(): List<MoodEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<MoodEntryEntity>)

    @Query("INSERT INTO mood_entries (id, mood, response, createdAtMillis) VALUES (:id, :mood, :response, :createdAtMillis) ON CONFLICT(id) DO UPDATE SET mood = excluded.mood, response = excluded.response, createdAtMillis = excluded.createdAtMillis WHERE excluded.createdAtMillis > mood_entries.createdAtMillis")
    suspend fun mergeRemote(id: Long, mood: String, response: String, createdAtMillis: Long)
}
