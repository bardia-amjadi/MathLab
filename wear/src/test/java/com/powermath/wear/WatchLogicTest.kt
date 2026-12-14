package com.powermath.wear

import org.junit.Assert.fail
import org.junit.Test

class WatchLogicTest {
    @Test
    fun allChecksPass() {
        val failures = WatchSuite.runAll().filter { it.error != null }
        if (failures.isNotEmpty()) fail(failures.joinToString("\n") { "${it.name}: ${it.error}" })
    }
}
