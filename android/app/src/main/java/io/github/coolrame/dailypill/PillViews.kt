package io.github.coolrame.dailypill

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

object PillViews {

    fun build(
        context: Context,
        status: PillStatus?,
        hasToken: Boolean,
        undoArmed: Boolean = false
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pill)

        if (!hasToken) {
            views.setImageViewResource(R.id.widgetImage, R.drawable.pill_capsule)
            views.setTextViewText(R.id.widgetTitle, context.getString(R.string.widget_title))
            views.setTextViewText(R.id.widgetSubtitle, context.getString(R.string.widget_need_token))
            views.setViewVisibility(R.id.widgetTime, View.GONE)
            views.setViewVisibility(R.id.widgetStreak, View.GONE)
            views.setViewVisibility(R.id.btnRefresh, View.GONE)
            views.setViewVisibility(R.id.btnUndo, View.GONE)
            views.setOnClickPendingIntent(R.id.widgetRoot, openAppIntent(context))
            return views
        }

        val taken = status != null && status.taken

        if (taken && status != null) {
            views.setImageViewResource(R.id.widgetImage, R.drawable.pill_done)
            views.setTextViewText(R.id.widgetTitle, context.getString(R.string.widget_title_done))
            views.setTextViewText(R.id.widgetTime, status.displayTime)
            views.setViewVisibility(R.id.widgetTime, View.VISIBLE)
            views.setViewVisibility(R.id.widgetSubtitle, View.GONE)
            if (undoArmed) {
                views.setTextViewText(R.id.widgetStreak, "한 번 더 톡 → 취소")
                views.setViewVisibility(R.id.widgetStreak, View.VISIBLE)
            } else if (status.streak > 0) {
                views.setTextViewText(
                    R.id.widgetStreak,
                    context.getString(R.string.widget_streak, status.streak)
                )
                views.setViewVisibility(R.id.widgetStreak, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widgetStreak, View.GONE)
            }
            views.setViewVisibility(R.id.btnRefresh, View.VISIBLE)
            views.setViewVisibility(R.id.btnUndo, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.btnRefresh,
                broadcastIntent(context, PillWidgetProvider.ACTION_REFRESH, 2)
            )
            views.setOnClickPendingIntent(
                R.id.btnUndo,
                broadcastIntent(context, PillWidgetProvider.ACTION_UNDO, 3)
            )
            // 완료 상태에서 카드/메달리온을 눌러도 바로 토글(취소)되어 위젯이 직관적으로 반응한다.
            views.setOnClickPendingIntent(
                R.id.widgetRoot,
                broadcastIntent(context, PillWidgetProvider.ACTION_UNDO, 4)
            )
        } else {
            views.setImageViewResource(R.id.widgetImage, R.drawable.pill_capsule)
            views.setTextViewText(R.id.widgetTitle, context.getString(R.string.widget_title))
            views.setTextViewText(R.id.widgetSubtitle, context.getString(R.string.widget_subtitle))
            views.setViewVisibility(R.id.widgetSubtitle, View.VISIBLE)
            views.setViewVisibility(R.id.widgetTime, View.GONE)
            views.setViewVisibility(R.id.widgetStreak, View.GONE)
            views.setViewVisibility(R.id.btnRefresh, View.VISIBLE)
            views.setViewVisibility(R.id.btnUndo, View.GONE)
            views.setOnClickPendingIntent(
                R.id.btnRefresh,
                broadcastIntent(context, PillWidgetProvider.ACTION_REFRESH, 2)
            )
            views.setOnClickPendingIntent(
                R.id.widgetRoot,
                broadcastIntent(context, PillWidgetProvider.ACTION_TAKE, 1)
            )
        }

        return views
    }

    private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, PillWidgetProvider::class.java).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 100, intent, flags)
    }
}
