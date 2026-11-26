package com.pawdiary.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.AlbumItemType
import com.pawdiary.app.data.Backup
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.system.exitProcess

class BackupViewModel(private val app: PawApp) : ViewModel() {
    var busy by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var restored by mutableStateOf(false)
        private set
    var lastBackup by mutableStateOf(Backup.lastBackupDate(app))
        private set

    fun export(target: Uri) = viewModelScope.launch {
        busy = "正在备份…"
        message = try {
            val counts = Backup.export(app, target)
            lastBackup = Backup.lastBackupDate(app)
            val media = listOfNotNull(
                "${counts[AlbumItemType.PHOTO] ?: 0} 张照片",
                counts[AlbumItemType.LIVE]?.let { "$it 个实况" },
                counts[AlbumItemType.VIDEO]?.let { "$it 段视频" },
            ).joinToString("、")
            "备份完成（含 $media）。\n建议把这个文件发到微信「文件传输助手」或存到网盘，换手机时用「从备份恢复」导入。"
        } catch (e: Exception) {
            "备份失败：${e.message ?: "未知错误"}"
        }
        busy = null
    }

    fun restore(source: Uri) = viewModelScope.launch {
        busy = "正在恢复…"
        try {
            Backup.restore(app, source)
            restored = true
        } catch (e: Backup.BackupException) {
            message = "恢复失败：${e.message}\n现有的记录没有任何改动。"
        } catch (e: Exception) {
            message = "恢复失败：${e.message ?: "未知错误"}"
        }
        busy = null
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onEditProfile: () -> Unit) {
    val vm = pawViewModel { BackupViewModel(it) }
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val startRestore = rememberRestoreAction(vm, confirm = true)

    PawScaffold(title = "设置", onBack = onBack) { padding ->
        LazyColumn(contentPadding = listPadding(padding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                PawCard(Modifier.fillMaxWidth()) {
                    SettingsRow(Icons.Filled.Edit, "编辑狗狗档案", onClick = onEditProfile)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SettingsRow(Icons.Filled.Notifications, "通知设置", onClick = { Notifications.openSettings(context) })
                }
            }
            item { SectionTitle("数据备份", Modifier.padding(start = 4.dp, top = 8.dp)) }
            item {
                Text(
                    "所有记录和照片只保存在这台手机里。换手机、卸载 App 或清除数据都会让记录丢失，建议每个月备份一次。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                PawCard(Modifier.fillMaxWidth()) {
                    SettingsRow(
                        Icons.Filled.SaveAlt,
                        "导出备份",
                        subtitle = lastBackupText(vm.lastBackup),
                        onClick = { exportLauncher.launch(Backup.suggestedFileName()) },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        Icons.Filled.Restore,
                        "从备份恢复",
                        subtitle = "选择之前导出的 .zip 备份文件",
                        onClick = startRestore,
                    )
                }
            }
            item {
                Text(
                    "汪汪日记 版本 ${appVersion(context)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    BackupStatusDialogs(vm)
}

/**
 * 返回一个「选择备份文件并恢复」的动作。[confirm] 为 true 时，选好文件后先提醒会覆盖现有记录。
 */
@Composable
fun rememberRestoreAction(vm: BackupViewModel, confirm: Boolean): () -> Unit {
    var pending by remember { mutableStateOf<Uri?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (confirm) pending = uri else vm.restore(uri)
        }
    }
    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("从备份恢复？") },
            text = { Text("恢复会用备份里的内容替换现在 App 里的全部记录和照片，现有记录将被覆盖。\n\n如果现在的记录也想保留，请先导出一份备份。") },
            confirmButton = { TextButton(onClick = { pending = null; vm.restore(uri) }) { Text("确定恢复") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("取消") } },
        )
    }
    // 有的文件管理器 / 微信会把 zip 标成别的类型，这里放宽一些
    return { launcher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
}

/** 备份 / 恢复过程中的等待框、结果提示、恢复成功后的重启提示 */
@Composable
fun BackupStatusDialogs(vm: BackupViewModel) {
    val context = LocalContext.current
    vm.busy?.let { text ->
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(text)
                }
            },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }
    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { vm.message = null }) { Text("好的") } },
        )
    }
    if (vm.restored) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("恢复完成 🎉") },
            text = { Text("点「重新打开」后就能看到备份里的记录了。") },
            confirmButton = { TextButton(onClick = { restartApp(context) }) { Text("重新打开") } },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun lastBackupText(date: LocalDate?): String {
    if (date == null) return "还没有备份过"
    val days = daysBetween(date, LocalDate.now())
    return "上次备份：${friendlyDate(date)}" + if (days > 30) "（已经 $days 天了，该备份啦）" else ""
}

private fun appVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""

/** 数据库已经换成备份里的了，重启 App 让它重新加载 */
private fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    exitProcess(0)
}
