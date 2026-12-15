package site.hammerlimbo.zerobars

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import site.hammerlimbo.zerobars.core.ai.AiRouter
import site.hammerlimbo.zerobars.core.ai.CloudBudget
import site.hammerlimbo.zerobars.core.connectivity.Connectivity
import site.hammerlimbo.zerobars.core.prefs.Prefs
import site.hammerlimbo.zerobars.core.trip.TripStore
import site.hammerlimbo.zerobars.core.ai.AskEngine
import site.hammerlimbo.zerobars.core.geo.LocationSource
import site.hammerlimbo.zerobars.core.journal.Journal

/** Manual dependency wiring: one instance of each shared service for the whole app. */
class AppContainer(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init { site.hammerlimbo.zerobars.core.emergency.EmergencyNumbers.load(context) }
    val connectivity = Connectivity(context, scope)
    val prefs = Prefs(context)
    val budget = CloudBudget(context)
    val ai = AiRouter(context, budget).also { it.preview = prefs.previewModel }

    val trips = TripStore(context)
    val location = LocationSource(context)

    /**
     * The trip in use: the one picked last, else the first trip the person saved. The bundled sample trail is used only
     * once someone opens it, so a fresh install never names a trail the person isn't on (in an SOS text, for one).
     */
    val activeTrip: kotlinx.coroutines.flow.StateFlow<site.hammerlimbo.zerobars.core.trip.SavedTrip?> =
        kotlinx.coroutines.flow.combine(trips.trips, prefs.activeTrip) { list, id ->
            list.firstOrNull { it.pack.tripId == id }
                ?: list.firstOrNull { it.pack.tripId !in site.hammerlimbo.zerobars.feature.trail.SAMPLE_TRIPS }
        }
            .stateIn(scope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)
    val planner by lazy { site.hammerlimbo.zerobars.core.plan.Planner(ai, trips.packsDir) }
    val journal = Journal(context)
    val asker = AskEngine(ai)
    val sos = site.hammerlimbo.zerobars.core.sos.SosDrafter(ai)
    val triageTree by lazy { site.hammerlimbo.zerobars.core.triage.TriageTreeLoader.load(context) }
    val triageRouter by lazy { site.hammerlimbo.zerobars.core.triage.TriageRouter(ai, triageTree) }

    /** Assistant mode: chats and memory on the phone, and the engine that answers them. */
    val assistantStore = site.hammerlimbo.zerobars.feature.assistant.AssistantStore(context)
    val manuals = site.hammerlimbo.zerobars.feature.field.ManualStore(context)
    val guides by lazy { site.hammerlimbo.zerobars.feature.disaster.GuideLoader.load(context) }
    val assistant by lazy { site.hammerlimbo.zerobars.feature.assistant.AssistantEngine(context, this, assistantStore) }

    /** What the last triage found, handed to the SOS draft ("ankle, can't walk"). Kept in memory only. */
    val triageHandoff = kotlinx.coroutines.flow.MutableStateFlow<TriageHandoff?>(null)

    /** Load saved trip packs (the demo pack is copied in from the APK on first run). */
    fun loadTrips() {
        scope.launch {
            trips.load(); journal.load(); assistantStore.load()
            launch { runCatching { manuals.load() } }
            // Anything still waiting from a trip goes out as soon as there is a network.
            val waiting = assistantStore.chats.value.any { ch -> ch.messages.any { it.recheckState == "queued" } } ||
                assistantStore.tasks.value.any { it.state == "waiting" }
            if (waiting || journal.entries.value.any { it.recheckState == "queued" }) site.hammerlimbo.zerobars.core.recheck.Recheck.schedule(context)
        }
    }

    /** Check for the on-device model (each time the app comes to the front), download it if the phone can have it, and warm it up. */
    fun prepareAi() { scope.launch { ai.prepare() } }

    /** Which country the person is in now, and so which emergency number to show. Worked out each time it is read. */
    val emergencyLocator by lazy {
        site.hammerlimbo.zerobars.core.emergency.EmergencyNumbers.load(context)
        site.hammerlimbo.zerobars.core.emergency.EmergencyLocator(context, location) { activeTrip.value }
    }
    val emergency: site.hammerlimbo.zerobars.core.emergency.LocalEmergency get() = emergencyLocator.current()
    val emergencyNumber: String get() = emergency.number
}

data class TriageHandoff(val what: String, val conditions: List<String>, val atMillis: Long)
