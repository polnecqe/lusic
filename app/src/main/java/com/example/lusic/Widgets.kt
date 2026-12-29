package com.example.lusic

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.media3.common.Player

object Widgets {
    const val ACTION_TOGGLE = "com.example.lusic.WIDGET_TOGGLE"
    const val ACTION_NEXT = "com.example.lusic.WIDGET_NEXT"
    const val ACTION_PREVIOUS = "com.example.lusic.WIDGET_PREVIOUS"

    fun update(context: Context, player: Player?) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, LusicWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.lusic_widget)
        val item = player?.currentMediaItem
        views.setTextViewText(R.id.widget_title,
            item?.mediaMetadata?.title?.toString() ?: context.getString(R.string.app_name))
        views.setTextViewText(R.id.widget_artist, item?.mediaMetadata?.artist?.toString().orEmpty())
        views.setImageViewResource(R.id.widget_toggle,
            if (player?.isPlaying == true) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        views.setOnClickPendingIntent(R.id.widget_toggle, actionPending(context, ACTION_TOGGLE, 1))
        views.setOnClickPendingIntent(R.id.widget_next, actionPending(context, ACTION_NEXT, 2))
        views.setOnClickPendingIntent(R.id.widget_previous, actionPending(context, ACTION_PREVIOUS, 3))
        views.setOnClickPendingIntent(R.id.widget_open, openIntent(context))
        manager.updateAppWidget(ids, views)
    }

    private fun actionPending(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LusicWidgetProvider::class.java).setAction(action)
        return PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class LusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Widgets.update(context, null)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Widgets.ACTION_TOGGLE, Widgets.ACTION_NEXT, Widgets.ACTION_PREVIOUS -> {
                context.startActivity(Intent(context, MainActivity::class.java)
                    .setAction(intent.action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
        }
    }
}
