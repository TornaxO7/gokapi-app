package dev.tornax.gokapi

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import dev.tornax.gokapi.ui.GokapiNavHost
import dev.tornax.gokapi.ui.theme.Gk
import dev.tornax.gokapi.ui.theme.GokapiTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as GokapiApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)

        setContent {
            GokapiTheme {
                // null = still reading saved credentials
                var loggedIn by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(Unit) {
                    loggedIn = container.repository.value != null || container.restoreSession()
                }
                Box(Modifier.fillMaxSize().background(Gk.colors.bg)) {
                    loggedIn?.let { GokapiNavHost(loggedIn = it) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return
        container.pendingShare.value = uri
    }
}
