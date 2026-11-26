package com.pawdiary.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime

// ---------------- 狗狗档案 ----------------

enum class Gender(val label: String, val symbol: String) {
    BOY("弟弟", "♂"),
    GIRL("妹妹", "♀"),
    UNKNOWN("未知", ""),
}

@Entity(tableName = "dogs")
data class Dog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val breed: String = "",
    val gender: Gender = Gender.UNKNOWN,
    val birthday: LocalDate? = null,
    val adoptDate: LocalDate? = null,
    /** 头像照片的文件名，照片本身存在 App 私有目录里（见 PhotoStorage） */
    val avatar: String? = null,
    val note: String = "",
)

// ---------------- 健康记录 ----------------

enum class HealthType(val label: String, val emoji: String, val suggestions: List<String>) {
    VACCINE("疫苗", "💉", listOf("狂犬疫苗", "六联疫苗", "八联疫苗", "四联疫苗")),
    DEWORM_IN("体内驱虫", "💊", listOf("拜宠清", "海乐妙", "超可信")),
    DEWORM_OUT("体外驱虫", "🧴", listOf("福来恩", "尼可信", "大宠爱")),
    CHECKUP("体检", "🩺", listOf("年度体检", "血常规", "生化检查")),
    ILLNESS("看病", "🏥", listOf("肠胃炎", "皮肤病", "耳螨", "感冒")),
    OTHER("其他", "📋", listOf("绝育手术", "洗牙", "植入芯片")),
}

@Entity(
    tableName = "health_records",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class HealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val type: HealthType,
    val title: String,
    val date: LocalDate,
    /** 下次该做的日期，填了就会自动生成一条提醒 */
    val nextDate: LocalDate? = null,
    val hospital: String = "",
    val note: String = "",
)

@Entity(
    tableName = "weights",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class WeightRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val date: LocalDate,
    val weightKg: Double,
)

// ---------------- 日常打卡 ----------------

enum class DailyType(val label: String, val emoji: String, val hint: String, val hasDuration: Boolean = false) {
    FEED("喂食", "🍚", "如：狗粮 60g、加了鸡胸肉"),
    WALK("遛狗", "🦮", "如：去了公园，见到好朋友", hasDuration = true),
    POOP("便便", "💩", "如：正常 / 偏软 / 拉稀"),
    PLAY("玩耍", "🎾", "如：玩飞盘、拔河", hasDuration = true),
    BATH("洗澡", "🛁", "如：在家洗 / 宠物店"),
    GROOM("美容", "✂️", "如：剪指甲、修毛、掏耳朵"),
    MEDICINE("喂药", "💊", "药名和剂量"),
    OTHER("其他", "📝", "记点什么吧"),
}

@Entity(
    tableName = "daily_logs",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class DailyLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val type: DailyType,
    val time: LocalDateTime,
    val durationMin: Int? = null,
    val distanceKm: Double? = null,
    val note: String = "",
)

// ---------------- 成长相册 ----------------

enum class Mood(val label: String, val emoji: String) {
    HAPPY("开心", "😄"),
    CALM("乖巧", "😌"),
    NAUGHTY("调皮", "😜"),
    SLEEPY("困困", "😴"),
    SICK("不舒服", "🤒"),
}

@Entity(
    tableName = "moments",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class Moment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val date: LocalDate,
    val mood: Mood = Mood.HAPPY,
    val text: String = "",
    /** 照片文件名列表，最多 9 张 */
    val photos: List<String> = emptyList(),
)

// ---------------- 花费记账 ----------------

enum class ExpenseCategory(val label: String, val emoji: String) {
    FOOD("口粮", "🍖"),
    SNACK("零食", "🦴"),
    MEDICAL("医疗", "💊"),
    TOY("玩具", "🧸"),
    SUPPLIES("用品", "🧺"),
    GROOMING("洗护美容", "🛁"),
    OTHER("其他", "💰"),
}

@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val category: ExpenseCategory,
    val amount: Double,
    val date: LocalDate,
    val note: String = "",
)

// ---------------- 待办提醒 ----------------

enum class RepeatRule(val label: String) {
    NONE("不重复"),
    WEEKLY("每周"),
    MONTHLY("每月"),
    QUARTERLY("每 3 个月"),
    YEARLY("每年");

    fun next(from: LocalDate): LocalDate? = when (this) {
        NONE -> null
        WEEKLY -> from.plusWeeks(1)
        MONTHLY -> from.plusMonths(1)
        QUARTERLY -> from.plusMonths(3)
        YEARLY -> from.plusYears(1)
    }
}

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE),
        // 由健康记录自动生成的提醒，健康记录删掉时一起删
        ForeignKey(entity = HealthRecord::class, parentColumns = ["id"], childColumns = ["healthRecordId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("dogId"), Index("healthRecordId")],
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val title: String,
    val dueDate: LocalDate,
    val repeat: RepeatRule = RepeatRule.NONE,
    val done: Boolean = false,
    val note: String = "",
    val healthRecordId: Long? = null,
)
