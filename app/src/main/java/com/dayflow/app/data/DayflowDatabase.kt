package com.dayflow.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val completedToday: Boolean = false
)

@Dao
interface DayflowDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>
    @Insert suspend fun addTask(task: TaskEntity)
    @Query("UPDATE tasks SET isDone = :done WHERE id = :id")
    suspend fun setTaskDone(id: Long, done: Boolean)
    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)
    @Query("SELECT * FROM habits ORDER BY id DESC")
    fun observeHabits(): Flow<List<HabitEntity>>
    @Insert suspend fun addHabit(habit: HabitEntity)
    @Query("UPDATE habits SET completedToday = :done WHERE id = :id")
    suspend fun setHabitDone(id: Long, done: Boolean)
    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabit(id: Long)
}

@Database(entities = [TaskEntity::class, HabitEntity::class], version = 1, exportSchema = false)
abstract class DayflowDatabase : RoomDatabase() {
    abstract fun dayflowDao(): DayflowDao
    companion object {
        @Volatile private var INSTANCE: DayflowDatabase? = null
        fun get(context: Context): DayflowDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DayflowDatabase::class.java,
                    "dayflow-local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
