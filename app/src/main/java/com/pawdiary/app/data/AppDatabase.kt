package com.pawdiary.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.withTransaction
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

const val DB_NAME = "pawdiary.db"

// 改了表结构就要加 1，并写对应的数据迁移
const val DB_VERSION = 1

@Database(
    entities = [Dog::class, HealthRecord::class, WeightRecord::class, DailyLog::class, Moment::class, Expense::class, Reminder::class],
    version = DB_VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dogDao(): DogDao
    abstract fun healthDao(): HealthDao
    abstract fun weightDao(): WeightDao
    abstract fun dailyDao(): DailyDao
    abstract fun momentDao(): MomentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        // 注意：以后改表结构时要写数据迁移（Migration），千万不要用 fallbackToDestructiveMigration，那样会清空用户数据
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME).build()
    }
}

/** 数据库只认数字和文字，这里负责把日期、列表转换成能存的格式 */
class Converters {
    @TypeConverter
    fun dateToLong(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun longToDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)

    // 按"墙上时间"存，不受时区影响，排序也正确
    @TypeConverter
    fun dateTimeToLong(time: LocalDateTime): Long = time.toEpochSecond(ZoneOffset.UTC)

    @TypeConverter
    fun longToDateTime(value: Long): LocalDateTime = LocalDateTime.ofEpochSecond(value, 0, ZoneOffset.UTC)

    @TypeConverter
    fun listToString(list: List<String>): String = list.joinToString("|")

    @TypeConverter
    fun stringToList(value: String): List<String> = if (value.isEmpty()) emptyList() else value.split("|")
}

// ---------------- 需要同时改好几张表的操作 ----------------

/**
 * 保存健康记录，并同步它的"下次时间"提醒。
 * 新增记录时如果填了花费，顺便在账本里记一笔医疗支出。
 */
suspend fun AppDatabase.saveHealthRecord(record: HealthRecord, cost: Double?) = withTransaction {
    val id = if (record.id == 0L) healthDao().insert(record) else record.id.also { healthDao().update(record) }
    val title = "${record.type.label}：${record.title}"
    val existing = reminderDao().findByHealthRecord(id)
    val next = record.nextDate
    when {
        next == null -> existing?.let { reminderDao().delete(it) }
        existing == null -> reminderDao().insert(
            Reminder(dogId = record.dogId, title = title, dueDate = next, healthRecordId = id)
        )
        else -> reminderDao().update(
            existing.copy(title = title, dueDate = next, done = existing.done && existing.dueDate == next)
        )
    }
    if (cost != null && cost > 0) {
        expenseDao().insert(
            Expense(dogId = record.dogId, category = ExpenseCategory.MEDICAL, amount = cost, date = record.date, note = title)
        )
    }
}

/** 勾选完成一条提醒；如果是重复提醒，自动生成下一次的 */
suspend fun AppDatabase.completeReminder(reminder: Reminder) = withTransaction {
    reminderDao().update(reminder.copy(done = true))
    reminder.repeat.next(reminder.dueDate)?.let { next ->
        reminderDao().insert(reminder.copy(id = 0, dueDate = next, done = false, healthRecordId = null))
    }
}

/** 取消勾选（多半是点错了）：把勾选时自动生成的下一次提醒撤回，免得出现两条 */
suspend fun AppDatabase.uncompleteReminder(reminder: Reminder) = withTransaction {
    reminderDao().update(reminder.copy(done = false))
    reminder.repeat.next(reminder.dueDate)?.let { next ->
        reminderDao().findGenerated(reminder.dogId, reminder.title, next)?.let { reminderDao().delete(it) }
    }
}
