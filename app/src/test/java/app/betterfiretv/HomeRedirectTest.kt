package app.betterfiretv

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.betterfiretv.service.HomeRedirect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class HomeRedirectTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before fun reset() {
        ctx.getSharedPreferences("home_redirect", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun detectsOnlyAmazonHomeActivity() {
        assertTrue(HomeRedirect.isHomeActivity("com.amazon.tv.launcher.ui.HomeActivity_vNext"))
        assertFalse(HomeRedirect.isHomeActivity("com.amazon.tv.launcher.ui.SearchActivity"))
        assertFalse(HomeRedirect.isHomeActivity("android.widget.FrameLayout"))
    }

    @Test fun backsOffWhenLauncherNeverAppears() {
        repeat(3) { assertTrue(HomeRedirect.shouldRedirect(ctx)) }
        assertFalse("4th attempt within 20s must back off", HomeRedirect.shouldRedirect(ctx))
        assertTrue(HomeRedirect.isBypassed(ctx))
        assertTrue(HomeRedirect.consumeBackedOff(ctx))
        assertFalse(HomeRedirect.consumeBackedOff(ctx))
    }

    @Test fun successfulShowResetsGuard() {
        repeat(10) {
            assertTrue(HomeRedirect.shouldRedirect(ctx))
            HomeRedirect.onLauncherShown(ctx)
        }
        assertFalse(HomeRedirect.isBypassed(ctx))
    }

    @Test fun attemptsOutsideWindowDontCount() {
        repeat(2) { HomeRedirect.shouldRedirect(ctx) }
        ShadowSystemClock.advanceBy(Duration.ofSeconds(25))
        repeat(3) { assertTrue(HomeRedirect.shouldRedirect(ctx)) }
    }

    @Test fun manualBypassExpires() {
        HomeRedirect.bypass(ctx, 1000)
        assertTrue(HomeRedirect.isBypassed(ctx))
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        assertFalse(HomeRedirect.isBypassed(ctx))
    }
}
