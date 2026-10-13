package io.github.halilozel1903.frankfurter.sample

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.wear.compose.material3.SwipeToDismissBox
import io.github.halilozel1903.frankfurter.Currencies
import io.github.halilozel1903.frankfurter.FrankfurterClient

/**
 * The app: a back stack of [Screen]s starting at the converter (or at the [scene]'s screen). Swiping right or the
 * back button goes back; the screen behind stays visible during the swipe.
 */
@Composable
fun FrankfurterApp(client: FrankfurterClient, scene: Scene?) {
    val converter = rememberSaveable(saver = ConverterState.Saver) {
        scene?.converter ?: ConverterState(amountIndex = ConverterState.AMOUNTS.indexOf(100), from = "EUR", to = "USD")
    }
    val stack = rememberBackStack(scene?.screen ?: Screen.Converter)
    val top = stack.last()
    val behind = stack.getOrNull(stack.lastIndex - 1)
    BackHandler(enabled = stack.size > 1) { stack.pop() }
    SwipeToDismissBox(
        onDismissed = { stack.pop() },
        backgroundKey = behind?.key ?: "none",
        contentKey = top.key,
        userSwipeEnabled = stack.size > 1,
    ) { isBackground ->
        if (isBackground) {
            // Only the top screen reports to the screenshot script.
            if (behind != null) {
                CompositionLocalProvider(LocalScene provides null) {
                    ScreenContent(behind, client, converter, stack)
                }
            }
        } else {
            CompositionLocalProvider(LocalScene provides scene?.takeIf { it.screen == top }) {
                ScreenContent(top, client, converter, stack)
            }
        }
    }
}

@Composable
private fun ScreenContent(screen: Screen, client: FrankfurterClient, converter: ConverterState, stack: SnapshotStateList<Screen>) {
    when (screen) {
        Screen.Converter -> ConverterScreen(
            client = client,
            state = converter,
            names = Currencies.known,
            onPick = { stack.add(Screen.Picker(it)) },
            onOpen = { stack.add(it) },
        )
        is Screen.Rates -> RatesScreen(client, screen.base, onOpen = { stack.add(it) })
        is Screen.Chart -> ChartScreen(client, screen.from, screen.to)
        is Screen.Picker -> PickerScreen(
            client = client,
            target = screen.target,
            selected = converter.selected(screen.target),
            onPicked = { code ->
                converter.set(screen.target, code)
                stack.pop()
            },
        )
    }
}

private fun SnapshotStateList<Screen>.pop() {
    if (size > 1) removeAt(lastIndex)
}
