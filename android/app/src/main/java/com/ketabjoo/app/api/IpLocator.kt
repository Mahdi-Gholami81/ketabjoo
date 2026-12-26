package com.ketabjoo.app.api

import com.ketabjoo.app.data.IpPlace
import com.ketabjoo.app.data.parseIpApi
import com.ketabjoo.app.data.parseIpWho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * تشخیص مکان از روی اینترنت (IP) — بدون هیچ اجازه‌ای از کاربر. دو سرویس عمومی پشت‌سرهم و
 * هر کدام که اول جواب داد. هیچ‌کدام جواب نداد → تهی (مکان همان می‌ماند که بود).
 * مهلت هر درخواست کوتاه است و در پس‌زمینه اجرا می‌شود؛ هیچ‌وقت رابط را نگه نمی‌دارد.
 */
object IpLocator {

    private const val TIMEOUT_SECONDS = 4L

    /** جدا از کلاینتِ سامانه: بدون کوکی، بدون مهلت‌های بلند */
    private val client = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(TIMEOUT_SECONDS + 1, TimeUnit.SECONDS)
        .build()

    private class Service(val url: String, val parse: (String) -> IpPlace?)

    /** ترتیب مهم است: اول HTTPS؛ دومی فقط HTTP دارد */
    private val services = listOf(
        Service("https://ipwho.is/?fields=success,country_code,region,city", ::parseIpWho),
        Service("http://ip-api.com/json/?fields=status,countryCode,regionName,city", ::parseIpApi),
    )

    /** جایی که این اتصال از آنجا می‌آید؛ null یعنی هیچ سرویسی جواب نداد */
    suspend fun probe(): IpPlace? = withContext(Dispatchers.IO) {
        for (service in services) {
            val place = runCatching { fetch(service) }.getOrNull()
            if (place != null) return@withContext place
        }
        null
    }

    private fun fetch(service: Service): IpPlace? {
        val request = Request.Builder()
            .url(service.url)
            .header("User-Agent", "Ketabjoo/1.3 (Android)")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body?.string()?.trim().orEmpty()
            if (body.isEmpty()) throw IOException("empty body")
            return service.parse(body)
        }
    }
}
