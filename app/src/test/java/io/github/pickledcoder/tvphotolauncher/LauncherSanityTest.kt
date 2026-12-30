package io.github.pickledcoder.tvphotolauncher

import org.junit.Assert.assertEquals
import org.junit.Test

/** Phase 1 smoke test verifying package identity and test runner configuration. */
class LauncherSanityTest {
    @Test
    fun packageName_matchesExpectedApplicationId() {
        assertEquals(
            "io.github.pickledcoder.tvphotolauncher",
            MainActivity::class.java.`package`?.name,
        )
    }
}
