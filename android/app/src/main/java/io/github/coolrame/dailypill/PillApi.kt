package io.github.coolrame.dailypill

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object PillApi {

    private const val MAX_REDIRECTS = 6
    private const val TIMEOUT_MS = 20000

    /**
     * Apps Script Web App은 302로 script.googleusercontent.com으로 리다이렉트되므로
     * 수동 추적 + 일시적 타임아웃 시 1회 자동 재시도.
     */
    @Throws(IOException::class)
    fun call(baseUrl: String, token: String, action: String): PillStatus {
        var lastError: IOException? = null
        for (attempt in 0..1) {
            try {
                return callOnce(baseUrl, token, action)
            } catch (e: IOException) {
                lastError = e
                if (attempt == 0) {
                    try { Thread.sleep(600) } catch (_: InterruptedException) {}
                }
            }
        }
        throw lastError ?: IOException("네트워크 오류")
    }

    @Throws(IOException::class)
    private fun callOnce(baseUrl: String, token: String, action: String): PillStatus {
        val separator = if (baseUrl.contains("?")) "&" else "?"
        val encodedToken = URLEncoder.encode(token, "UTF-8")
        var url = URL(
            baseUrl + separator + "t=" + encodedToken + "&action=" + action +
                "&_=" + System.currentTimeMillis()
        )
        var hop = 0

        while (true) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "DailyPillWidget/1.0 (Android)")
            }
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                    code == HttpURLConnection.HTTP_MOVED_TEMP ||
                    code == HttpURLConnection.HTTP_SEE_OTHER ||
                    code == 307 || code == 308
                ) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || hop >= MAX_REDIRECTS) {
                        throw IOException("리다이렉트를 따라갈 수 없어요 (HTTP $code)")
                    }
                    val next = URL(url, location)
                    if (next.protocol != "https" && next.protocol != "http") {
                        throw IOException("지원하지 않는 주소예요")
                    }
                    url = next
                    hop++
                    continue
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                conn.disconnect()
                if (code !in 200..299) throw IOException("HTTP $code")
                return parse(body)
            } catch (e: IOException) {
                conn.disconnect()
                throw e
            } catch (e: Exception) {
                conn.disconnect()
                throw IOException(e.message ?: "네트워크 오류", e)
            }
        }
    }

    @Throws(IOException::class)
    private fun parse(body: String): PillStatus {
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            throw IOException("응답을 해석할 수 없어요")
        }
        if (!json.optBoolean("ok", false)) {
            val message = json.optString("error", "")
            throw IOException(if (message.isBlank()) "동기화 오류" else message)
        }
        return PillStatus(
            ok = true,
            date = json.optString("date", ""),
            taken = json.optBoolean("taken", false),
            time = json.optString("time", ""),
            period = json.optString("period", ""),
            clock = json.optString("clock", ""),
            koTime = json.optString("koTime", ""),
            text = json.optString("text", ""),
            streak = json.optInt("streak", 0)
        )
    }
}
