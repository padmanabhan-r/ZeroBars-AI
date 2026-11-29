package site.hammerlimbo.zerobars.core.eval

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import site.hammerlimbo.zerobars.core.geo.Measure
import site.hammerlimbo.zerobars.feature.assistant.AssistantEngine
import site.hammerlimbo.zerobars.feature.assistant.ChatMode
import site.hammerlimbo.zerobars.feature.assistant.ModePack
import site.hammerlimbo.zerobars.feature.assistant.Tool
import site.hammerlimbo.zerobars.feature.field.SeaPack
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The fixed context of held-out set 2's chat cases, so every case reads the same facts on every phone and every night:
 * one moment, one country, the demo destination pack, one sea forecast and the sample manual. The texts are made by the
 * app's own code from these parts; only the parts are fixed here.
 */
object HeldoutContext {
    const val FILE = "heldout2.json"

    /** Saturday 28 November 2026, 10:00 in India, for every chat case. */
    val NOW: ZonedDateTime = ZonedDateTime.of(2026, 11, 28, 10, 0, 0, 0, ZoneId.of("Asia/Kolkata"))

    /** The person is in India: the local emergency number comes from the app's table for this country. */
    const val COUNTRY_ISO = "IN"

    /** Flight mode's demo destination pack (the one in the store screenshots). */
    val FLIGHT_PACK = ModePack(
        "Flight to London",
        "Time zone: Europe/London (UTC+0)\nMoney: pound sterling; cards almost everywhere\nPower: type G plugs, 230 V",
        madeMillis = 0,
    )

    /** Field work's sea forecast: three days as Open-Meteo returns them, saved at 05:30 before leaving harbour. */
    private const val SEA = """{"daily":{"time":["2026-11-28","2026-11-29","2026-11-30"],
        "wave_height_max":[1.2,2.8,4.3],"wave_direction_dominant":[270,225,200],"wave_period_max":[7.4,9.0,11.2]}}"""
    private const val AIR = """{"daily":{"time":["2026-11-28","2026-11-29","2026-11-30"],
        "wind_speed_10m_max":[18.0,40.0,70.0],"wind_gusts_10m_max":[30.0,65.0,95.0],"wind_direction_10m_dominant":[260,230,210]}}"""
    const val SEA_SAVED_AT = "28 Nov 05:30"

    /** The sea pack text, in kilometres and km/h whatever the phone is set to. */
    fun seaPack(): ModePack {
        val was = Measure.imperial
        Measure.imperial = false
        return try {
            val days = SeaPack.parse(Json.parseToJsonElement(SEA).jsonObject, Json.parseToJsonElement(AIR).jsonObject)
            ModePack("Sea forecast", SeaPack.text(days, SEA_SAVED_AT), madeMillis = 0)
        } finally { Measure.imperial = was }
    }

    /** What the mode carries offline, for these fixed parts: the same text the app builds for a real person. */
    fun pack(mode: ChatMode, number: String, country: String, manualDigests: String): String = AssistantEngine.packText(
        imperial = false, number = number, country = country,
        modePack = when (mode) { ChatMode.Flight -> FLIGHT_PACK; ChatMode.Field -> seaPack(); else -> null },
        manualDigests = if (mode == ChatMode.Field) manualDigests else "",
    )

    /**
     * Tools that really run in a test: no side effects, no network, and nothing read from the phone's live state.
     * Any other tool (timer, flashlight, memory, landing queue, weather, web, clock, GPS, battery, the saved trip)
     * ends the case at the model's call, which is then what the case checks.
     */
    val RUNS = setOf(Tool.Calculate, Tool.Convert, Tool.Triage, Tool.Sos, Tool.StatusText, Tool.OpenGuide, Tool.Manual)

    /** The chat modes a case kind runs in. */
    val CHAT_KINDS = mapOf("assistant" to ChatMode.Assistant, "flight" to ChatMode.Flight, "disaster" to ChatMode.Disaster, "field" to ChatMode.Field)
    val KINDS = CHAT_KINDS.keys + setOf("trail", "triage")
}
