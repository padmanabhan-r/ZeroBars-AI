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
        if (BuildConfig.APP_CHECK_DEBUG) {
            appCheck.getAppCheckToken(false)
                .addOnSuccessListener { Log.i("ZeroBarsAppCheck", "App Check token issued") }
                .addOnFailureListener { Log.w("ZeroBarsAppCheck", "App Check token refused: ${it.message}") }
        }
    }
}
