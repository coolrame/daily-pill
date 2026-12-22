package io.github.coolrame.dailypill

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

class PillWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                // 캐시된 상태로 즉시 그리고(자정이 지났으면 자동으로 "아직 안 먹음"), 서버와 동기화한다.
                updateAll(ctx)
                if (PillPrefs(ctx).token.isNotBlank()) {
                    runAsync { syncAndRender(ctx, ACTION_STATUS) }
                }
            }
            ACTION_TAKE, ACTION_UNDO -> {
                val action = if (intent.action == ACTION_TAKE) "take" else "undo"
                runAsync { handleMutation(ctx, action) }
            }
            ACTION_REFRESH -> runAsync { syncAndRender(ctx, ACTION_STATUS) }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED -> updateAll(ctx)
            else -> super.onReceive(context, intent)
        }
    }

    /** onReceive가 끝나도 네트워크 동기화가 이어지도록 goAsync로 시간을 벌어 둔다. */
    private fun runAsync(block: () -> Unit) {
        val pending = goAsync()
        executor.execute {
            try {
                block()
            } catch (_: Throwable) {
                // 실패해도 캐시된 상태를 그대로 보여준다.
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleMutation(ctx: Context, action: String) {
        val prefs = PillPrefs(ctx)
        val token = prefs.token
        if (token.isBlank()) {
            updateAll(ctx)
            return
        }
        val prev = prefs.loadToday() ?: PillOps.notTaken()
        val optimistic =
            if (action == "take") PillOps.optimisticTake(prev) else PillOps.optimisticUndo(prev)
        prefs.save(optimistic)
        updateAll(ctx)
        try {
            val fresh = PillApi.call(prefs.baseUrl, token, action)
            prefs.save(fresh)
        } catch (_: Exception) {
            prefs.save(prev)
        }
        updateAll(ctx)
    }

    private fun syncAndRender(ctx: Context, action: String) {
        val prefs = PillPrefs(ctx)
        val token = prefs.token
        if (token.isBlank()) {
            updateAll(ctx)
            return
        }
        try {
            val fresh = PillApi.call(prefs.baseUrl, token, action)
            prefs.save(fresh)
        } catch (_: Exception) {
            // 오프라인이면 캐시 유지
        }
        updateAll(ctx)
    }

    companion object {
        const val ACTION_TAKE = "io.github.coolrame.dailypill.ACTION_TAKE"
        const val ACTION_UNDO = "io.github.coolrame.dailypill.ACTION_UNDO"
        const val ACTION_REFRESH = "io.github.coolrame.dailypill.ACTION_REFRESH"
        private const val ACTION_STATUS = "status"

        private val executor = Executors.newSingleThreadExecutor()

        fun updateAll(context: Context) {
            val ctx = context.applicationContext
            val manager = AppWidgetManager.getInstance(ctx)
            val ids = manager.getAppWidgetIds(ComponentName(ctx, PillWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val prefs = PillPrefs(ctx)
            val views = PillViews.build(ctx, prefs.loadToday(), prefs.token.isNotBlank())
            for (id in ids) manager.updateAppWidget(id, views)
        }
    }
}
