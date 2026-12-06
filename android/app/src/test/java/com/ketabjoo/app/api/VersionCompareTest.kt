package com.ketabjoo.app.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** مقایسه‌ی نسخه‌ی نصب‌شده با آخرین تگ ریلیز */
class VersionCompareTest {

    @Test
    fun newerVersionIsDetected_forEverySegment() {
        assertTrue(isNewer("1.1.0", "1.0"))     // نسخه‌ی نصب‌شده‌ی v1.0.0 در اپ «1.0» است
        assertTrue(isNewer("1.0.1", "1.0.0"))
        assertTrue(isNewer("2.0", "1.9.9"))
    }

    @Test
    fun sameOrOlderVersionIsNotAnUpdate() {
        assertFalse(isNewer("1.0.0", "1.0"))
        assertFalse(isNewer("1.0", "1.0.1"))
        assertFalse(isNewer("1.2.3", "1.2.3"))
    }

    @Test
    fun segmentsAreComparedAsNumbers() {
        assertFalse(isNewer("1.9", "1.10"))
        assertTrue(isNewer("1.10", "1.9"))
    }

    @Test
    fun nonNumericSegmentsCountAsZero() {
        assertTrue(isNewer("1.0", "beta"))
        assertFalse(isNewer("x", ""))
    }
}
