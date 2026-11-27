package site.hammerlimbo.zerobars.core.plan

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import site.hammerlimbo.zerobars.core.ai.AiRouter
import site.hammerlimbo.zerobars.core.ai.CloudBudget
import site.hammerlimbo.zerobars.core.trip.LatLon
import java.io.File

/** Live: Trails near me in Burnaby against the real servers. Run with LIVE_PLAN=1. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NearbyLiveTest {
    @Test fun burnaby() = runBlocking {
        assumeTrue(System.getenv("LIVE_PLAN") == "1")
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val planner = Planner(AiRouter(ctx, CloudBudget(ctx)), File(ctx.cacheDir, "packs"))
        val t0 = System.currentTimeMillis()
        val area = planner.reverse(LatLon(49.25, -122.98))
        val data = planner.loadArea(area)
        println("area=${area.name} ${area.countryIso} trails=${data.trails.size} in ${(System.currentTimeMillis() - t0) / 1000}s: " +
            data.trails.take(8).joinToString { it.name })
    }
}
