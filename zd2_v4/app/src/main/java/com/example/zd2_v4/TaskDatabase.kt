package com.example.zd2_v4

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey val id: String,
    val title: String,
    val note: String = "",
    val created: Long = System.currentTimeMillis()
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY created DESC, id DESC")
    fun all(): List<Task>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun add(task: Task): Long

    @Query("DELETE FROM tasks WHERE id = :id")
    fun remove(id: String)
}

@Database(entities = [Task::class], version = 1, exportSchema = false)
abstract class TaskDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
}
