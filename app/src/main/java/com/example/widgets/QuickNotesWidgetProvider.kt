package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.NexusDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Lightweight Android home screen widget displaying latest saved note and pending task count.
 */
class QuickNotesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = NexusDatabase.create(context)
                val latestNotes = runCatching { db.noteDao().observeAllNotes().first() }.getOrDefault(emptyList())
                val pendingCount = runCatching { db.taskDao().observePendingCount().first() }.getOrDefault(0)
                val summary = if (latestNotes.isEmpty()) {
                    "No notes yet. $pendingCount pending task${if (pendingCount == 1) "" else "s"}."
                } else {
                    val top = latestNotes.first()
                    val snippet = top.title.ifBlank { top.content.take(60).ifBlank { "Untitled Note" } }
                    "Latest: $snippet\n$pendingCount pending task${if (pendingCount == 1) "" else "s"}"
                }

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_quick_notes)
                    views.setTextViewText(R.id.widget_summary, summary)
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        putExtra("nexus_route", "tool_notes")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val pi = PendingIntent.getActivity(
                        context,
                        widgetId,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pi)
                    views.setOnClickPendingIntent(R.id.widget_action, pi)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, QuickNotesWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                val intent = Intent(context, QuickNotesWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
