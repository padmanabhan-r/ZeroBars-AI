package site.hammerlimbo.zerobars.core.emergency

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmergencyNumbersTest {
    @Test fun everyCountryHasItsOwnNumberAndUnknownFallsBackTo112() {
        EmergencyNumbers.load(ApplicationProvider.getApplicationContext())
        // Cross-checked against official sources .
        mapOf("CA" to "911", "US" to "911", "IN" to "112", "GB" to "999", "AU" to "000", "NZ" to "111", "JP" to "119",
            "DE" to "112", "BR" to "192", "CN" to "120", "AE" to "998", "SG" to "995", "ZA" to "10177", "MX" to "911")
            .forEach { (iso, n) -> assertEquals(iso, n, EmergencyNumbers.forCountry(iso)) }
        assertEquals("000", EmergencyNumbers.forCountry("au")) // leading zeros kept, case ignored
        assertEquals("112", EmergencyNumbers.forCountry("ZZ"))
        assertEquals("112", EmergencyNumbers.forCountry(null))
        assertTrue((EmergencyNumbers.country("NA")?.fire) == null) // no fire number listed: still loads
    }
}
