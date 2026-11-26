package com.pawdiary.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pawdiary.app.data.Dog
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.ui.album.AlbumScreen
import com.pawdiary.app.ui.daily.DailyScreen
import com.pawdiary.app.ui.expense.ExpenseScreen
import com.pawdiary.app.ui.health.HealthScreen
import com.pawdiary.app.ui.home.HomeScreen
import com.pawdiary.app.ui.profile.ProfileScreen
import com.pawdiary.app.ui.reminders.RemindersScreen
import com.pawdiary.app.ui.settings.SettingsScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "首页", Icons.Filled.Home),
    DAILY("daily", "日常", Icons.Filled.Pets),
    HEALTH("health", "健康", Icons.Filled.MedicalServices),
    ALBUM("album", "相册", Icons.Filled.PhotoLibrary),
    EXPENSE("expense", "记账", Icons.Filled.AccountBalanceWallet),
}

/** App 主体：底部 5 个标签页 + 档案、提醒两个二级页面 */
@Composable
fun PawNavHost(dog: Dog) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBottomBar = route == null || Tab.entries.any { it.route == route }

    // Android 13+ 第一次进来时请求通知权限
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canNotify(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            // 底部已经留过空，告诉里面的页面不用再留（顶部状态栏由各页面的标题栏自己处理）
            modifier = Modifier
                .padding(bottom = padding.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())),
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    dog = dog,
                    onEditProfile = { nav.navigate("profile") },
                    onOpenReminders = { nav.navigate("reminders") },
                    onOpenSettings = { nav.navigate("settings") },
                )
            }
            composable(Tab.DAILY.route) { DailyScreen() }
            composable(Tab.HEALTH.route) { HealthScreen() }
            composable(Tab.ALBUM.route) { AlbumScreen() }
            composable(Tab.EXPENSE.route) { ExpenseScreen() }
            composable("profile") {
                ProfileScreen(initial = dog, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
            }
            composable("reminders") { RemindersScreen(onBack = { nav.popBackStack() }) }
            composable("settings") {
                SettingsScreen(onBack = { nav.popBackStack() }, onEditProfile = { nav.navigate("profile") })
            }
        }
    }
}
