package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.loadPrivacyPolicyHtml
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaPrivacyPolicyTest {

    @Test
    fun `privacy policy is packaged in the app and follows the theme`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val light = loadPrivacyPolicyHtml(context, darkTheme = false)
        assertTrue(light.contains("Política de privacidad"))
        assertFalse(light.contains("<html data-theme"))

        assertTrue(loadPrivacyPolicyHtml(context, darkTheme = true).contains("<html data-theme=\"dark\" lang=\"es\">"))
    }
}
