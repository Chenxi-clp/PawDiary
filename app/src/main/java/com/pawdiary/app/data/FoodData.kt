package com.pawdiary.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.pawdiary.app.data.FoodCategory.DAIRY
import com.pawdiary.app.data.FoodCategory.FRUIT
import com.pawdiary.app.data.FoodCategory.MEAT
import com.pawdiary.app.data.FoodCategory.NUT
import com.pawdiary.app.data.FoodCategory.OTHER
import com.pawdiary.app.data.FoodCategory.SEASONING
import com.pawdiary.app.data.FoodCategory.SNACK
import com.pawdiary.app.data.FoodCategory.STAPLE
import com.pawdiary.app.data.FoodCategory.VEGETABLE
import com.pawdiary.app.data.FoodLevel.CAUTION
import com.pawdiary.app.data.FoodLevel.NO
import com.pawdiary.app.data.FoodLevel.OK

/** 和 Room 生成的建表语句一致（迁移时用） */
const val FOODS_CREATE_SQL =
    "CREATE TABLE IF NOT EXISTS `foods` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `category` TEXT NOT NULL, `level` TEXT NOT NULL, `reason` TEXT NOT NULL, `tip` TEXT NOT NULL, `source` TEXT NOT NULL, `custom` INTEGER NOT NULL, `mine` INTEGER NOT NULL, `myNote` TEXT NOT NULL, PRIMARY KEY(`id`))"

private const val A = "ASPCA 动物毒物控制中心"
private const val M = "默克兽医手册"
private const val F = "美国 FDA"
private const val K = "美国养犬俱乐部 AKC"

private fun food(id: String, name: String, aliases: String, c: FoodCategory, l: FoodLevel, reason: String, tip: String, vararg src: String) =
    Food(id = id, name = name, aliases = aliases, category = c, level = l, reason = reason, tip = tip, source = src.joinToString("；"))

/**
 * 自带的食物资料，整理自 ASPCA、默克兽医手册、FDA、AKC 的公开资料。
 * 只是常识参考，狗狗吃了东西不舒服请尽快看兽医。
 */
