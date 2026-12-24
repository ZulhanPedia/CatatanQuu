package com.zulhanpedia.catatan.quu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.zulhanpedia.catatan.quu.R
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.ui.editor.NoteEditorActivity
import com.zulhanpedia.catatan.quu.ui.main.MainActivity
import com.zulhanpedia.catatan.quu.util.DateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CatatanWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val notes = CatatanDatabase.getInstance(context)
                    .noteDao()
                    .getTopNotesForWidget(limit = 2)

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_catatan)

                    views.setTextViewText(R.id.tvWidgetTitle, context.getString(R.string.app_name))
                    views.setTextViewText(R.id.tvWidgetDate, DateHelper.formatTodayHeader())

                    // Ketuk area header untuk membuka MainActivity
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPending = PendingIntent.getActivity(
                        context,
                        0,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widgetRoot, openAppPending)

                    // Tombol + Catat langsung membuka NoteEditorActivity baru
                    val addNoteIntent = Intent(context, NoteEditorActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val addNotePending = PendingIntent.getActivity(
                        context,
                        1,
                        addNoteIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnWidgetAdd, addNotePending)

                    if (notes.isEmpty()) {
                        views.setViewVisibility(R.id.layoutWidgetEmpty, View.VISIBLE)
                        views.setViewVisibility(R.id.layoutWidgetNote1, View.GONE)
                        views.setViewVisibility(R.id.layoutWidgetNote2, View.GONE)
                    } else {
                        views.setViewVisibility(R.id.layoutWidgetEmpty, View.GONE)

                        val first = notes[0]
                        views.setViewVisibility(R.id.layoutWidgetNote1, View.VISIBLE)
                        val pinPrefix1 = if (first.isPinned) "[Pin] " else ""
                        views.setTextViewText(R.id.tvWidgetNote1Title, pinPrefix1 + first.title)
                        views.setTextViewText(
                            R.id.tvWidgetNote1Meta,
                            "${first.category} · ${DateHelper.formatShort(first.day, first.month, first.year)}"
                        )
                        views.setOnClickPendingIntent(
                            R.id.layoutWidgetNote1,
                            noteClickIntent(context, first.id, 10)
                        )

                        if (notes.size >= 2) {
                            val second = notes[1]
                            views.setViewVisibility(R.id.layoutWidgetNote2, View.VISIBLE)
                            val pinPrefix2 = if (second.isPinned) "[Pin] " else ""
                            views.setTextViewText(R.id.tvWidgetNote2Title, pinPrefix2 + second.title)
                            views.setTextViewText(
                                R.id.tvWidgetNote2Meta,
                                "${second.category} · ${DateHelper.formatShort(second.day, second.month, second.year)}"
                            )
                            views.setOnClickPendingIntent(
                                R.id.layoutWidgetNote2,
                                noteClickIntent(context, second.id, 11)
                            )
                        } else {
                            views.setViewVisibility(R.id.layoutWidgetNote2, View.GONE)
                        }
                    }

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun noteClickIntent(context: Context, noteId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, NoteEditorActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
