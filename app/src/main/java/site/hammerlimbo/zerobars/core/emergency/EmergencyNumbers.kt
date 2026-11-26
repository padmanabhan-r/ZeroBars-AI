package site.hammerlimbo.zerobars.core.emergency

/**
 * Emergency numbers from a table in code, never from a model. Keyed by ISO country code; 112 works on GSM phones in
 * most countries and is the fallback.
 */
object EmergencyNumbers {
    private val table = mapOf(
        "CA" to "911", "US" to "911", "MX" to "911",
        "IN" to "112", "GB" to "999", "IE" to "112", "AU" to "000", "NZ" to "111",
        "JP" to "119", "ZA" to "112", "BR" to "190", "AR" to "911", "CL" to "131",
        "NP" to "100", "PK" to "1122", "LK" to "119", "SG" to "995", "MY" to "999", "HK" to "999",
        "CH" to "112", "NO" to "112", "IS" to "112",
    )

    fun forCountry(iso: String?): String = table[iso?.uppercase()] ?: "112"
}
