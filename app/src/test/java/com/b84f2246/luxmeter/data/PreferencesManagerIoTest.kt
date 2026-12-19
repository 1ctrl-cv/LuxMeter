package com.b84f2246.luxmeter.data

import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class PreferencesManagerIoTest {

    @Test
    fun ioExceptionDuringRead_fallsBackToEmptyPreferences() = runBlocking {
        val brokenSettings = flow<Preferences> { throw IOException("corrupted settings file") }

        val recovered = brokenSettings.withIoFallback().first()

        assertTrue(recovered.asMap().isEmpty())
    }

    @Test
    fun nonIoException_isNotSwallowed() = runBlocking {
        val failure = IllegalStateException("programming error")
        val brokenSettings = flow<Preferences> { throw failure }

        try {
            brokenSettings.withIoFallback().first()
            fail("IllegalStateException should be rethrown")
        } catch (caught: IllegalStateException) {
            assertSame(failure, caught)
        }
    }
}
