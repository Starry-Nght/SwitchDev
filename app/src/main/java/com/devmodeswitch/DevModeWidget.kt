package com.devmodeswitch

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast

class DevModeWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            when (val result = DevModeManager.toggle(context)) {
                is ToggleResult.Success -> Unit
                is ToggleResult.Failure -> {
                    updateAll(context)
                    Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.devmodeswitch.ACTION_TOGGLE"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DevModeWidget::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_dev_mode)
            when (DevModeManager.readState(context)) {
                DevModeState.On -> {
                    views.setImageViewResource(R.id.widget_icon, R.drawable.ic_dev_on)
                    views.setTextViewText(R.id.widget_status, context.getString(R.string.status_on))
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_on)
                }
                DevModeState.Off -> {
                    views.setImageViewResource(R.id.widget_icon, R.drawable.ic_dev_off)
                    views.setTextViewText(R.id.widget_status, context.getString(R.string.status_off))
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_off)
                }
                DevModeState.MissingPermission -> {
                    views.setImageViewResource(R.id.widget_icon, R.drawable.ic_dev_locked)
                    views.setTextViewText(R.id.widget_status, context.getString(R.string.status_no_perm))
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_warn)
                }
            }

            val toggleIntent = Intent(context, DevModeWidget::class.java).apply {
                action = ACTION_TOGGLE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
