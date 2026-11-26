package com.pawdiary.app.ui.home

import com.pawdiary.app.data.Dog
import com.pawdiary.app.ui.common.daysBetween
import java.time.LocalDate

/** 自己写的祝福放在设置表里，一行一句 */
const val SETTING_CUSTOM_GREETINGS = "custom_greetings"

/** 每天一句给狗狗的话，{name} 会换成狗狗的名字 */
private val GREETINGS = listOf(
    "{name}，今天也是被爱着的一天 💛",
    "早安呀{name}，尾巴摇起来，开心的一天开始啦 🐾",
    "{name}是全世界最好的小狗，这件事不接受反驳",
    "今天也要好好吃饭、好好散步、好好被摸摸头哦 {name}",
    "有{name}在的家，回来的时候门口总有人等 🏠",
    "{name}，谢谢你每天用最大的热情迎接我",
    "今天的{name}也比昨天更可爱一点点",
    "愿{name}的饭盆永远是满的，水碗永远是干净的 🍚",
    "愿{name}健健康康、平平安安，每天都有好心情",
    "{name}的快乐很简单：出门、吃饭、和你在一起",
    "今天天气好不好不重要，有{name}就是好天气 ☀️",
    "{name}，你是我见过最会撒娇的小家伙",
    "给{name}一个大大的拥抱，今天也辛苦看家啦 🤗",
    "愿{name}每次散步都能闻到最有意思的味道 🌿",
    "{name}的耳朵、鼻子、爪子，全都可爱到犯规",
    "今天也想对{name}说：有你真好",
    "{name}在的地方，空气都是暖的",
    "愿{name}永远不用担心明天，只管今天开开心心",
    "被{name}信任和依赖，是一件很幸福的事",
    "{name}，你的每一次摇尾巴我都记在心里",
    "今天也请多多指教，{name}小朋友 🐶",
    "愿{name}的世界里只有好吃的和好玩的",
    "{name}睡着的样子，是世界上最治愈的风景 😴",
    "不管今天发生什么，回家抱抱{name}就好了",
    "{name}，你是这个家最闪亮的小星星 ⭐",
    "愿{name}的每一个梦里都有追不完的球 🎾",
    "陪伴是最长情的告白，谢谢{name}一直都在",
    "今天的任务：让{name}开心。完成度：100%",
    "{name}，你的眼睛里有全世界最纯粹的喜欢",
    "愿{name}一年四季都不生病，打针都不怕 💪",
    "{name}，今天也要做个快乐的小狗哦",
    "{name}的爪印，是我收到的最可爱的签名 🐾",
    "和{name}一起的日子，平凡又闪闪发光",
    "今天多给{name}一点耐心，它给你的是一辈子",
    "{name}，你在，家就在",
    "愿{name}永远对这个世界保持好奇 🔍",
    "{name}今天想去哪里玩？公园还是草地？",
    "每天看到{name}，烦恼就少一半",
    "{name}，你不用变得厉害，你只要开心就好",
    "愿{name}吃嘛嘛香，睡觉打小呼噜 💤",
    "今天也想认真记住{name}的样子",
    "{name}是我最好的朋友，也是最会安慰人的家人",
    "愿{name}慢慢长大，又慢点变老",
    "{name}，谢谢你让普通的一天变得特别",
    "今天的{name}：精神好、胃口好、心情好 👍",
    "{name}，外面的世界很大，但你最喜欢的是家",
    "愿{name}每次回头，都能看到我在",
    "{name}的小肚子，是全世界最软的地方",
    "今天也要和{name}一起，把日子过得热热闹闹",
    "{name}，你的存在本身就是礼物 🎁",
    "愿{name}永远被温柔对待",
    "{name}一歪头，什么气都消了",
    "今天也给{name}留一块好吃的（狗狗能吃的那种）",
    "{name}，你是我每天最想快点回家的理由",
    "愿{name}的未来，每一天都比今天更好",
    "{name}，今天也辛苦你当我的开心果啦 🍬",
    "和{name}在一起的每个瞬间，都值得被记下来 📸",
    "{name}，不管多大，你都是我的小宝贝",
    "愿{name}每天都能晒到暖暖的太阳 🌞",
    "{name}，晚安之前，记得先给你一个摸摸头",
)

/**
 * 今天的那一句：生日、到家纪念日、陪伴整百天有专门的话；
 * 其他日子按日期从自带的和自己写的里轮流挑（[offset] 是点了几次「换一句」）。
 */
fun greetingFor(dog: Dog, today: LocalDate, custom: List<String>, offset: Int = 0): String {
    val name = dog.name
    if (offset == 0) {
        dog.birthday?.let { b ->
            if (b.monthValue == today.monthValue && b.dayOfMonth == today.dayOfMonth && today.year > b.year) {
                return "🎂 生日快乐，$name！${today.year - b.year} 岁啦，今天多吃一口好吃的吧"
            }
        }
        dog.adoptDate?.let { a ->
            if (a.monthValue == today.monthValue && a.dayOfMonth == today.dayOfMonth && today.year > a.year) {
                return "🏠 今天是$name 到家 ${today.year - a.year} 周年，谢谢你来到我们家"
            }
            val days = daysBetween(a, today) + 1
            if (days > 0 && days % 100 == 0L) return "🎉 今天是$name 陪伴你的第 $days 天"
        }
    }
    val pool = GREETINGS + custom.filter { it.isNotBlank() }
    return pool[Math.floorMod(today.toEpochDay() + offset, pool.size.toLong()).toInt()].replace("{name}", name)
}
