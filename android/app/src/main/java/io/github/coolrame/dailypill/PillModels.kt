package io.github.coolrame.dailypill

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PillStatus(
    val ok: Boolean,
    val date: String,
    val taken: Boolean,
    val time: String,
    val period: String,
    val clock: String,
    val koTime: String,
    val text: String,
    val streak: Int
) {
    /** 서버가 내려준 한국어 표시 시각 (예: "오후 5:09"). 비어 있으면 조합해서 만든다. */
    val displayTime: String
        get() = when {
            koTime.isNotBlank() -> koTime
            period.isNotBlank() || clock.isNotBlank() -> (period + " " + clock).trim()
            else -> time
        }
}

object PillOps {
    private val SEOUL: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

    fun todaySeoul(): String = dateFormat().format(Date())

    /** Asia/Seoul 기준 현재 시각을 "HH:mm|오전/오후|h:mm" 형태로 돌려준다. */
    fun nowSeoul(): String {
        val cal = Calendar.getInstance(SEOUL)
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val mm = String.format(Locale.US, "%02d", m)
        val time = String.format(Locale.US, "%02d:%s", h, mm)
        val period = if (h < 12) "오전" else "오후"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$time|$period|$h12:$mm"
    }

    fun notTaken(date: String = todaySeoul()): PillStatus = PillStatus(
        ok = true,
        date = date,
        taken = false,
        time = "",
        period = "",
        clock = "",
        koTime = "",
        text = "",
        streak = 0
    )

    fun optimisticTake(prev: PillStatus?): PillStatus {
        val base = prev ?: notTaken()
        val parts = nowSeoul().split("|")
        val time = parts.getOrElse(0) { "" }
        val period = parts.getOrElse(1) { "" }
        val clock = parts.getOrElse(2) { "" }
        return base.copy(
            ok = true,
            date = todaySeoul(),
            taken = true,
            time = time,
            period = period,
            clock = clock,
            koTime = "$period $clock".trim(),
            streak = base.streak
        )
    }

    fun optimisticUndo(prev: PillStatus?): PillStatus {
        val base = prev ?: notTaken()
        return base.copy(
            ok = true,
            date = todaySeoul(),
            taken = false,
            time = "",
            period = "",
            clock = "",
            koTime = ""
        )
    }

    private fun dateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = SEOUL }
}
