package com.ketabjoo.app.api

import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.LibraryRef
import com.ketabjoo.app.model.PlaceScan
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** جستجوی سراسری: بررسی موازی با هم‌زمانی محدود و مرتب‌سازی جاهایی که کتاب را دارند */
class LocatorTest {

    private fun lib(vararg ids: String) = ids.map { LibraryRef(it, "کتابخانه $it") }
    private fun place(id: String, name: String = id, vararg libs: String) = PlaceScan(DropdownItem(id, name), lib(*libs))

    @Test
    fun mapConcurrent_runsAtMostLimitAtOnce_andKeepsTheInputOrder() = runBlocking {
        val running = AtomicInteger()
        var peak = 0
        val results = mapConcurrent((1..9).toList(), limit = 3) { i ->
            val now = running.incrementAndGet()
            peak = maxOf(peak, now)
            delay(20)
            running.decrementAndGet()
            i * 10
        }

        assertEquals((1..9).map { it * 10 }, results)
        assertTrue("peak concurrency was $peak", peak <= 3)
    }

    @Test
    fun mapConcurrent_aFailingItemBecomesNull_andDoesNotStopTheOthers() = runBlocking {
        val results = mapConcurrent(listOf("a", "b", "c"), limit = 1) { id ->
            if (id == "b") throw IllegalStateException("network") else id.uppercase()
        }

        assertEquals(listOf("A", null, "C"), results)
        assertNull(results[1])
    }

    @Test
    fun mapConcurrent_reportsProgressOncePerItem() = runBlocking {
        val done = AtomicInteger()
        mapConcurrent(listOf(1, 2, 3, 4), limit = 2, onDone = { done.incrementAndGet() }) { delay(5); it }

        assertEquals(4, done.get())
    }

    @Test
    fun mapConcurrent_cancellationStopsTheWholeBatch() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val finished = AtomicInteger()
        val job = launch {
            mapConcurrent((1..6).toList(), limit = 6) { started.incrementAndGet(); gate.await(); finished.incrementAndGet(); it }
        }
        delay(100)                       // همه‌ی شش مورد شروع کرده و پشت دروازه منتظرند
        job.cancel()
        gate.complete(Unit)
        job.join()

        assertEquals(6, started.get())
        assertEquals(0, finished.get())  // با لغو، هیچ‌کدام تا انتها نرسید
    }

    @Test
    fun rankScans_putsTheMostLibrariesFirst_thenAlphabetically_andDropsEmpty() {
        val scans = listOf(
            place("1", "یزد", "a"),
            place("2", "شیراز", "a", "b", "c"),
            place("3", "تبریز", "a", "b"),
            place("4", "خالی"),
            PlaceScan(DropdownItem("5", "خراب"), null),
            place("6", "بوشهر", "a", "b"),
        )

        val ranked = rankScans(scans)

        // پرکتابخانه‌ترین اول؛ هم‌تعدادها به ترتیب الفبای فارسی (ب قبل از ت)
        assertEquals(listOf("2", "6", "3", "1"), ranked.map { it.place.id })
    }

    @Test
    fun rankScans_canPinOnePlaceToTheTop() {
        val scans = listOf(place("1", "تهران", "a", "b", "c"), place("2", "قم", "a"))

        assertEquals(listOf("2", "1"), rankScans(scans, preferredId = "2").map { it.place.id })
    }

    @Test
    fun rankScans_withNothingFound_givesAnEmptyList() {
        assertTrue(rankScans(listOf(place("1", "خالی"), PlaceScan(DropdownItem("2", "خراب"), null))).isEmpty())
    }
}
