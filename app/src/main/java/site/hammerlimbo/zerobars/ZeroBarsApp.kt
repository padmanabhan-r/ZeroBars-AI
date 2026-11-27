package site.hammerlimbo.zerobars

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class ZeroBarsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        installAppCheck()
    }

    /** App Check guards every cloud call. It must be installed before anything calls Firebase AI Logic. */
    private fun installAppCheck() {
        if (FirebaseApp.getApps(this).isEmpty()) return // built without google-services.json: no cloud AI
        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.installAppCheckProviderFactory(
            if (BuildConfig.APP_CHECK_DEBUG) DebugAppCheckProviderFactory.getInstance()
            else PlayIntegrityAppCheckProviderFactory.getInstance(),
        )
        refreshAppCheck()
    }

    /** Asks for a token now, so Developer details can show whether this copy passes App Check, and why not. */
    fun refreshAppCheck() {
        if (FirebaseApp.getApps(this).isEmpty()) return
        val provider = if (BuildConfig.APP_CHECK_DEBUG) "debug provider" else "Play Integrity"
        AppCheckStatus.state.value = "Checking ($provider)…"
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
            .addOnSuccessListener {
                AppCheckStatus.state.value = "Passed ($provider)"
                Log.i("ZeroBarsAppCheck", "App Check token issued")
            }
            .addOnFailureListener {
                AppCheckStatus.state.value = "Refused ($provider): ${it.message?.take(240)}"
                Log.w("ZeroBarsAppCheck", "App Check token refused: ${it.message}")
            }
    }
}

/** Prefs from any composable (the drawer's units switch). */
fun prefsOf(ctx: android.content.Context) = (ctx.applicationContext as ZeroBarsApp).container.prefs

/** The last App Check result, in words, for Developer details. */
object AppCheckStatus { val state = kotlinx.coroutines.flow.MutableStateFlow("Not checked yet") }
