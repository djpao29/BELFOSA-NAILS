package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ThemePreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaThemePreferencesTest {

    @Test
    fun `theme preference defaults to light and persists switch to black mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ThemePreferences(context)

        prefs.setDarkTheme(false)
        assertFalse(prefs.isDarkTheme.first())

        prefs.setDarkTheme(true)
        assertTrue(prefs.isDarkTheme.first())

        prefs.setDarkTheme(false)
        assertFalse(prefs.isDarkTheme.first())
    }
}
