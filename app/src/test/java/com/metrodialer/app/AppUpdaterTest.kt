package com.metrodialer.app

import com.metrodialer.app.util.AppUpdater
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun newerSemanticVersionsReturnTrue() {
        assertTrue(AppUpdater.isNewerVersion("v1.3.0", "1.2.1"))
        assertTrue(AppUpdater.isNewerVersion("1.10.0", "1.9.5"))
        assertTrue(AppUpdater.isNewerVersion("2.0.0", "1.99.99"))
        assertTrue(AppUpdater.isNewerVersion("v1.3.1", "v1.3.0"))
    }

    @Test
    fun equalOrOlderVersionsReturnFalse() {
        assertFalse(AppUpdater.isNewerVersion("v1.3.0", "1.3.0"))
        assertFalse(AppUpdater.isNewerVersion("1.2.1", "1.3.0"))
        assertFalse(AppUpdater.isNewerVersion("1.2.0", "1.2.1"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
    }
}
