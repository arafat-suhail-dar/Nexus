package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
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

    // New Ecosystem Hubs
    const val PRODUCTIVITY = "tool_productivity"
    const val ADV_CALCULATORS = "tool_adv_calculators"
    const val FILE_MANAGER = "tool_files"
    const val INTERNET_TOOLS = "tool_internet"
    const val DEVICE_INFO = "tool_device_info"
    const val EDUCATION = "tool_education"
    const val SECURITY = "tool_security"
    const val MEDIA_CREATIVE = "tool_media"
    const val EVERYDAY = "tool_everyday"
    const val ANALYTICS = "tool_analytics"
    const val HELP_CENTER = "tool_help"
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
    PRODUCTIVITY(
        id = "productivity",
        title = "Productivity",
        subtitle = "Habits, focus timer, goals, journal",
        route = NexusRoutes.PRODUCTIVITY,
        category = "Organize",
        icon = Icons.Rounded.TrackChanges,
        outlinedIcon = Icons.Outlined.TrackChanges,
        accentHex = 0xFF0F766E,
        tintHex = 0xFFEAF7F5
    ),
    TASKS(
        id = "tasks",
        title = "Tasks & Calendar",
        subtitle = "Subtasks, repeats & views",
        route = NexusRoutes.TASKS,
        category = "Organize",
        icon = Icons.Rounded.CheckCircle,
        outlinedIcon = Icons.Outlined.CheckCircle,
        accentHex = 0xFF15803D,
        tintHex = 0xFFECF8F0
    ),
    NOTES(
        id = "notes",
        title = "Notes",
        subtitle = "Auto-saving notes & markdown",
        route = NexusRoutes.NOTES,
        category = "Organize",
        icon = Icons.Rounded.Description,
        outlinedIcon = Icons.Outlined.Description,
        accentHex = 0xFF0D9488,
        tintHex = 0xFFE6F8F6
    ),
    CALCULATOR(
        id = "calculator",
        title = "Calculator",
        subtitle = "Scientific math & history",
        route = NexusRoutes.CALCULATOR,
        category = "Compute",
        icon = Icons.Rounded.Calculate,
        outlinedIcon = Icons.Outlined.Calculate,
        accentHex = 0xFF2557D6,
        tintHex = 0xFFEDF2FF
    ),
    ADV_CALCULATORS(
        id = "adv_calculators",
        title = "Smart Calculators",
        subtitle = "EMI, GST, age, date, bases",
        route = NexusRoutes.ADV_CALCULATORS,
        category = "Compute",
        icon = Icons.Rounded.Calculate,
        outlinedIcon = Icons.Outlined.Calculate,
        accentHex = 0xFF1E40AF,
        tintHex = 0xFFEBF0FF
    ),
    CONVERTER(
        id = "converter",
        title = "Converter",
        subtitle = "Units, cooking & clothing",
        route = NexusRoutes.CONVERTER,
        category = "Compute",
        icon = Icons.Rounded.SwapHoriz,
        outlinedIcon = Icons.Outlined.SwapHoriz,
        accentHex = 0xFF6D28D9,
        tintHex = 0xFFF3EEFF
    ),
    FILE_MANAGER(
        id = "files",
        title = "File Manager",
        subtitle = "SAF browser, PDF, ZIP, duplicates",
        route = NexusRoutes.FILE_MANAGER,
        category = "System",
        icon = Icons.Rounded.Folder,
        outlinedIcon = Icons.Outlined.Folder,
        accentHex = 0xFFCA8A04,
        tintHex = 0xFFFEF9E7
    ),
    INTERNET_TOOLS(
        id = "internet",
        title = "Internet & Dev",
        subtitle = "Speed, ping, DNS, QR, JSON",
        route = NexusRoutes.INTERNET_TOOLS,
        category = "System",
        icon = Icons.Rounded.Language,
        outlinedIcon = Icons.Outlined.Language,
        accentHex = 0xFF0284C7,
        tintHex = 0xFFE8F5FC
    ),
    DEVICE_INFO(
        id = "device_info",
        title = "Device Info",
        subtitle = "Battery, RAM, sensors, apps",
        route = NexusRoutes.DEVICE_INFO,
        category = "System",
        icon = Icons.Rounded.Devices,
        outlinedIcon = Icons.Outlined.Devices,
        accentHex = 0xFF475569,
        tintHex = 0xFFF1F5F9
    ),
    WEATHER(
        id = "weather",
        title = "Weather",
        subtitle = "7-day, hourly, AQI & alerts",
        route = NexusRoutes.WEATHER,
        category = "Live",
        icon = Icons.Rounded.WbSunny,
        outlinedIcon = Icons.Outlined.WbSunny,
        accentHex = 0xFFB45309,
        tintHex = 0xFFFEF5E7,
        isOnlineTool = true
    ),
    EDUCATION(
        id = "education",
        title = "Education",
        subtitle = "Formulas, elements, flashcards",
        route = NexusRoutes.EDUCATION,
        category = "Learn",
        icon = Icons.Rounded.School,
        outlinedIcon = Icons.Outlined.School,
        accentHex = 0xFF7C3AED,
        tintHex = 0xFFF3EEFF
    ),
    MEDIA_CREATIVE(
        id = "media",
        title = "Media & Color",
        subtitle = "Colors, ASCII, images, canvas",
        route = NexusRoutes.MEDIA_CREATIVE,
        category = "Create",
        icon = Icons.Rounded.Palette,
        outlinedIcon = Icons.Outlined.Palette,
        accentHex = 0xFFDB2777,
        tintHex = 0xFFFDF0F6
    ),
    EVERYDAY(
        id = "everyday",
        title = "Everyday",
        subtitle = "Checklists, countdowns, SOS",
        route = NexusRoutes.EVERYDAY,
        category = "Organize",
        icon = Icons.Rounded.Widgets,
        outlinedIcon = Icons.Outlined.Widgets,
        accentHex = 0xFF059669,
        tintHex = 0xFFECFDF5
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
    SECURITY(
        id = "security",
        title = "Security & Vault",
        subtitle = "App lock, AES notes, backup",
        route = NexusRoutes.SECURITY,
        category = "System",
        icon = Icons.Rounded.Security,
        outlinedIcon = Icons.Outlined.Security,
        accentHex = 0xFFBE123C,
        tintHex = 0xFFFDF1F3
    ),
    AI_ASSISTANT(
        id = "ai",
        title = "AI Studio",
        subtitle = "Chat, summarize, code, translate",
        route = NexusRoutes.AI_ASSISTANT,
        category = "Intelligence",
        icon = Icons.Rounded.AutoAwesome,
        outlinedIcon = Icons.Outlined.AutoAwesome,
        accentHex = 0xFF1D4ED8,
        tintHex = 0xFFEBF1FF,
        isOnlineTool = true
    ),
    ANALYTICS(
        id = "analytics",
        title = "Statistics",
        subtitle = "Tasks, focus, habits & charts",
        route = NexusRoutes.ANALYTICS,
        category = "Organize",
        icon = Icons.Rounded.Analytics,
        outlinedIcon = Icons.Outlined.Analytics,
        accentHex = 0xFF2563EB,
        tintHex = 0xFFEFF6FF
    ),
    HELP_CENTER(
        id = "help",
        title = "Help & Discover",
        subtitle = "Guides, privacy & tips",
        route = NexusRoutes.HELP_CENTER,
        category = "Learn",
        icon = Icons.Rounded.HelpOutline,
        outlinedIcon = Icons.Outlined.HelpOutline,
        accentHex = 0xFF64748B,
        tintHex = 0xFFF1F5F9
    );

    companion object {
        fun fromId(id: String): NexusTool? = entries.firstOrNull { it.id == id }
    }
}
