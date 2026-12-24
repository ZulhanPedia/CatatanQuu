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
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs
import com.zulhanpedia.catatan.quu.ui.main.MainActivity
import com.zulhanpedia.catatan.quu.util.DateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CatatanWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == ACTION_PREV_NOTE || action == ACTION_NEXT_NOTE) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val notes = CatatanDatabase.getInstance(context).noteDao().getAllNotes()
                    if (notes.isNotEmpty()) {
                        val prefs = AppPrefs(context)
                        val currentIndex = notes.indexOfFirst { it.id == prefs.widgetNoteId }
                            .let { if (it >= 0) it else 0 }
                        val nextIndex = if (action == ACTION_NEXT_NOTE) {
                            (currentIndex + 1) % notes.size
                        } else {
                            (currentIndex - 1 + notes.size) % notes.size
                        }
                        prefs.widgetNoteId = notes[nextIndex].id
                    }
                    CatatanWidgetHelper.requestRefresh(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val notes = CatatanDatabase.getInstance(context).noteDao().getAllNotes()
                val prefs = AppPrefs(context)

                val selectedIndex = if (notes.isEmpty()) {
                    -1
                } else {
                    val idx = notes.indexOfFirst { it.id == prefs.widgetNoteId }
                    if (idx >= 0) idx else 0.also { prefs.widgetNoteId = notes[0].id }
                }

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_catatan)

                    views.setTextViewText(R.id.tvWidgetTitle, context.getString(R.string.app_name))
                    views.setTextViewText(R.id.tvWidgetDate, DateHelper.formatTodayHeader())

                    // Ketuk header untuk membuka aplikasi utama
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPending = PendingIntent.getActivity(
                        context,
                        0,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.layoutWidgetHeader, openAppPending)

                    // Tombol + Catat membuka overlay tambah catatan baru di atas Home Screen
                    val addOverlayIntent = Intent(context, WidgetQuickEditActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(WidgetQuickEditActivity.EXTRA_NOTE_ID, 0L)
                    }
                    val addOverlayPending = PendingIntent.getActivity(
                        context,
                        1,
                        addOverlayIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnWidgetAdd, addOverlayPending)
                    views.setOnClickPendingIntent(R.id.layoutWidgetEmpty, addOverlayPending)

                    if (notes.isEmpty() || selectedIndex < 0) {
                        views.setViewVisibility(R.id.layoutWidgetEmpty, View.VISIBLE)
                        views.setViewVisibility(R.id.layoutWidgetNote, View.GONE)
                        views.setViewVisibility(R.id.btnWidgetEdit, View.GONE)
                    } else {
                        val note = notes[selectedIndex]
                        views.setViewVisibility(R.id.layoutWidgetEmpty, View.GONE)
                        views.setViewVisibility(R.id.layoutWidgetNote, View.VISIBLE)
                        views.setViewVisibility(R.id.btnWidgetEdit, View.VISIBLE)

                        val pinPrefix = if (note.isPinned) "[Pin] " else ""
                        views.setTextViewText(R.id.tvWidgetNoteTitle, pinPrefix + note.title)
                        views.setTextViewText(
                            R.id.tvWidgetNoteMeta,
                            DateHelper.formatShort(note.day, note.month, note.year)
                        )
                        views.setTextViewText(R.id.tvWidgetNoteBody, note.getWidgetBodyText())

                        // Ketuk tombol Edit atau area isi catatan untuk membuka overlay edit cepat
                        val editOverlayIntent = Intent(context, WidgetQuickEditActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(WidgetQuickEditActivity.EXTRA_NOTE_ID, note.id)
                        }
                        val editOverlayPending = PendingIntent.getActivity(
                            context,
                            20 + appWidgetId,
                            editOverlayIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.btnWidgetEdit, editOverlayPending)
                        views.setOnClickPendingIntent(R.id.layoutWidgetNote, editOverlayPending)

                        // Navigasi ganti catatan jika jumlah > 1
                        if (notes.size > 1) {
                            views.setViewVisibility(R.id.layoutWidgetPager, View.VISIBLE)
                            views.setTextViewText(R.id.tvWidgetCounter, "${selectedIndex + 1}/${notes.size}")
                            views.setOnClickPendingIntent(
                                R.id.btnWidgetPrev,
                                broadcastIntent(context, ACTION_PREV_NOTE, 100 + appWidgetId)
                            )
                            views.setOnClickPendingIntent(
                                R.id.btnWidgetNext,
                                broadcastIntent(context, ACTION_NEXT_NOTE, 200 + appWidgetId)
                            )
                        } else {
                            views.setViewVisibility(R.id.layoutWidgetPager, View.GONE)
                        }
                    }

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun broadcastIntent(context: Context, actionName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, CatatanWidgetProvider::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_PREV_NOTE = "com.zulhanpedia.catatan.quu.ACTION_WIDGET_PREV"
        const val ACTION_NEXT_NOTE = "com.zulhanpedia.catatan.quu.ACTION_WIDGET_NEXT"
    }
}
