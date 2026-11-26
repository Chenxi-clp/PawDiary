package com.pawdiary.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pawdiary.app.data.Dog
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.ui.album.AlbumScreen
import com.pawdiary.app.ui.album.CompareScreen
import com.pawdiary.app.ui.common.ledge
import com.pawdiary.app.ui.daily.DailyScreen
import com.pawdiary.app.ui.daily.GoalsScreen
import com.pawdiary.app.ui.expense.CategoriesScreen
import com.pawdiary.app.ui.expense.ExpenseScreen
import com.pawdiary.app.ui.food.FoodScreen
import com.pawdiary.app.ui.health.HealthScreen
import com.pawdiary.app.ui.health.VetSummaryScreen
import com.pawdiary.app.ui.home.HomeScreen
import com.pawdiary.app.ui.milestone.MilestonesScreen
import com.pawdiary.app.ui.profile.ProfileScreen
import com.pawdiary.app.ui.reminders.RemindersScreen
import com.pawdiary.app.ui.settings.SettingsScreen
import com.pawdiary.app.ui.theme.PawBrown
import com.pawdiary.app.ui.theme.PawYellow
import com.pawdiary.app.ui.theme.PawYellowLedge

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "首页", Icons.Filled.Home),
    DAILY("daily", "日常", Icons.Filled.CalendarMonth),
    ALBUM("album", "相册", Icons.Filled.PhotoLibrary),
    HEALTH("health", "健康", Icons.Filled.MedicalServices),
}

/** App 主体：底部 4 个标签页 + 中间的「记一笔」按钮，其余是二级页面（记账、档案、提醒、设置等） */
@Composable
fun PawNavHost(dog: Dog) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBottomBar = route == null || Tab.entries.any { it.route == route }
    var quickAddOpen by remember { mutableStateOf(false) }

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
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Tab.entries.forEachIndexed { index, tab ->
                        // 前两个标签后面放「记一笔」
                        if (index == 2) QuickAddButton { quickAddOpen = true }
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.openTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label, fontWeight = if (route == tab.route) FontWeight.Bold else FontWeight.Normal) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.outline,
                                unselectedTextColor = MaterialTheme.colorScheme.outline,
                            ),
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
                    onOpenExpense = { nav.navigate("expense") },
                    onOpenGoals = { nav.navigate("goals") },
                    onOpenHealth = { nav.openTab(Tab.HEALTH.route) },
                    onOpenAlbum = { nav.openTab(Tab.ALBUM.route) },
                    onOpenFoodSearch = { nav.navigate("foods-search") },
                    onOpenFoods = { nav.navigate("foods") },
                    onOpenDaily = { nav.openTab(Tab.DAILY.route) },
                )
            }
            composable(Tab.DAILY.route) {
                DailyScreen(onOpenGoals = { nav.navigate("goals") }, onOpenMilestones = { nav.navigate("milestones") })
            }
            composable(Tab.ALBUM.route) { AlbumScreen(onOpenCompare = { nav.navigate("compare") }) }
            composable(Tab.HEALTH.route) {
                HealthScreen(onOpenVetSummary = { nav.navigate("vet-summary") }, onOpenFoods = { nav.navigate("foods") })
            }
            composable("foods") { FoodScreen(onBack = { nav.popBackStack() }) }
            composable("foods-search") { FoodScreen(onBack = { nav.popBackStack() }, autoFocus = true) }
            composable("expense") {
                ExpenseScreen(onBack = { nav.popBackStack() }, onOpenCategories = { nav.navigate("expense-categories") })
            }
            composable("expense-categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
            composable("goals") { GoalsScreen(onBack = { nav.popBackStack() }) }
            composable("milestones") { MilestonesScreen(onBack = { nav.popBackStack() }) }
            composable("compare") { CompareScreen(onBack = { nav.popBackStack() }) }
            composable("vet-summary") { VetSummaryScreen(onBack = { nav.popBackStack() }) }
            composable("profile") {
                ProfileScreen(initial = dog, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
            }
            composable("reminders") { RemindersScreen(onBack = { nav.popBackStack() }) }
            composable("settings") {
                SettingsScreen(onBack = { nav.popBackStack() }, onEditProfile = { nav.navigate("profile") })
            }
        }
    }

    QuickAdd(sheetOpen = quickAddOpen, onSheetClose = { quickAddOpen = false })
}

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** 底部中间的黄色爪印按钮 */
@Composable
private fun RowScope.QuickAddButton(onClick: () -> Unit) {
    Column(
        Modifier
            .weight(1f)
            // 和旁边标签一样高（底栏本身不限高度，不能用 fillMaxHeight）
            .height(80.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            // 文字和旁边标签的文字对齐
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            Modifier
                .ledge(PawYellowLedge, 15.dp, 4.dp)
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(PawYellow)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Pets, contentDescription = "记一笔", tint = PawBrown, modifier = Modifier.size(28.dp))
        }
        Text("记一笔", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}
