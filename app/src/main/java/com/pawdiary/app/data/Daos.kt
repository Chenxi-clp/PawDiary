package com.pawdiary.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

@Dao
interface DogDao {
    @Query("SELECT * FROM dogs ORDER BY id LIMIT 1")
    fun observeFirst(): Flow<Dog?>

    @Insert
    suspend fun insert(dog: Dog): Long

    @Update
    suspend fun update(dog: Dog)
}

@Dao
interface HealthDao {
    @Query("SELECT * FROM health_records WHERE dogId = :dogId ORDER BY date DESC, id DESC")
    fun observe(dogId: Long): Flow<List<HealthRecord>>

    @Query("SELECT * FROM health_records WHERE dogId = :dogId")
    suspend fun all(dogId: Long): List<HealthRecord>

    @Insert
    suspend fun insert(record: HealthRecord): Long

    @Update
    suspend fun update(record: HealthRecord)

    @Delete
    suspend fun delete(record: HealthRecord)
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights WHERE dogId = :dogId ORDER BY date ASC, id ASC")
    fun observe(dogId: Long): Flow<List<WeightRecord>>

    @Query("SELECT * FROM weights WHERE dogId = :dogId ORDER BY date DESC, id DESC LIMIT 1")
    fun observeLatest(dogId: Long): Flow<WeightRecord?>

    @Upsert
    suspend fun upsert(record: WeightRecord)

    @Delete
    suspend fun delete(record: WeightRecord)
}

@Dao
interface DailyDao {
    @Query("SELECT * FROM daily_logs WHERE dogId = :dogId ORDER BY time DESC, id DESC")
    fun observe(dogId: Long): Flow<List<DailyLog>>

    @Query("SELECT * FROM daily_logs WHERE dogId = :dogId AND time >= :from AND time < :to ORDER BY time ASC, id ASC")
    fun observeBetween(dogId: Long, from: LocalDateTime, to: LocalDateTime): Flow<List<DailyLog>>

    @Upsert
    suspend fun upsert(log: DailyLog)

    @Delete
    suspend fun delete(log: DailyLog)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM daily_goals WHERE dogId = :dogId")
    fun observe(dogId: Long): Flow<List<DailyGoal>>

    @Upsert
    suspend fun upsert(goal: DailyGoal)

    @Delete
    suspend fun delete(goal: DailyGoal)
}

@Dao
interface MilestoneDao {
    @Query("SELECT * FROM milestones WHERE dogId = :dogId ORDER BY date ASC, id ASC")
    fun observe(dogId: Long): Flow<List<Milestone>>

    @Upsert
    suspend fun upsert(milestone: Milestone)

    @Delete
    suspend fun delete(milestone: Milestone)
}

@Dao
interface BodySizeDao {
    @Query("SELECT * FROM body_sizes WHERE dogId = :dogId ORDER BY date ASC, id ASC")
    fun observe(dogId: Long): Flow<List<BodySize>>

    @Upsert
    suspend fun upsert(size: BodySize)

    @Delete
    suspend fun delete(size: BodySize)
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM album_items WHERE dogId = :dogId ORDER BY takenAt DESC, id DESC")
    fun observe(dogId: Long): Flow<List<AlbumItem>>

    @Query("SELECT COUNT(*) FROM album_items WHERE dogId = :dogId")
    fun observeCount(dogId: Long): Flow<Int>

    @Query("SELECT * FROM album_items")
    suspend fun all(): List<AlbumItem>

    @Insert
    suspend fun insert(item: AlbumItem)

    @Delete
    suspend fun delete(items: List<AlbumItem>)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE dogId = :dogId ORDER BY date DESC, id DESC")
    fun observeAll(dogId: Long): Flow<List<Expense>>

    /** 删分类时，把这个分类下的花费挪到别的分类 */
    @Query("UPDATE expenses SET category = :to WHERE category = :from")
    suspend fun moveCategory(from: String, to: String)

    @Query("SELECT * FROM expenses WHERE dogId = :dogId AND date >= :from AND date < :to ORDER BY date DESC, id DESC")
    fun observeBetween(dogId: Long, from: LocalDate, to: LocalDate): Flow<List<Expense>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE dogId = :dogId AND date >= :from AND date < :to")
    fun observeSum(dogId: Long, from: LocalDate, to: LocalDate): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE dogId = :dogId")
    fun observeTotal(dogId: Long): Flow<Double>

    @Insert
    suspend fun insert(expense: Expense)

    @Upsert
    suspend fun upsert(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM expense_categories ORDER BY sortOrder ASC")
    fun observe(): Flow<List<ExpenseCategory>>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM expense_categories")
    suspend fun maxSortOrder(): Int

    @Upsert
    suspend fun upsert(category: ExpenseCategory)

    @Delete
    suspend fun delete(category: ExpenseCategory)
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE name = :name")
    fun observe(name: String): Flow<String?>

    @Upsert
    suspend fun upsert(setting: Setting)

    @Query("DELETE FROM settings WHERE name = :name")
    suspend fun delete(name: String)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods ORDER BY name ASC")
    fun observe(): Flow<List<Food>>

    @Upsert
    suspend fun upsert(food: Food)

    @Delete
    suspend fun delete(food: Food)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE dogId = :dogId ORDER BY done ASC, dueDate ASC, id ASC")
    fun observe(dogId: Long): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE dogId = :dogId AND done = 0 ORDER BY dueDate ASC, id ASC")
    fun observePending(dogId: Long): Flow<List<Reminder>>

    /** 给每日通知用：所有到期（或即将到期）还没完成的提醒 */
    @Query("SELECT * FROM reminders WHERE done = 0 AND dueDate <= :date ORDER BY dueDate ASC, id ASC")
    suspend fun pendingDueBy(date: LocalDate): List<Reminder>

    @Query("SELECT * FROM reminders WHERE healthRecordId = :healthRecordId LIMIT 1")
    suspend fun findByHealthRecord(healthRecordId: Long): Reminder?

    @Query("SELECT * FROM reminders WHERE dogId = :dogId AND title = :title AND dueDate = :dueDate AND done = 0 LIMIT 1")
    suspend fun findGenerated(dogId: Long, title: String, dueDate: LocalDate): Reminder?

    @Insert
    suspend fun insert(reminder: Reminder)

    @Update
    suspend fun update(reminder: Reminder)

    @Upsert
    suspend fun upsert(reminder: Reminder)

    @Delete
    suspend fun delete(reminder: Reminder)
}
