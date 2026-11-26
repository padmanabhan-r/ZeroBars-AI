package site.hammerlimbo.zerobars

import android.content.Context
import android.telephony.TelephonyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import site.hammerlimbo.zerobars.core.connectivity.Connectivity
import site.hammerlimbo.zerobars.core.emergency.EmergencyNumbers
import site.hammerlimbo.zerobars.core.prefs.Prefs

/** Manual dependency wiring: one instance of each shared service for the whole app. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val connectivity = Connectivity(context, scope)
    val prefs = Prefs(context)

    /** The local emergency number, from the SIM's or network's country, falling back to the locale. */
    val emergencyNumber: String = run {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val iso = tm?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: context.resources.configuration.locales[0].country
        EmergencyNumbers.forCountry(iso)
    }
}
