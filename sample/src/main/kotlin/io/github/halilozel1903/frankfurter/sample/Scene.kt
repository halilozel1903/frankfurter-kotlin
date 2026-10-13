package io.github.halilozel1903.frankfurter.sample

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import io.github.halilozel1903.frankfurter.compose.LoadState
import kotlinx.coroutines.delay

/**
 * README screenshot scenes, opened with `--es scene <id>`. Each scene loads LIVE rates from Frankfurter, exactly
 * like a normal launch (no cache, no recorded data). [ReportScene] logs `SCENE_READY <id>` once the live data is
 * on screen, or `SCENE_FAILED <id>: <reason>` when it could not be loaded; `scripts/screenshots.sh` waits for the
 * first and fails the CI run on the second, so an error screen never ends up in the README.
 */
enum class Scene(val id: String) {
    /** 100 EUR to Turkish lira. */
    Converter("converter"),

    /** Today's rates of one euro. */
    Rates("rates"),

    /** EUR to USD over the last 30 days. */
    Chart("chart"),

    /** The "convert to" currency picker, lira selected. */
    Picker("picker"),
    ;

    /** The screen the scene opens on. */
    val screen: Screen
        get() = when (this) {
            Converter -> Screen.Converter
            Rates -> Screen.Rates(base = "EUR")
            Chart -> Screen.Chart(from = "EUR", to = "USD")
            Picker -> Screen.Picker(target = PickerTarget.To)
        }

    /** The converter the scene starts with. */
    val converter: ConverterState get() = ConverterState(amountIndex = ConverterState.AMOUNTS.indexOf(100), from = "EUR", to = "TRY")

    companion object {
        const val TAG = "FrankfurterScene"

        fun from(id: String?): Scene? = entries.firstOrNull { it.id == id }
    }
}

/** The scene on screen, or `null` in normal use and for screens behind the top one. */
val LocalScene = staticCompositionLocalOf<Scene?> { null }

/**
 * Reports the combined load [state] of the screen to `scripts/screenshots.sh` when a scene is open. [detail] is
 * logged with the ready line, for example the date of the rates, so the CI log shows which day's live data the
 * screenshot holds.
 */
@Composable
fun ReportScene(state: LoadState<*>, detail: () -> String = { "" }) {
    val scene = LocalScene.current ?: return
    LaunchedEffect(scene, state) {
        when (state) {
            LoadState.Loading -> Unit
            is LoadState.Success -> {
                // Let layout and the list's first frame settle before the capture.
                delay(1_500)
                withFrameNanos { }
                Log.i(Scene.TAG, "SCENE_READY ${scene.id} ${detail()}".trim())
            }
            is LoadState.Failure -> Log.e(Scene.TAG, "SCENE_FAILED ${scene.id}: ${state.error.message ?: state.error::class.simpleName}")
        }
    }
}