val BUILTIN_FOODS: List<Food> = listOf(
    // ---- 绝对不能吃 ----
    food("chocolate", "巧克力", "可可 黑巧克力 牛奶巧克力 可可粉 巧克力蛋糕 布朗尼", SNACK, NO,
        "含可可碱和咖啡因，狗代谢很慢。会呕吐、腹泻、兴奋、心跳过快，严重时抽搐甚至致命。越黑越苦的巧克力、可可粉越危险。",
        "一口都不要给。误食后记下吃的种类和大概克数，马上联系兽医。", A, M),
    food("grape", "葡萄", "葡萄干 提子 青提 红提 葡萄汁 无花果干", FRUIT, NO,
        "可能导致急性肾衰竭，很少的量就可能出事，而且和体型、品种关系不大。早期表现是呕吐、没精神、不吃东西。",
        "葡萄、葡萄干、含葡萄干的面包糕点都不能给。误食立刻就医，不要等症状出现。", A, M, K),
    food("onion", "洋葱", "洋葱圈 洋葱粉 红葱头", VEGETABLE, NO,
        "葱属植物，含硫化合物会破坏红细胞，引起溶血性贫血。生的、熟的、粉末都有毒，少量多次也会累积。",
        "注意含洋葱的剩菜、汤、调味料、婴儿辅食。", A, M),
    food("garlic", "大蒜", "蒜 蒜头 蒜蓉 蒜粉 蒜苗", VEGETABLE, NO,
        "和洋葱同属葱属，毒性比洋葱还强好几倍，会损伤红细胞导致贫血，症状可能几天后才出现。",
        "不要给含蒜的食物。网上说的「大蒜驱虫」不可信。", A, M),
    food("leek", "葱 / 韭菜", "大葱 小葱 香葱 韭菜 韭黄 葱花", VEGETABLE, NO,
        "葱属植物，和洋葱、大蒜一样会破坏红细胞，引起贫血。",
        "做菜放了葱花、韭菜的不要给狗。", A, M),
    food("xylitol", "木糖醇", "无糖口香糖 口香糖 无糖糖果 无糖花生酱 代糖 牙膏", SNACK, NO,
        "会让狗大量分泌胰岛素，几十分钟内血糖骤降，可能抽搐、昏迷，还会造成肝衰竭。一两片口香糖就可能危及小型犬。",
        "无糖口香糖、无糖糖果、部分花生酱和牙膏里有，买前看配料表。误食立刻就医。", F, A),
    food("macadamia", "夏威夷果", "澳洲坚果 澳洲果", NUT, NO,
        "吃后几小时内可能出现后腿无力、发抖、呕吐、发烧，一般一两天能恢复，但很难受。",
        "不要给。和巧克力一起（比如坚果巧克力）更危险。", A),
    food("alcohol", "酒", "啤酒 白酒 红酒 葡萄酒 料酒 酒精 含酒精饮料", SNACK, NO,
        "狗对酒精非常敏感，会呕吐、走路不稳、呼吸变慢、低血糖，严重时昏迷死亡。",
        "酒和用酒做的菜、酒心巧克力都不能给。", A),
    food("caffeine", "咖啡 / 茶", "咖啡 咖啡豆 茶叶 奶茶 浓茶 能量饮料 红牛", SNACK, NO,
        "咖啡因会让狗烦躁、心跳过快、发抖，严重时抽搐。咖啡渣、茶包、咖啡豆的浓度更高。",
        "注意别让狗翻垃圾桶里的咖啡渣和茶包。", A),
    food("dough", "生面团", "发面 酵母面团 生面", STAPLE, NO,
        "生面团会在胃里继续发酵膨胀，可能导致胃扩张；发酵产生的酒精还会造成酒精中毒。",
        "做面食时别让狗偷吃面团。烤熟的普通面包可以少量。", A),
    food("avocado", "牛油果", "鳄梨 牛油果酱", FRUIT, NO,
        "果肉、果皮、叶子含持久素（persin），可能引起呕吐腹泻；果核大，容易卡住肠道；脂肪也高。",
        "不建议给，尤其是果核和皮。", A, K),
    food("cooked_bone", "熟骨头", "鸡骨头 鱼刺 排骨 骨头 鸭骨头 猪骨", MEAT, NO,
        "煮熟的骨头变脆，咬碎后边缘锋利，可能卡喉咙、划伤或刺穿肠胃，造成便秘或肠梗阻。",
        "吃剩的鸡骨、鱼刺、排骨骨头不要给。想磨牙可以买专门的磨牙玩具。", F, K),
    food("cherry", "樱桃", "车厘子", FRUIT, NO,
        "果核、茎、叶含氰苷，咬碎后会释放氰化物；果核还可能堵住肠道。",
        "不建议给。果肉本身问题不大，但很难保证去干净。", K, A),
    food("walnut", "核桃", "胡桃 山核桃", NUT, NO,
        "容易发霉，霉菌毒素会让狗发抖、抽搐；脂肪高，个头大也容易卡住。",
        "不要给，尤其是掉在地上放久了的。", K, M),
    food("nutmeg", "肉豆蔻", "豆蔻", SEASONING, NO,
        "含肉豆蔻醚，吃多了会让狗心跳加快、发抖、兴奋、胡言乱语般的异常行为。",
        "放了肉豆蔻的糕点、南瓜派不要给。", A),
    food("salt", "盐 / 很咸的食物", "盐 咸菜 腌菜 酱油 咸鱼 腊肉 方便面调料 海盐", SEASONING, NO,
        "大量盐会导致钠中毒，口渴、呕吐、腹泻、发抖，严重时抽搐。橡皮泥、海水、融雪盐也算。",
        "人吃的菜对狗来说都太咸，不要喂剩菜。", A),
    food("processed_meat", "火腿 / 培根 / 香肠", "火腿肠 培根 香肠 午餐肉 腊肠 热狗 烤肠", MEAT, NO,
        "又咸又油，可能引起胰腺炎，还常含洋葱蒜粉等调料。",
        "不要当零食给。想奖励可以用煮熟的白肉。", K),
    food("fat_trim", "肥肉 / 鸡皮", "肥肉 猪油 鸡皮 油炸食品 炸鸡", MEAT, NO,
        "脂肪太多，可能引发胰腺炎（剧烈呕吐、腹痛），小型犬尤其容易。",
        "肉要去皮去肥，不放油地煮熟再给。", M, A),
    food("ice_cream", "冰淇淋", "雪糕 冰激凌", DAIRY, NO,
        "糖和脂肪高，多数狗乳糖不耐受；有的口味含巧克力、葡萄干或木糖醇。",
        "不要给。夏天想解暑可以给冻过的小块西瓜（去籽）。", K),
    food("candy", "糖果 / 甜点", "糖 蛋糕 甜点 奶油 饼干 月饼 巧克力饼干", SNACK, NO,
        "糖多容易胖、蛀牙、拉肚子；很多甜点含巧克力、葡萄干、木糖醇或坚果。",
        "人吃的甜食都不要给。生日可以做狗狗专用蛋糕。", K),
    food("spicy", "辣椒 / 辛辣食物", "辣椒 花椒 麻辣 火锅 咖喱 胡椒", SEASONING, NO,
        "刺激肠胃，引起呕吐、腹泻、胃疼。",
        "不要给任何辣的、重口味的菜。", K),
    food("soda", "可乐 / 碳酸饮料", "可乐 汽水 雪碧 碳酸饮料 果汁饮料", SNACK, NO,
        "含糖多，可乐还有咖啡因，可能让狗兴奋、心跳加快。",
        "只给清水。", A),
    food("chips", "薯片 / 膨化食品", "薯片 虾条 辣条 膨化食品 炸薯条", SNACK, NO,
        "又咸又油，还常带洋葱蒜粉调味，容易引起肠胃问题和胰腺炎。",
        "不要分给狗。", K),
    food("wild_mushroom", "野生蘑菇", "野蘑菇 草地上的蘑菇", VEGETABLE, NO,
        "有些野生蘑菇毒性很强，会损伤肝肾甚至致命，人很难分辨。",
        "遛狗时别让它吃路边草地的蘑菇。误食记得拍照或带一块给兽医看。", A, M),
    food("corn_cob", "玉米棒 / 玉米芯", "玉米棒 玉米芯", VEGETABLE, NO,
        "玉米芯不能消化，吞下去容易堵住肠道，常常要开刀取出。",
        "玉米粒可以少量给，啃过的玉米芯一定收好。", K),
    food("human_meds", "人吃的药", "布洛芬 对乙酰氨基酚 扑热息痛 泰诺 芬必得 感冒药 止痛药 阿司匹林", OTHER, NO,
        "布洛芬、对乙酰氨基酚（扑热息痛）等常见止痛退烧药对狗毒性很大，会伤胃、肝、肾，人药是宠物中毒最常见的原因之一。",
        "不要自己给狗吃人药，药片放在狗够不着的地方。误食带上药盒立刻就医。", A),
    food("tobacco", "香烟 / 烟头", "烟 烟头 尼古丁 电子烟 烟油", OTHER, NO,
        "尼古丁会让狗呕吐、流口水、心跳加快、发抖，电子烟油浓度更高更危险。",
        "遛狗时注意地上的烟头。", A),

    // ---- 少量 / 有条件 ----
    food("milk", "牛奶", "纯牛奶 鲜奶 奶粉", DAIRY, CAUTION,
        "很多狗长大后乳糖不耐受，喝了会腹泻、胀气。",
        "最好不给。想给可以选宠物专用无乳糖奶，少量试。", K, A),
    food("yogurt", "酸奶", "无糖酸奶 原味酸奶 希腊酸奶 酸奶杯", DAIRY, CAUTION,
        "原味无糖酸奶乳糖较少，多数狗能少量吃；加糖的、调味的、含木糖醇的不行。",
        "只给原味无糖、配料里没有木糖醇的，一两勺就够，第一次少给观察有没有拉肚子。", K),
    food("cheese", "奶酪", "芝士 奶酪片 芝士条", DAIRY, CAUTION,
        "脂肪和盐偏高，有的狗乳糖不耐受。",
        "可以偶尔给一小块低盐低脂的当奖励，胖狗和肠胃敏感的不给。", K),
    food("raw_egg", "生鸡蛋", "生蛋 生蛋黄", MEAT, CAUTION,
        "可能带沙门氏菌；生蛋清还会影响生物素吸收。",
        "煮熟再给，熟鸡蛋是很好的蛋白质。", K),
    food("raw_meat", "生肉 / 生鱼", "生肉 生鱼 生骨肉 刺身", MEAT, CAUTION,
        "可能带沙门氏菌、李斯特菌和寄生虫，狗和家里的人都可能被感染。",
        "建议煮熟再给。想喂生骨肉先咨询兽医，并注意卫生。", F),
    food("pork", "猪肉", "瘦肉 猪瘦肉 里脊", MEAT, CAUTION,
        "瘦肉煮熟可以吃；肥肉多容易引起胰腺炎，没煮熟可能有寄生虫。",
        "选瘦肉，彻底煮熟，不放调料，切小块少量给。", K),
    food("tuna", "金枪鱼", "吞拿鱼 金枪鱼罐头", MEAT, CAUTION,
        "大型鱼汞含量偏高，长期吃会累积；罐头常加盐或油。",
        "偶尔吃一点水浸、无盐的可以，不要常吃。", K),
    food("liver", "动物肝脏", "猪肝 鸡肝 牛肝", MEAT, CAUTION,
        "营养丰富，但维生素A很高，吃太多会维生素A中毒（骨骼关节出问题）。",
        "煮熟少量给，一周一两次、每次一小块就够。", M),
    food("peanut", "花生 / 花生酱", "花生 花生米 花生酱", NUT, CAUTION,
        "原味花生本身没毒；盐焗、油炸的太咸太油；有的花生酱含木糖醇，非常危险。",
        "只给少量原味无盐的，花生酱一定看配料没有木糖醇。", K, F),
    food("cashew", "腰果", "", NUT, CAUTION,
        "原味熟腰果少量没问题，但脂肪高，吃多了可能胖或引发胰腺炎。",
        "偶尔给一两颗无盐的，不要一把一把喂。", K),
    food("almond", "杏仁", "巴旦木 扁桃仁 开心果", NUT, CAUTION,
        "不算有毒，但狗很难消化，容易卡住食道或肠道；调味的又咸又油。开心果同理。",
        "最好不给。", K),
    food("tomato", "西红柿", "番茄 小番茄 圣女果", VEGETABLE, CAUTION,
        "熟透的红色果肉可以吃；绿色未熟的果子、茎和叶含番茄碱，吃多了会不舒服。",
        "只给熟透的果肉，少量。", K),
    food("potato", "土豆", "马铃薯 薯仔", VEGETABLE, CAUTION,
        "煮熟的白土豆可以少量吃；生土豆和发芽变绿的部分含龙葵碱，会中毒。",
        "去皮彻底煮熟，不放盐油，发芽发绿的整个扔掉。", K),
    food("spinach", "菠菜", "", VEGETABLE, CAUTION,
        "含草酸，吃多了影响钙吸收，可能增加结石风险。",
        "偶尔少量焯水后给，有肾病或结石的狗不给。", K),
    food("broccoli", "西兰花", "西蓝花 花椰菜 菜花", VEGETABLE, CAUTION,
        "营养好，但含异硫氰酸盐，吃多了刺激肠胃；粗茎也可能卡喉咙。",
        "煮熟切小块，占每天饭量一成以内。", K),
    food("cabbage", "卷心菜", "包菜 圆白菜 大白菜", VEGETABLE, CAUTION,
        "可以吃，但容易胀气放屁。",
        "煮熟少量给。", K),
    food("store_mushroom", "超市蘑菇", "香菇 平菇 金针菇 口蘑 白蘑菇", VEGETABLE, CAUTION,
        "超市卖的食用菌本身一般没毒，但做菜常放油盐葱蒜。",
        "白水煮熟、不放调料，少量给，金针菇切碎（不好消化）。", K),
    food("orange", "橙子 / 橘子", "橙子 橘子 砂糖橘 柚子 柑橘", FRUIT, CAUTION,
        "果肉有维生素C，但糖和酸多，吃多了拉肚子；果皮和籽含精油，刺激肠胃。",
        "去皮去籽，一两瓣就够。", K),
    food("lemon", "柠檬", "青柠 柠檬水", FRUIT, CAUTION,
        "太酸，柠檬酸和果皮里的精油、补骨脂素会刺激肠胃。",
        "不建议给，大多数狗也不喜欢。", K),
    food("peach", "桃子 / 李子 / 杏", "桃子 油桃 李子 杏 杏子 杏核 桃核", FRUIT, CAUTION,
        "果肉可以吃，但果核含氰苷，且大到可能堵住肠道。",
        "去核切小块少量给，果核一定收好。", K),
    food("mango", "芒果", "", FRUIT, CAUTION,
        "果肉可以吃，糖分高；果核大，可能卡住，也含少量氰苷。",
        "去皮去核，少量当偶尔的零食。", K),
    food("bread", "面包", "白面包 吐司 馒头 包子皮", STAPLE, CAUTION,
        "原味面包、馒头少量没问题，但没什么营养；含葡萄干、坚果、巧克力、蒜的不行。",
        "只给原味的，一小块。", K),
    food("tofu", "豆腐", "豆浆 豆制品", STAPLE, CAUTION,
        "少量没问题，但有的狗吃豆制品会胀气，对大豆过敏的不给。",
        "原味不加调料，少量。", K),
    food("honey", "蜂蜜", "", SNACK, CAUTION,
        "糖分很高；生蜂蜜可能含肉毒杆菌孢子，幼犬和免疫力弱的狗不能吃。",
        "成年健康的狗偶尔舔一点点可以，胖狗、糖尿病狗不给。", K),
    food("popcorn", "爆米花", "", SNACK, CAUTION,
        "原味不加盐油的爆米花少量可以；加了黄油、盐、焦糖的不行，没爆开的玉米粒可能卡牙。",
        "只给原味、爆开的几颗。", K),
    food("coconut", "椰子", "椰肉 椰子油 椰子水", FRUIT, CAUTION,
        "椰肉、椰子油少量没问题，但脂肪高，吃多了拉肚子；外壳不能吃。",
        "少量给，第一次观察肠胃反应。", K),
    food("shrimp", "虾", "大虾 虾仁 基围虾", MEAT, CAUTION,
        "煮熟去壳的虾是好蛋白质；生虾可能带细菌寄生虫，壳和尾巴可能卡喉咙。",
        "彻底煮熟、去头去壳去尾，少量。对海鲜过敏的不给。", K),

    // ---- 可以吃 ----
    food("chicken", "鸡肉", "鸡胸肉 鸡腿肉 白肉", MEAT, OK,
        "优质蛋白质，很多狗粮的主要原料。",
        "去皮去骨，白水煮熟，不放调料。少数狗对鸡肉过敏，吃后瘙痒、拉肚子就停。", K),
    food("beef", "牛肉", "瘦牛肉 牛腱", MEAT, OK,
        "好的蛋白质和铁的来源。",
        "选瘦肉，煮熟切小块，不放调料。", K),
    food("salmon", "三文鱼", "鲑鱼", MEAT, OK,
        "含 Omega-3 脂肪酸，对皮肤毛发有好处。生的可能带寄生虫。",
        "一定煮熟、去刺，不放调料。", K),
    food("egg", "熟鸡蛋", "鸡蛋 水煮蛋 蛋黄 蛋白", MEAT, OK,
        "煮熟的鸡蛋是优质蛋白质，还能帮助缓解肠胃不适。",
        "白水煮熟或蒸熟，不放盐油，按体型给半个到一个。", K),
    food("rice", "米饭", "白米饭 大米 粥 糙米", STAPLE, OK,
        "好消化，狗拉肚子时兽医常建议吃白米饭加煮鸡肉。",
        "煮熟、不加调料。", K),
    food("oats", "燕麦", "燕麦片", STAPLE, OK,
        "膳食纤维丰富，适合肠胃敏感的狗。",
        "原味燕麦煮熟，不加糖和奶。", K),
    food("pumpkin", "南瓜", "南瓜泥 老南瓜", VEGETABLE, OK,
        "膳食纤维多，对拉肚子和便秘都有帮助。",
        "蒸熟的原味南瓜，不要用加了香料的南瓜派馅。", K),
    food("sweet_potato", "红薯", "地瓜 番薯 紫薯", VEGETABLE, OK,
        "膳食纤维和维生素A丰富。",
        "蒸熟去皮，少量，生的不好消化。", K),
    food("carrot", "胡萝卜", "红萝卜", VEGETABLE, OK,
        "热量低、纤维多，生的嚼起来还能帮助清洁牙齿。",
        "切成条或小块，小型犬切小一点防噎。", K),
    food("cucumber", "黄瓜", "青瓜", VEGETABLE, OK,
        "水分多、热量很低，适合胖狗当零食。",
        "切片或小块。", K),
    food("green_bean", "四季豆 / 豌豆", "四季豆 豆角 青豆 豌豆 荷兰豆", VEGETABLE, OK,
        "热量低，有纤维和维生素。",
        "煮熟、不放调料（生四季豆一定要煮透）。罐头的通常太咸。", K),
    food("celery", "芹菜", "西芹", VEGETABLE, OK,
        "热量低，有维生素，还能让口气清新一点。",
        "切小段，粗纤维多的地方切碎。", K),
    food("lettuce", "生菜", "莴苣叶", VEGETABLE, OK,
        "水分多、热量低，没什么问题。",
        "洗干净，撕小片。", K),
    food("apple", "苹果", "", FRUIT, OK,
        "维生素和纤维丰富，脆脆的狗大多喜欢。果核和籽含少量氰苷。",
        "去核去籽，切小块。", K),
    food("banana", "香蕉", "", FRUIT, OK,
        "钾和维生素多，但糖分也高。",
        "偶尔当零食，一次几片，不要给皮。", K),
    food("blueberry", "蓝莓", "", FRUIT, OK,
        "抗氧化物质多，个头小适合当训练奖励。",
        "洗干净直接给，小型犬可以对半切。", K),
    food("strawberry", "草莓", "", FRUIT, OK,
        "维生素C和纤维多，糖分适中。",
        "洗净去蒂，切块少量。", K),
    food("watermelon", "西瓜", "", FRUIT, OK,
        "水分多，夏天解暑。籽可能堵肠道，皮不好消化。",
        "去籽去皮，切小块。", K),
    food("pear", "梨", "雪梨 香梨", FRUIT, OK,
        "维生素和纤维丰富。果核和籽含少量氰苷。",
        "去核去籽，切小块。罐头梨太甜不要给。", K),
    food("cantaloupe", "哈密瓜", "甜瓜 香瓜", FRUIT, OK,
        "水分和维生素多，但比较甜。",
        "去皮去籽，少量。", K),
    food("pineapple", "菠萝", "凤梨", FRUIT, OK,
        "新鲜果肉少量可以，维生素多。",
        "去皮去芯切小块，罐头菠萝太甜不给。", K),
    food("water", "水", "清水 白开水", OTHER, OK,
        "狗每天都需要充足的清水，比什么饮料都好。",
        "随时备好干净的水，夏天和运动后多注意。", K),
)

