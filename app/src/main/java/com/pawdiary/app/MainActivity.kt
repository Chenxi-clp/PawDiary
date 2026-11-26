package com.pawdiary.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pawdiary.app.data.Dog
import com.pawdiary.app.ui.PawNavHost
import com.pawdiary.app.ui.profile.ProfileScreen
import com.pawdiary.app.ui.theme.PawTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PawTheme { PawRoot() }
        }
    }
}

private sealed interface RootState {
    data object Loading : RootState
    data class Ready(val dog: Dog?) : RootState
}

/** 还没有狗狗档案时先建档，建好后进入主界面 */
@Composable
private fun PawRoot() {
    val app = LocalContext.current.applicationContext as PawApp
    val state by remember {
        app.db.dogDao().observeFirst().map<Dog?, RootState> { RootState.Ready(it) }
    }.collectAsStateWithLifecycle(initialValue = RootState.Loading)

    when (val s = state) {
        RootState.Loading -> Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        is RootState.Ready -> {
            val dog = s.dog
            if (dog == null) ProfileScreen(initial = null, onBack = null, onSaved = {})
            else PawNavHost(dog)
        }
    }
}
