package com.pawdiary.app.data

import android.content.Context
import android.webkit.MimeTypeMap
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

const val DB_NAME = "pawdiary.db"

// 改了表结构就要加 1，并写对应的数据迁移
const val DB_VERSION = 6

@Database(
    entities = [
        Dog::class, HealthRecord::class, WeightRecord::class, DailyLog::class, AlbumItem::class, Expense::class, Reminder::class,
        DailyGoal::class, Milestone::class, BodySize::class, ExpenseCategory::class, Setting::class, Food::class,
    ],
    version = DB_VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dogDao(): DogDao
    abstract fun healthDao(): HealthDao
    abstract fun weightDao(): WeightDao
    abstract fun dailyDao(): DailyDao
    abstract fun albumDao(): AlbumDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun reminderDao(): ReminderDao
    abstract fun goalDao(): GoalDao
    abstract fun milestoneDao(): MilestoneDao
    abstract fun bodySizeDao(): BodySizeDao
    abstract fun categoryDao(): CategoryDao
    abstract fun settingDao(): SettingDao
    abstract fun foodDao(): FoodDao

    companion object {
        // 注意：以后改表结构时要写数据迁移（Migration），千万不要用 fallbackToDestructiveMigration，那样会清空用户数据
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                // 全新安装时直接建最新的表，自带的花费分类要在这里写进去（老用户由 4 → 5 的迁移写入）
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        seedCategories(db)
                        seedFoods(db)
                    }
                })
                .build()
    }
}

/**
 * 1 → 2：相册从「瞬间」（照片 + 心情 + 文字）改成手机相册那样，每张照片 / 每段视频一条记录。
 * 旧瞬间里的照片和视频都搬过来（拍摄时间按那条瞬间的日期），心情和文字不再保留。
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `album_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dogId` INTEGER NOT NULL, `type` TEXT NOT NULL, `file` TEXT NOT NULL, `motionFile` TEXT, `takenAt` INTEGER NOT NULL, `durationMs` INTEGER, FOREIGN KEY(`dogId`) REFERENCES `dogs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_items_dogId` ON `album_items` (`dogId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_items_takenAt` ON `album_items` (`takenAt`)")
        db.query("SELECT dogId, date, photos FROM moments").use { c ->
            while (c.moveToNext()) {
                val dogId = c.getLong(0)
                val takenAt = LocalDate.ofEpochDay(c.getLong(1)).atTime(12, 0).toEpochSecond(ZoneOffset.UTC)
                c.getString(2).split("|").filter { it.isNotBlank() }.forEach { name ->
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val isVideo = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.startsWith("video/") == true
                    db.execSQL(
                        "INSERT INTO album_items (dogId, type, file, motionFile, takenAt, durationMs) VALUES (?, ?, ?, NULL, ?, NULL)",
                        arrayOf<Any>(dogId, if (isVideo) AlbumItemType.VIDEO.name else AlbumItemType.PHOTO.name, name, takenAt),
                    )
                }
            }
        }
        db.execSQL("DROP TABLE moments")
    }
}

/** 2 → 3：新增日常频率目标、狗狗的第一次、身体尺寸三张表，原有数据不动 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `daily_goals` (`dogId` INTEGER NOT NULL, `type` TEXT NOT NULL, `period` TEXT NOT NULL, `amount` INTEGER NOT NULL, PRIMARY KEY(`dogId`, `type`), FOREIGN KEY(`dogId`) REFERENCES `dogs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE TABLE IF NOT EXISTS `milestones` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dogId` INTEGER NOT NULL, `emoji` TEXT NOT NULL, `title` TEXT NOT NULL, `date` INTEGER NOT NULL, `note` TEXT NOT NULL, `photo` TEXT, FOREIGN KEY(`dogId`) REFERENCES `dogs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_milestones_dogId` ON `milestones` (`dogId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `body_sizes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dogId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `chestCm` REAL, `neckCm` REAL, `lengthCm` REAL, FOREIGN KEY(`dogId`) REFERENCES `dogs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_sizes_dogId` ON `body_sizes` (`dogId`)")
    }
}

/** 3 → 4：狗狗档案加上绝育信息，老数据默认「没填」 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `dogs` ADD COLUMN `neutered` TEXT NOT NULL DEFAULT 'UNKNOWN'")
        db.execSQL("ALTER TABLE `dogs` ADD COLUMN `neuterDate` INTEGER")
        db.execSQL("ALTER TABLE `dogs` ADD COLUMN `neuterHospital` TEXT NOT NULL DEFAULT ''")
    }
}

/** 4 → 5：花费分类从写死改成一张表（可以自己加），再加一张设置表放每月预算。原来的花费不用动 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `expense_categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `emoji` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `settings` (`name` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`name`))")
        seedCategories(db)
    }
}

/** 5 → 6：加「能不能吃」的食物表，写入自带的资料 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(FOODS_CREATE_SQL)
        seedFoods(db)
    }
}

/** 写入自带的花费分类（已经有的不动） */
private fun seedCategories(db: SupportSQLiteDatabase) {
    BuiltinCategory.entries.forEachIndexed { i, c ->
        db.execSQL(
            "INSERT OR IGNORE INTO expense_categories (id, name, emoji, sortOrder) VALUES (?, ?, ?, ?)",
            arrayOf<Any>(c.name, c.label, c.emoji, i),
        )
    }
}

/** 数据库只认数字和文字，这里负责把日期转换成能存的格式 */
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
    if (record.id == 0L) {
        // 这次就是之前那条的「下一次」：之前没勾掉的到期提醒算完成
        val saved = record.copy(id = id)
        healthDao().all(record.dogId).filter { saved.followsUp(it) }.forEach { old ->
            reminderDao().findByHealthRecord(old.id)?.takeIf { !it.done }?.let { reminderDao().update(it.copy(done = true)) }
        }
    }
    if (cost != null && cost > 0) {
        expenseDao().insert(
            Expense(dogId = record.dogId, category = BuiltinCategory.MEDICAL.name, amount = cost, date = record.date, note = title)
        )
    }
}

/** 保存绝育信息；第一次标成「已绝育」时填了花费，顺便记一笔医疗支出 */
suspend fun AppDatabase.saveNeuter(dog: Dog, cost: Double?) = withTransaction {
    dogDao().update(dog)
    if (cost != null && cost > 0) {
        expenseDao().insert(
            Expense(dogId = dog.id, category = BuiltinCategory.MEDICAL.name, amount = cost, date = dog.neuterDate ?: LocalDate.now(), note = "绝育手术")
        )
    }
}

/** 一次量好的体重和尺寸，分别存进两张表（没填的不存） */
suspend fun AppDatabase.saveMeasurements(weight: WeightRecord?, size: BodySize?) = withTransaction {
    weight?.let { weightDao().upsert(it) }
    size?.let { bodySizeDao().upsert(it) }
}

/** 删掉一个花费分类，它下面的花费挪到「其他」 */
suspend fun AppDatabase.deleteCategory(category: ExpenseCategory) = withTransaction {
    expenseDao().moveCategory(category.id, BuiltinCategory.OTHER.name)
    categoryDao().delete(category)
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
