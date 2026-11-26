package com.pawdiary.app.data

import android.net.Uri
import com.pawdiary.app.PawApp

/** 「狗狗的第一次」里预设的几项（emoji 和标题），点一下就能记 */
val MILESTONE_PRESETS: List<Pair<String, String>> = listOf(
    "🏠" to "第一次回家",
    "🛁" to "第一次洗澡",
    "💉" to "第一次打疫苗",
    "🦮" to "第一次出门遛弯",
    "🐾" to "第一次握手",
    "🪑" to "第一次学会坐下",
    "🚽" to "第一次定点上厕所",
    "🦷" to "第一次换牙",
    "🚗" to "第一次坐车",
    "🐶" to "第一次交到狗朋友",
    "✂️" to "第一次美容",
    "🌊" to "第一次下水游泳",
    "❄️" to "第一次看到雪",
    "🎂" to "第一次过生日",
    "✈️" to "第一次出远门",
    "🌙" to "第一次独自看家",
)

/**
 * 保存一个「第一次」。选了新照片就复制一份进来；换掉或去掉的旧照片顺手删除。
 * [milestone] 里的 photo 是保存前原有的照片。
 */
suspend fun PawApp.saveMilestone(milestone: Milestone, newPhoto: Uri?, removePhoto: Boolean) {
    val old = milestone.photo
    val photo = newPhoto?.let { photos.import(it) } ?: old.takeUnless { removePhoto }
    db.milestoneDao().upsert(milestone.copy(photo = photo))
    if (old != null && old != photo) photos.delete(listOf(old))
}

suspend fun PawApp.deleteMilestone(milestone: Milestone) {
    db.milestoneDao().delete(milestone)
    milestone.photo?.let { photos.delete(listOf(it)) }
}
