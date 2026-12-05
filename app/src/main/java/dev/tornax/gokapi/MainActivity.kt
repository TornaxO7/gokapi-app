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

/** Login state while the app decides which start screen to show. */
private enum class LoginState {
    NotLoggedIn,
    LoggingIn,
    LoggedIn,
}

class MainActivity : ComponentActivity() {

    private val container get() = (application as GokapiApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)

        setContent {
            GokapiTheme {
                var loginState by remember { mutableStateOf(LoginState.LoggingIn) }
                LaunchedEffect(Unit) {
                    val restored = container.repository.value != null || container.restoreSession()
                    loginState = if (restored) LoginState.LoggedIn else LoginState.NotLoggedIn
                }
                Box(Modifier.fillMaxSize().background(Gk.colors.bg)) {
                    when (loginState) {
                        LoginState.LoggingIn -> Unit
                        LoginState.LoggedIn -> GokapiNavHost(loggedIn = true)
                        LoginState.NotLoggedIn -> GokapiNavHost(loggedIn = false)
                    }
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
