package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

object NexusRoutes {
    const val HOME = "home"
    const val TOOLS = "tools"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"

    const val CALCULATOR = "tool_calculator"
    const val NOTES = "tool_notes"
    const val CONVERTER = "tool_converter"
    const val WEATHER = "tool_weather"
    const val TASKS = "tool_tasks"
    const val CLOCK = "tool_clock"
    const val AI_ASSISTANT = "tool_ai"
}

enum class NexusTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val route: String,
    val category: String,
    val icon: ImageVector,
    val outlinedIcon: ImageVector,
    val accentHex: Long,
    val tintHex: Long,
    val isOnlineTool: Boolean = false
) {
    CALCULATOR(
        id = "calculator",
        title = "Calculator",
        subtitle = "Fast math & history",
        route = NexusRoutes.CALCULATOR,
        category = "Compute",
        icon = Icons.Rounded.Calculate,
        outlinedIcon = Icons.Outlined.Calculate,
        accentHex = 0xFF2557D6,
        tintHex = 0xFFEDF2FF
    ),
    NOTES(
        id = "notes",
        title = "Notes",
        subtitle = "Auto-saving local notes",
        route = NexusRoutes.NOTES,
        category = "Organize",
        icon = Icons.Rounded.Description,
        outlinedIcon = Icons.Outlined.Description,
        accentHex = 0xFF0F766E,
        tintHex = 0xFFEAF7F5
    ),
    CONVERTER(
        id = "converter",
        title = "Converter",
        subtitle = "Units & measurements",
        route = NexusRoutes.CONVERTER,
        category = "Compute",
        icon = Icons.Rounded.SwapHoriz,
        outlinedIcon = Icons.Outlined.SwapHoriz,
        accentHex = 0xFF6D28D9,
        tintHex = 0xFFF3EEFF
    ),
    WEATHER(
        id = "weather",
        title = "Weather",
        subtitle = "Live local conditions",
        route = NexusRoutes.WEATHER,
        category = "Live",
        icon = Icons.Rounded.WbSunny,
        outlinedIcon = Icons.Outlined.WbSunny,
        accentHex = 0xFFB45309,
        tintHex = 0xFFFEF5E7,
        isOnlineTool = true
    ),
    TASKS(
        id = "tasks",
        title = "Tasks",
        subtitle = "Deadlines & reminders",
        route = NexusRoutes.TASKS,
        category = "Organize",
        icon = Icons.Rounded.CheckCircle,
        outlinedIcon = Icons.Outlined.CheckCircle,
        accentHex = 0xFF15803D,
        tintHex = 0xFFECF8F0
    ),
    CLOCK(
        id = "clock",
        title = "Clock",
        subtitle = "Timer, stopwatch, alarms",
        route = NexusRoutes.CLOCK,
        category = "Time",
        icon = Icons.Rounded.Schedule,
        outlinedIcon = Icons.Outlined.Schedule,
        accentHex = 0xFF334155,
        tintHex = 0xFFF1F5F9
    ),
    AI_ASSISTANT(
        id = "ai",
        title = "AI Assistant",
        subtitle = "Ask anything with AI",
        route = NexusRoutes.AI_ASSISTANT,
        category = "Intelligence",
        icon = Icons.Rounded.AutoAwesome,
        outlinedIcon = Icons.Outlined.AutoAwesome,
        accentHex = 0xFF1D4ED8,
        tintHex = 0xFFEBF1FF,
        isOnlineTool = true
    );

    companion object {
        fun fromId(id: String): NexusTool? = entries.firstOrNull { it.id == id }
    }
}
