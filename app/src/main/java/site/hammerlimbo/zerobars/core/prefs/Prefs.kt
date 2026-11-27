package site.hammerlimbo.zerobars.core.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Small local settings. Nothing here leaves the phone. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("zerobars", Context.MODE_PRIVATE)

    private val _notify = MutableStateFlow(Mode.entries.filter { sp.getBoolean("notify_${it.name}", false) }.toSet())
    /** Coming-soon modes the person asked to hear about. Stored only on this phone. */
    val notifyModes: StateFlow<Set<Mode>> = _notify

    fun toggleNotify(mode: Mode) {
        val on = mode !in _notify.value
        sp.edit().putBoolean("notify_${mode.name}", on).apply()
        _notify.value = if (on) _notify.value + mode else _notify.value - mode
    }

    /** Use the PREVIEW on-device model option (the newer Nano) instead of STABLE. Developer details only. */
    var previewModel: Boolean
        get() = sp.getBoolean("preview_model", false)
        set(v) { sp.edit().putBoolean("preview_model", v).apply() }

    /** The number an SOS text goes to. Stored only on this phone. */
    var sosNumber: String
        get() = sp.getString("sos_number", "").orEmpty()
        set(v) { sp.edit().putString("sos_number", v).apply() }

    private val _active = MutableStateFlow(sp.getString("active_trip", null))
    /** The trip in use. Null means the first saved trip. */
    val activeTrip: StateFlow<String?> = _active

    fun setActiveTrip(id: String) { sp.edit().putString("active_trip", id).apply(); _active.value = id }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    private val _imperial = MutableStateFlow(
        if (sp.contains("imperial")) sp.getBoolean("imperial", false)
        else site.hammerlimbo.zerobars.core.geo.Measure.defaultImperial(context.resources.configuration.locales[0].country),
    ).also { site.hammerlimbo.zerobars.core.geo.Measure.imperial = it.value }
    /** Miles, feet and °F instead of kilometres, metres and °C. Defaults to what the phone's region uses. */
    val imperial: StateFlow<Boolean> = _imperial

    fun setImperial(on: Boolean) {
        sp.edit().putBoolean("imperial", on).apply()
        site.hammerlimbo.zerobars.core.geo.Measure.imperial = on
        _imperial.value = on
    }

    /** Who the "I'm safe" text goes to. Stored only on this phone. */
    var statusNumbers: String
        get() = sp.getString("status_numbers", "").orEmpty()
        set(v) { sp.edit().putString("status_numbers", v).apply() }

    /** The mode picked last; Assistant is the default (Paddy, 27 Nov). */
    var homeTab: String
        get() = sp.getString("home_tab", "assistant").orEmpty()
        set(v) { sp.edit().putString("home_tab", v).apply() }

    private val _model = MutableStateFlow(
        runCatching { ModelChoice.valueOf(sp.getString("assistant_model", "Auto")!!) }.getOrDefault(ModelChoice.Auto),
    )
    /** Which model the assistant uses: picked automatically, or fixed by the person. */
    val assistantModel: StateFlow<ModelChoice> = _model

    fun setAssistantModel(c: ModelChoice) { sp.edit().putString("assistant_model", c.name).apply(); _model.value = c }

    enum class ModelChoice { Auto, Cloud, Device }

    enum class Mode(val title: String) { Flight("Flight"), Disaster("Disaster"), RemoteWork("Field work") }
}
