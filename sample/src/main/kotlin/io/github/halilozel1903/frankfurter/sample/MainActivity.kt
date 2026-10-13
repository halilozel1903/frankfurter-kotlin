package io.github.halilozel1903.frankfurter.sample

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.cache.CachePolicy
import io.ktor.client.engine.okhttp.OkHttp

/**
 * A currency converter for Wear OS on frankfurter-kotlin, with live rates from api.frankfurter.dev.
 *
 * `scripts/screenshots.sh` starts it with `--es scene <scene>` to open one screen (see [Scene]). Scenes load live
 * data like a normal launch, without a cache, and the script fails when one cannot load:
 *
 * - `converter`: 100 EUR in Turkish lira
 * - `rates`: what one euro buys today, with the change since the day before
 * - `chart`: EUR to USD over the last 30 days
 * - `picker`: the "convert to" currency picker
 */
class MainActivity : ComponentActivity() {

    private val engine = OkHttp.create()
    private lateinit var client: FrankfurterClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scene = Scene.from(intent.getStringExtra(EXTRA_SCENE))
        client = FrankfurterClient {
            engine = this@MainActivity.engine
            if (scene != null) {
                // Screenshots show what Frankfurter answers right now: no cache, no stale fallback.
                cache = null
                cachePolicy = CachePolicy.NetworkOnly
                retries = 3
            }
        }
        if (scene != null) {
            // Keeps the watch from dimming into ambient mode while screenshots are taken.
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        setContent {
            MaterialTheme(colorScheme = FrankfurterColors) {
                // The scaffold paints the theme background and shows the time at the top of every screen.
                AppScaffold {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        FrankfurterApp(client, scene)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        client.close()
        engine.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SCENE = "scene"
    }
}