/** 写入自带的食物（已经有的不动，用户改过的也不会被盖掉） */
fun seedFoods(db: SupportSQLiteDatabase) {
    BUILTIN_FOODS.forEach { f ->
        db.execSQL(
            "INSERT OR IGNORE INTO foods (id, name, aliases, category, level, reason, tip, source, custom, mine, myNote) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, 0, '')",
            arrayOf<Any>(f.id, f.name, f.aliases, f.category.name, f.level.name, f.reason, f.tip, f.source),
        )
    }
}

/** 搜索：名字或别名里含有这些字 */
fun Food.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return name.contains(q, ignoreCase = true) || aliases.split(' ').any { it.isNotBlank() && it.contains(q, ignoreCase = true) }
}

/** 误食记录的名称（比如「吃了半块巧克力」）提到了这个食物 */
fun Food.mentionedIn(text: String): Boolean =
    (listOf(name) + name.split(" / ") + aliases.split(' ')).any { it.length >= 2 && text.contains(it) }

/** 吃过的东西：误食记录里提到过的食物 → 那些记录 */
fun eatenFoods(foods: List<Food>, health: List<HealthRecord>): Map<Food, List<HealthRecord>> {
    val ate = health.filter { it.type == HealthType.ATE_BAD }
    return foods.associateWith { f -> ate.filter { f.mentionedIn(it.title) } }.filterValues { it.isNotEmpty() }
}
