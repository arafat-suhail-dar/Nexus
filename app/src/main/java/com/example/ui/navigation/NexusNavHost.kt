package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.AppContainer
import com.example.core.NexusRoutes
import com.example.core.NexusTool
import com.example.ui.screens.activity.ActivityScreen
import com.example.ui.screens.activity.ActivityViewModel
import com.example.ui.screens.ai.AiAssistantScreen
import com.example.ui.screens.ai.AiAssistantViewModel
import com.example.ui.screens.calculator.CalculatorScreen
import com.example.ui.screens.calculator.CalculatorViewModel
import com.example.ui.screens.clock.ClockScreen
import com.example.ui.screens.clock.ClockViewModel
import com.example.ui.screens.converter.ConverterScreen
import com.example.ui.screens.converter.ConverterViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.notes.NotesScreen
import com.example.ui.screens.notes.NotesViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.tasks.TasksScreen
import com.example.ui.screens.tasks.TasksViewModel
import com.example.ui.screens.tools.ToolsScreen
import com.example.ui.screens.tools.ToolsViewModel
import com.example.ui.screens.weather.WeatherScreen
import com.example.ui.screens.weather.WeatherViewModel

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(NexusRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(NexusRoutes.TOOLS, "Tools", Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_tools"),
    TopLevelTab(NexusRoutes.ACTIVITY, "Activity", Icons.Rounded.History, Icons.Outlined.History, "nav_activity"),
    TopLevelTab(NexusRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun NexusAppShell(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = topLevelTabs.map { it.route }.toSet()
    val showTopLevelChrome = currentDestination?.route in topLevelRoutes
    val app = LocalContext.current.applicationContext as Application

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openTool: (NexusTool) -> Unit = { tool ->
        navController.navigate(tool.route) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && showTopLevelChrome

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelChrome && !useRail) {
                    androidx.compose.foundation.layout.Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            topLevelTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NexusRoutes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(NexusRoutes.HOME) {
                        val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(container))
                        HomeScreen(
                            viewModel = vm,
                            onOpenTool = openTool,
                            onOpenSettings = { navigateToTab(NexusRoutes.SETTINGS) },
                            onOpenAllTools = { navigateToTab(NexusRoutes.TOOLS) }
                        )
                    }
                    composable(NexusRoutes.TOOLS) {
                        val vm: ToolsViewModel = viewModel(factory = ToolsViewModel.factory(container))
                        ToolsScreen(viewModel = vm, onOpenTool = openTool)
                    }
                    composable(NexusRoutes.ACTIVITY) {
                        val vm: ActivityViewModel = viewModel(factory = ActivityViewModel.factory(container))
                        ActivityScreen(viewModel = vm, onOpenTool = openTool)
                    }
                    composable(NexusRoutes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
                        SettingsScreen(viewModel = vm)
                    }

                    composable(NexusRoutes.CALCULATOR) {
                        val vm: CalculatorViewModel = viewModel(factory = CalculatorViewModel.factory(container))
                        CalculatorScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.NOTES) {
                        val vm: NotesViewModel = viewModel(factory = NotesViewModel.factory(container))
                        NotesScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.CONVERTER) {
                        val vm: ConverterViewModel = viewModel(factory = ConverterViewModel.factory())
                        ConverterScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.WEATHER) {
                        val vm: WeatherViewModel = viewModel(factory = WeatherViewModel.factory(container))
                        WeatherScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.TASKS) {
                        val vm: TasksViewModel = viewModel(factory = TasksViewModel.factory(container))
                        TasksScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.CLOCK) {
                        val vm: ClockViewModel = viewModel(factory = ClockViewModel.factory(app, container))
                        ClockScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable(NexusRoutes.AI_ASSISTANT) {
                        val vm: AiAssistantViewModel = viewModel(factory = AiAssistantViewModel.factory(app, container))
                        AiAssistantScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
