package com.pawdiary.app.data

import androidx.room.ColumnInfo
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

enum class NeuterStatus(val label: String) {
    UNKNOWN("没填"),
    YES("已绝育"),
    NO("未绝育"),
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
    // 绝育信息（3 → 4 版加的列，老数据默认「没填」）
    @ColumnInfo(defaultValue = "UNKNOWN") val neutered: NeuterStatus = NeuterStatus.UNKNOWN,
    val neuterDate: LocalDate? = null,
    @ColumnInfo(defaultValue = "") val neuterHospital: String = "",
)

// ---------------- 健康记录 ----------------

enum class HealthType(val label: String, val emoji: String, val suggestions: List<String>) {
    VACCINE("疫苗", "💉", listOf("狂犬疫苗", "六联疫苗", "八联疫苗", "四联疫苗")),
    DEWORM_IN("体内驱虫", "💊", listOf("拜宠清", "海乐妙", "超可信")),
    DEWORM_OUT("体外驱虫", "🧴", listOf("福来恩", "尼可信", "大宠爱")),
    CHECKUP("体检", "🩺", listOf("年度体检", "血常规", "生化检查")),
    ILLNESS("看病", "🏥", listOf("肠胃炎", "皮肤病", "耳螨", "感冒")),
    OTHER("其他", "📋", listOf("洗牙", "植入芯片", "拆线")),
    /** 名称写吃了什么，和「能不能吃」里的食物对上后会在那边标出「吃过」 */
    ATE_BAD("误食", "🚨", listOf("巧克力", "葡萄", "洋葱", "大蒜", "木糖醇", "夏威夷果", "熟骨头", "人吃的药")),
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

/** 这条是不是 [older] 的「下一次」：同一类、日期更晚；疫苗还要同名（八联和狂犬各算各的） */
fun HealthRecord.followsUp(older: HealthRecord): Boolean =
    id != older.id && type == older.type && date.isAfter(older.date) &&
        (type != HealthType.VACCINE || title.trim() == older.title.trim())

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

/** 身体尺寸，买衣服、项圈、胸背带时用。三项都可以不填 */
@Entity(
    tableName = "body_sizes",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class BodySize(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val date: LocalDate,
    val chestCm: Double? = null,
    val neckCm: Double? = null,
    /** 体长：脖子根到尾巴根，也就是买衣服说的「背长」 */
    val lengthCm: Double? = null,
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

enum class GoalPeriod(val label: String) {
    DAY("每天"),
    WEEK("每周"),
    MONTH("每月"),
    /** 每隔几天一次，比如洗澡、美容 */
    INTERVAL("每隔几天"),
}

/** 日常事项的频率目标，每种事项最多一个。只在首页显示进度，不发通知 */
@Entity(
    tableName = "daily_goals",
    primaryKeys = ["dogId", "type"],
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
)
data class DailyGoal(
    val dogId: Long,
    val type: DailyType,
    val period: GoalPeriod,
    /** 每天 / 每周 / 每月几次；「每隔几天」时是间隔的天数 */
    val amount: Int,
)

// ---------------- 狗狗的第一次 ----------------

@Entity(
    tableName = "milestones",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class Milestone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val emoji: String,
    val title: String,
    val date: LocalDate,
    val note: String = "",
    /** 配的照片文件名（和相册分开存一份，删相册不影响这里） */
    val photo: String? = null,
)

// ---------------- 相册 ----------------

enum class AlbumItemType(val label: String) {
    PHOTO("照片"),
    /** 实况（动态）照片：一张静态图 + 一段几秒的小视频 */
    LIVE("实况"),
    VIDEO("视频"),
}

@Entity(
    tableName = "album_items",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId"), Index("takenAt")],
)
data class AlbumItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    val type: AlbumItemType,
    /** 照片 / 视频的文件名；实况照片是其中的静态图 */
    val file: String,
    /** 实况照片里拆出来的那段小视频 */
    val motionFile: String? = null,
    /** 拍摄时间（读照片 / 视频里记录的时间，读不到才用导入时间） */
    val takenAt: LocalDateTime,
    /** 视频时长，实况照片是小视频的时长 */
    val durationMs: Long? = null,
)

// ---------------- 花费记账 ----------------

/**
 * App 自带的几个花费分类。第一次打开时写进分类表，之后可以改名、换图标；
 * 「医疗」（健康记录自动记账用）和「其他」（删掉的分类里的花费会挪到这里）不能删。
 */
enum class BuiltinCategory(val label: String, val emoji: String) {
    FOOD("口粮", "🍖"),
    SNACK("零食", "🦴"),
    MEDICAL("医疗", "💊"),
    TOY("玩具", "🧸"),
    SUPPLIES("用品", "🧺"),
    GROOMING("洗护美容", "🛁"),
    OTHER("其他", "💰"),
}

/** 花费分类。[id] 是自带分类的英文名（FOOD…），或者自己建的分类 "c" + 建立时间 */
@Entity(tableName = "expense_categories")
data class ExpenseCategory(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val sortOrder: Int,
) {
    val deletable: Boolean get() = id != BuiltinCategory.MEDICAL.name && id != BuiltinCategory.OTHER.name
}

@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(entity = Dog::class, parentColumns = ["id"], childColumns = ["dogId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dogId")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dogId: Long,
    /** 分类的 id（见 ExpenseCategory） */
    val category: String,
    val amount: Double,
    val date: LocalDate,
    val note: String = "",
)

/** 每月预算（元）在设置表里的名字 */
const val SETTING_MONTHLY_BUDGET = "monthly_budget"

/** 零碎的设置（比如每月预算），放在数据库里是为了能跟着备份走 */
@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val name: String,
    val value: String,
)

// ---------------- 能不能吃（忌口） ----------------

enum class FoodLevel(val label: String, val emoji: String) {
    NO("不能吃", "❌"),
    CAUTION("少量 / 有条件", "⚠️"),
    OK("可以吃", "✅"),
}

enum class FoodCategory(val label: String, val emoji: String) {
    FRUIT("水果", "🍎"),
    VEGETABLE("蔬菜", "🥦"),
    MEAT("肉蛋海鲜", "🍗"),
    DAIRY("奶制品", "🥛"),
    STAPLE("主食", "🍚"),
    NUT("坚果", "🥜"),
    SNACK("零食饮料", "🍫"),
    SEASONING("调味品", "🧂"),
    OTHER("其他", "📦"),
}

/**
 * 一种食物能不能给狗吃。自带的资料 id 是英文（如 chocolate），自己加的是 "u" + 建立时间。
 * 自带的也可以改；[mine] 表示「我家狗不能吃」（比如过敏），会显示在首页名片上。
 */
@Entity(tableName = "foods")
data class Food(
    @PrimaryKey val id: String,
    val name: String,
    /** 搜索用的别名，空格隔开 */
    val aliases: String = "",
    val category: FoodCategory,
    val level: FoodLevel,
    /** 对狗狗的影响 */
    val reason: String,
    /** 怎么给 / 要注意什么 */
    val tip: String = "",
    val source: String = "",
    val custom: Boolean = false,
    val mine: Boolean = false,
    val myNote: String = "",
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
