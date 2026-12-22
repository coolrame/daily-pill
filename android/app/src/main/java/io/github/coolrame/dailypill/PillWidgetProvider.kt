package io.github.coolrame.dailypill

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class PillWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                updateAll(ctx)
                if (PillPrefs(ctx).token.isNotBlank()) {
                    val gen = generation.get()
                    runAsync { syncAndRender(ctx, ACTION_STATUS, gen) }
                }
            }
            ACTION_TAKE -> {
                undoArmedUntil = 0L
                val gen = generation.incrementAndGet()
                runAsync { handleMutation(ctx, "take", gen) }
            }
            ACTION_UNDO -> {
                val now = System.currentTimeMillis()
                if (now > undoArmedUntil) {
                    // 실수 방지: 첫 탭은 안내만 표시, 1.5초 안에 한 번 더 누르면 실제 취소!
                    undoArmedUntil = now + UNDO_DOUBLE_TAP_WINDOW_MS
                    updateAll(ctx)
                    val armedToken = undoArmedUntil
                    mainHandler.postDelayed({
                        if (undoArmedUntil == armedToken) {
                            undoArmedUntil = 0L
                            updateAll(ctx)
                        }
                    }, UNDO_DOUBLE_TAP_WINDOW_MS + 80L)
                } else {
                    undoArmedUntil = 0L
                    val gen = generation.incrementAndGet()
                    runAsync { handleMutation(ctx, "undo", gen) }
                }
            }
            ACTION_REFRESH -> {
                val gen = generation.get()
                runAsync { syncAndRender(ctx, ACTION_STATUS, gen) }
            }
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
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleMutation(ctx: Context, action: String, gen: Long) {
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
            if (generation.get() == gen) {
                prefs.save(fresh)
                updateAll(ctx)
            }
        } catch (e: Exception) {
            if (generation.get() == gen) {
                val msg = e.message ?: "네트워크 오류"
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(ctx, "시트 동기화 실패: $msg", Toast.LENGTH_SHORT).show()
                }
                // 일시적 오류라면 사용자가 방금 누른 화면 상태를 억지로 되돌리지 않고 유지한다.
                updateAll(ctx)
            }
        }
    }

    private fun syncAndRender(ctx: Context, action: String, gen: Long) {
        val prefs = PillPrefs(ctx)
        val token = prefs.token
        if (token.isBlank()) {
            updateAll(ctx)
            return
        }
        try {
            val fresh = PillApi.call(prefs.baseUrl, token, action)
            // 그 사이에 사용자가 더 최신 take/undo를 눌렀다면 오래된 status로 덮어쓰지 않는다!
            if (generation.get() == gen) {
                prefs.save(fresh)
                updateAll(ctx)
            }
        } catch (_: Exception) {
            updateAll(ctx)
        }
    }

    companion object {
        const val ACTION_TAKE = "io.github.coolrame.dailypill.ACTION_TAKE"
        const val ACTION_UNDO = "io.github.coolrame.dailypill.ACTION_UNDO"
        const val ACTION_REFRESH = "io.github.coolrame.dailypill.ACTION_REFRESH"
        private const val ACTION_STATUS = "status"
        private const val UNDO_DOUBLE_TAP_WINDOW_MS = 1500L

        private val executor = Executors.newSingleThreadExecutor()
        private val mainHandler = Handler(Looper.getMainLooper())
        private val generation = AtomicLong(0L)
        @Volatile private var undoArmedUntil = 0L

        fun updateAll(context: Context) {
            val ctx = context.applicationContext
            val manager = AppWidgetManager.getInstance(ctx)
            val ids = manager.getAppWidgetIds(ComponentName(ctx, PillWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val prefs = PillPrefs(ctx)
            val armed = System.currentTimeMillis() <= undoArmedUntil
            val views = PillViews.build(ctx, prefs.loadToday(), prefs.token.isNotBlank(), armed)
            for (id in ids) manager.updateAppWidget(id, views)
        }
    }
}
