# 汪汪日记 🐾

给狗狗记日常、管健康、存照片、算花费的安卓 App。不用注册，不联网，数据只存在手机里。

![汪汪日记截图](docs/screenshots/overview.jpg)

**[下载安装包](https://github.com/Chenxi-clp/PawDiary/releases/latest)**（约 3MB，Android 8.0 及以上）　·　**[在线介绍](https://chenxi-clp.github.io/PawDiary/)**（手机打开效果更好）

---

## 能做什么

| | |
|---|---|
| **首页** | 狗狗名片（年龄、绝育、陪伴天数、生日倒计时、⚠️ 忌口和误食）；每日一句（生日、到家纪念日、每满 100 天有专门的话，可以自己加）；「最近」：本周 / 本月的日常、花费、健康、相册，和上一段比；坚持打卡进度 |
| **记一笔** | 底部中间的黄色按钮，任何页面一点就能记：喂食、遛狗、便便、洗澡……，以及体重尺寸、健康、花费、狗狗的第一次 |
| **日常** | 列表、周历、月历、分析四种看法；连续打卡天数；每天的记录柱状图；本周 / 上周 / 本月 / 上月对比；频率目标 |
| **健康** | 绝育信息；疫苗和驱虫到期倒计时圆环；健康记录填了「下次时间」自动提醒，填了花费自动记账；体重曲线和胸围、颈围、体长；一键生成给医生看的「就医摘要」 |
| **能不能吃** | 76 种常见食物，分不能吃、少量有条件、可以吃，写明影响和资料来源；能搜别名；可以标「我家不能吃」 |
| **相册** | 像手机相册一样按拍摄日期分组；照片、实况、视频分开看；识别华为动态照片；「那时和现在」两张照片拖动对比 |
| **记账** | 按周、月、年、自选时间段看；每月预算；走势折线图；分类甜甜圈图；自动生成花费分析；分类可以自己加 |
| **备份** | 所有记录和照片导出成一个文件，换手机时恢复 |

<table>
<tr>
<td><img src="docs/screenshots/home-recent.jpg" width="200"></td>
<td><img src="docs/screenshots/daily-stats.jpg" width="200"></td>
<td><img src="docs/screenshots/growth.jpg" width="200"></td>
<td><img src="docs/screenshots/expense.jpg" width="200"></td>
</tr>
<tr>
<td><img src="docs/screenshots/foods.jpg" width="200"></td>
<td><img src="docs/screenshots/album.jpg" width="200"></td>
<td><img src="docs/screenshots/milestones.jpg" width="200"></td>
<td><img src="docs/screenshots/quick-add.jpg" width="200"></td>
</tr>
</table>

<sub>截图里的狗狗、记录和数字都是示例。照片来自 Wikimedia Commons（CC0 / 公有领域），见 [照片来源](docs/screenshots/照片来源.md)。</sub>

## 设计上的几点考虑

- **记得快**：最常用的喂食、遛狗、便便，在任何页面点「记一笔」几秒就能记完。
- **数据留在手机里**：不用注册，也不联网；换手机用备份文件恢复。
- **提醒不打扰**：只有健康记录的到期提醒（疫苗、驱虫等）和自己设的待办会推送通知；遛狗、洗澡这类频率目标只在首页显示进度。
- **资料有出处**：「能不能吃」每一条都注明来源（ASPCA 动物毒物控制中心、默克兽医手册、FDA、AKC）；记过的误食会关联到对应食物，提醒以后注意。
- **少说明文字**：状态尽量用颜色和位置表达，比如周历里过去、今天、未来颜色不同，不写操作提示。
- **照片存原图，视频压缩**：照片保留原画质；视频压缩到 720p，1 分钟约 20MB。

## 安装

在安卓手机上下载 [安装包](https://github.com/Chenxi-clp/PawDiary/releases/latest) 并安装。华为手机：HarmonyOS 4 及以下可以直接装（提示纯净模式时选「仍然安装」）；HarmonyOS 5 及以上需要通过应用市场里的「卓易通」安装。新版本直接覆盖安装，记录不会丢。

图文版说明（含各品牌手机怎么让提醒准时）：[使用说明](https://chenxi-clp.github.io/PawDiary/使用说明.html)

## 技术

Kotlin + Jetpack Compose，Room 本地数据库，WorkManager 定时提醒，Media3 视频压缩和播放，Coil 加载图片。

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew assembleDebug
```

代码结构和开发注意事项见 [开发说明](docs/开发说明.md)。

## 关于

这个项目由我负责产品设计，代码由 [Claude Code](https://claude.com/claude-code) 编写。每一版的需求来源和取舍见 [产品迭代记录](docs/产品迭代记录.md)。
