package com.ketabjoo.app.api

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * بررسی بروزرسانی: آخرین Release ریپوی گیت‌هاب را می‌خواند و با نسخه‌ی فعلی مقایسه می‌کند.
 * ریپو باید Public باشد تا بدون توکن کار کند.
 */
object GithubUpdater {

    const val REPO_OWNER = "Mahdi-Gholami81"
    const val REPO_NAME = "ketabjoo"

    val releasePageUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    data class UpdateInfo(val latestVersion: String, val releaseUrl: String)

    fun checkForUpdate(currentVersion: String): UpdateInfo? {
        return try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Ketabjoo")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val obj = JSONObject(resp.body?.string() ?: return null)
                val tag = obj.optString("tag_name", "").removePrefix("v").trim()
                val url = obj.optString("html_url", releasePageUrl)
                if (tag.isNotEmpty() && isNewer(tag, currentVersion)) {
                    UpdateInfo(latestVersion = tag, releaseUrl = url)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null // چک بروزرسانی هیچ‌وقت نباید اپ را دچار خطا کند
        }
    }
}

/** آیا [latest] از [current] جدیدتر است؟ مقایسه‌ی عددی بخش به بخش؛ «1.10» از «1.9» جدیدتر است */
internal fun isNewer(latest: String, current: String): Boolean {
    val l = latest.split(".").map { it.toIntOrNull() ?: 0 }
    val c = current.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(l.size, c.size)) {
        val lv = l.getOrElse(i) { 0 }
        val cv = c.getOrElse(i) { 0 }
        if (lv > cv) return true
        if (lv < cv) return false
    }
    return false
}
