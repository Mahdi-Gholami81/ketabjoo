package com.ketabjoo.app.api

import com.ketabjoo.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * بررسی بروزرسانی: آخرین Release ریپوی گیت‌هاب را می‌خواند و با نسخه‌ی فعلی مقایسه می‌کند.
 * ریپو باید Public باشد تا بدون توکن کار کند.
 */
object GithubUpdater {

    const val REPO_OWNER = "Mahdi-Gholami81"
    const val REPO_NAME = "ketabjoo"

    val repoUrl = "https://github.com/$REPO_OWNER/$REPO_NAME"
    val issuesUrl = "$repoUrl/issues"
    val releasesUrl = "$repoUrl/releases"
    val releasePageUrl = "$releasesUrl/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** یک Release منتشرشده: نسخه بدون «v»، عنوان و آدرس صفحه‌اش */
    data class Release(val version: String, val name: String, val url: String)

    /** نتیجه‌ی بررسی بروزرسانی که به کاربر نشان داده می‌شود */
    sealed interface UpdateCheck {
        data object Checking : UpdateCheck
        data class UpToDate(val latest: Release) : UpdateCheck
        data class Available(val latest: Release) : UpdateCheck
        data object Failed : UpdateCheck
    }

    /** آخرین Release را می‌خواند؛ بدون اینترنت یا اگر گیت‌هاب جواب ندهد استثنا می‌دهد */
    fun fetchLatestRelease(): Release {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Ketabjoo")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IOException("empty body")
            val obj = JSONObject(body)
            val tag = obj.optString("tag_name", "").removePrefix("v").trim()
            if (tag.isEmpty()) throw IOException("no tag_name")
            return Release(
                version = tag,
                name = obj.optString("name", "").trim().ifEmpty { tag },
                url = obj.optString("html_url", "").trim().ifEmpty { releasePageUrl }
            )
        }
    }

    /** آخرین ریلیز را با نسخه‌ی نصب‌شده می‌سنجد */
    fun check(): UpdateCheck {
        val latest = fetchLatestRelease()
        return if (isNewer(latest.version, BuildConfig.VERSION_NAME)) UpdateCheck.Available(latest) else UpdateCheck.UpToDate(latest)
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
