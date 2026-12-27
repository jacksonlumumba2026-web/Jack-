package com.jack.agent.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val goal: String,
    val status: String,
    val currentStep: Int,
    val maxSteps: Int,
    val summary: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "step_logs")
data class StepLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: String,
    val stepIndex: Int,
    val action: String,
    val detail: String,
    val succeeded: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val content: String,
    val category: String = "preference",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY updatedAtMs DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, currentStep = :step, summary = :summary, updatedAtMs = :now WHERE id = :id")
    suspend fun updateTaskStatus(
        id: String,
        status: String,
        step: Int,
        summary: String,
        now: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM step_logs WHERE taskId = :taskId ORDER BY stepIndex ASC, id ASC")
    fun observeStepLogs(taskId: String): Flow<List<StepLogEntity>>

    @Insert
    suspend fun insertStepLog(log: StepLogEntity)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAtMs DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT label || ': ' || content FROM memories ORDER BY updatedAtMs DESC LIMIT :limit")
    suspend fun getRecentHints(limit: Int): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)
}

@Database(
    entities = [TaskEntity::class, StepLogEntity::class, MemoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class JackDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var INSTANCE: JackDatabase? = null

        fun getInstance(context: Context): JackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JackDatabase::class.java,
                    "jack_agent.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
