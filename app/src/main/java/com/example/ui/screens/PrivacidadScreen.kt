package com.example.ui.screens

import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.components.ContextualHeader
import com.example.ui.theme.LightSurface

/** Same file that is published on the web (pwa/legal), so both texts never differ. */
fun loadPrivacyPolicyHtml(context: Context, darkTheme: Boolean): String {
    val html = context.assets.open("privacidad.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
    return if (darkTheme) html.replaceFirst("<html ", "<html data-theme=\"dark\" ") else html
}

@Composable
fun PrivacidadScreen(onBack: () -> Unit) {
    val background = MaterialTheme.colorScheme.surface
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ContextualHeader(title = "Política de privacidad", onBack = onBack)
        // JavaScript stays off (WebView default) and links open in the browser or mail app.
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(background.toArgb())
                    loadDataWithBaseURL(
                        null,
                        loadPrivacyPolicyHtml(context, darkTheme = background.luminance() < 0.5f),
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            onRelease = { it.destroy() }
        )
    }
}
