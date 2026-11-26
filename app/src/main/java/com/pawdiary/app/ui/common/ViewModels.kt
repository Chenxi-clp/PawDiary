package com.pawdiary.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Dog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/** 在界面里拿到对应的 ViewModel（负责读写数据的那一层） */
@Composable
inline fun <reified VM : ViewModel> pawViewModel(crossinline create: (PawApp) -> VM): VM {
    val app = LocalContext.current.applicationContext as PawApp
    return viewModel(factory = viewModelFactory { initializer { create(app) } })
}

fun PawApp.currentDog(): Flow<Dog?> = db.dogDao().observeFirst()

/**
 * 当前狗狗，一直保持最新。点「添加」按钮时直接读它的值，
 * 所以必须立刻开始加载（用 toState 的话没人订阅就不会加载，读到的永远是空）。
 */
fun PawApp.currentDogState(scope: CoroutineScope): StateFlow<Dog?> =
    currentDog().stateIn(scope, SharingStarted.Eagerly, null)

/** 根据当前狗狗查数据；还没有狗狗时返回 [empty] */
fun <T> Flow<Dog?>.forDog(empty: T, query: (Long) -> Flow<T>): Flow<T> =
    flatMapLatest { dog -> if (dog == null) flowOf(empty) else query(dog.id) }

fun <T> Flow<T>.toState(scope: CoroutineScope, initial: T): StateFlow<T> =
    stateIn(scope, SharingStarted.WhileSubscribed(5_000), initial)
