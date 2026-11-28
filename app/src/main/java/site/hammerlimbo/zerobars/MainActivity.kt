package site.hammerlimbo.zerobars

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import site.hammerlimbo.zerobars.core.design.ZeroBarsTheme
import site.hammerlimbo.zerobars.nav.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ZeroBarsApp).container
        container.prepareAi()
        container.loadTrips()
        if (savedInstanceState == null) pendingOpen.value = intent?.getStringExtra(EXTRA_OPEN)
        setContent { ZeroBarsTheme { AppRoot(container, showIntro = savedInstanceState == null) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_OPEN)?.let { pendingOpen.value = it }
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_ASK = "ask"
        /** A screen a notification asked to open; the app root navigates there and clears it. */
        val pendingOpen = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    }
}
