package com.pawdiary.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.Gender
import com.pawdiary.app.data.NeuterStatus
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.DogAvatar
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.settings.BackupStatusDialogs
import com.pawdiary.app.ui.settings.BackupViewModel
import com.pawdiary.app.ui.settings.rememberRestoreAction
import kotlinx.coroutines.launch

class ProfileViewModel(private val app: PawApp) : ViewModel() {
    fun save(dog: Dog, oldAvatar: String?, newAvatar: Uri?, onDone: () -> Unit) {
        viewModelScope.launch {
            var toSave = dog
            if (newAvatar != null) {
                app.photos.import(newAvatar)?.let { name ->
                    toSave = toSave.copy(avatar = name)
                    oldAvatar?.let { app.photos.delete(listOf(it)) }
                }
            }
            if (toSave.id == 0L) app.db.dogDao().insert(toSave) else app.db.dogDao().update(toSave)
            onDone()
        }
    }
}

/** 狗狗档案。[initial] 为空表示第一次打开 App，正在新建档案 */
@Composable
fun ProfileScreen(initial: Dog?, onBack: (() -> Unit)?, onSaved: () -> Unit) {
    val vm = pawViewModel { ProfileViewModel(it) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var breed by rememberSaveable { mutableStateOf(initial?.breed ?: "") }
    var gender by rememberSaveable { mutableStateOf(initial?.gender ?: Gender.UNKNOWN) }
    var neutered by rememberSaveable { mutableStateOf(initial?.neutered ?: NeuterStatus.UNKNOWN) }
    var birthday by rememberSaveable { mutableStateOf(initial?.birthday) }
    var adoptDate by rememberSaveable { mutableStateOf(initial?.adoptDate) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var newAvatar by rememberSaveable { mutableStateOf<Uri?>(null) }
    var saving by rememberSaveable { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) newAvatar = uri
    }

    PawScaffold(title = if (initial == null) "建立狗狗档案" else "编辑档案", onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                // 底部让出系统导航条，键盘弹出时再让出键盘
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (initial == null) {
                Text("欢迎来到汪汪日记 🐾", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("先给你的狗狗建一份档案吧，之后随时可以修改。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                RestoreLink()
            }

            // 头像
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp)
                    .clickable { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            ) {
                val picked = newAvatar
                if (picked != null) {
                    AsyncImage(
                        model = picked,
                        contentDescription = "头像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape),
                    )
                } else {
                    DogAvatar(dog = initial ?: Dog(name = ""), size = 112.dp)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "选择头像", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("名字 *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = breed,
                onValueChange = { breed = it },
                label = { Text("品种") },
                placeholder = { Text("如：柯基、泰迪、中华田园犬") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("性别", style = MaterialTheme.typography.labelLarge)
            ChipSelector(
                options = Gender.entries,
                selected = gender,
                label = { if (it.symbol.isEmpty()) it.label else "${it.symbol} ${it.label}" },
                onSelect = { gender = it },
            )
            Text("绝育", style = MaterialTheme.typography.labelLarge)
            ChipSelector(
                options = listOf(NeuterStatus.YES, NeuterStatus.NO, NeuterStatus.UNKNOWN),
                selected = neutered,
                label = { if (it == NeuterStatus.UNKNOWN) "不清楚" else it.label },
                onSelect = { neutered = it },
            )
            DateField("生日", birthday, { birthday = it }, clearable = true)
            DateField("到家的日子", adoptDate, { adoptDate = it }, clearable = true)
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注") },
                placeholder = { Text("性格、爱好、过敏食物、芯片号……") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    saving = true
                    val dog = (initial ?: Dog(name = "")).copy(
                        name = name.trim(),
                        breed = breed.trim(),
                        gender = gender,
                        neutered = neutered,
                        birthday = birthday,
                        adoptDate = adoptDate,
                        note = note.trim(),
                    )
                    vm.save(dog, initial?.avatar, newAvatar, onSaved)
                },
                enabled = name.isNotBlank() && !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(if (initial == null) "开始记录" else "保存")
            }
        }
    }
}

/** 换了新手机的用户，直接从备份恢复，不用重新建档 */
@Composable
private fun RestoreLink() {
    val vm = pawViewModel { BackupViewModel(it) }
    val startRestore = rememberRestoreAction(vm, confirm = false)
    TextButton(onClick = startRestore, contentPadding = PaddingValues(0.dp)) { Text("换了新手机？从备份恢复 →") }
    BackupStatusDialogs(vm)
}
