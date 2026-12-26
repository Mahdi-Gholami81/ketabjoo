package com.ketabjoo.app.api

import com.ketabjoo.app.model.PlaceScan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.text.Collator
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** مرتب‌سازی الفبایی فارسی نام مکان‌ها و کتابخانه‌ها */
val PERSIAN_ORDER: Comparator<String> = run {
    val collator = Collator.getInstance(Locale("fa", "IR"))
    Comparator { a, b -> collator.compare(a, b) }
}

/**
 * [block] را برای هر مورد اجرا می‌کند، حداکثر [limit] تا هم‌زمان.
 * ترتیب خروجی مثل ورودی است و خطای هر مورد فقط خودش را null می‌کند (بقیه ادامه می‌دهند).
 * [onDone] بعد از پایان هر مورد (موفق یا ناموفق) صدا زده می‌شود — برای نشان دادن پیشرفت.
 */
suspend fun <T, R> mapConcurrent(
    items: List<T>,
    limit: Int = 3,
    onDone: (() -> Unit)? = null,
    block: suspend (T) -> R,
): List<R?> = coroutineScope {
    val gate = Semaphore(limit.coerceAtLeast(1))
    items.map { item ->
        async {
            gate.withPermit {
                val result = try {
                    block(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                onDone?.invoke()
                result
            }
        }
    }.awaitAll()
}

/**
 * مکان‌هایی که کتاب را دارند، از پرکتابخانه‌ترین به کمترین؛ هم‌تعداد‌ها به ترتیب الفبا.
 * مکان [preferredId] (اگر در میان باشد) همیشه اول است.
 */
fun rankScans(scans: List<PlaceScan>, preferredId: String? = null): List<PlaceScan> {
    val byName = compareBy<PlaceScan, String>(PERSIAN_ORDER) { it.place.name }
    val byCount = compareByDescending<PlaceScan> { it.count }.then(byName)
    return scans.filter { !it.failed && it.count > 0 }
        .sortedWith(compareBy<PlaceScan> { it.place.id != preferredId }.then(byCount))
}
