package io.github.halilozel1903.frankfurter.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import io.github.halilozel1903.frankfurter.Currencies
import java.math.BigDecimal

/** Which side of the converter the picker sets. */
enum class PickerTarget { From, To }

/** The screens of the app. [key] identifies a screen in the saved back stack. */
sealed interface Screen {
    val key: String

    data object Converter : Screen {
        override val key: String = "converter"
    }

    data class Rates(val base: String) : Screen {
        override val key: String = "rates/$base"
    }

    data class Chart(val from: String, val to: String) : Screen {
        override val key: String = "chart/$from/$to"
    }

    data class Picker(val target: PickerTarget) : Screen {
        override val key: String = "picker/${target.name}"
    }

    companion object {
        fun fromKey(key: String): Screen? {
            val parts = key.split('/')
            return when (parts.first()) {
                "converter" -> Converter
                "rates" -> parts.getOrNull(1)?.let(::Rates)
                "chart" -> if (parts.size == 3) Chart(parts[1], parts[2]) else null
                "picker" -> parts.getOrNull(1)?.let { name -> PickerTarget.entries.firstOrNull { it.name == name } }?.let(::Picker)
                else -> null
            }
        }
    }
}

/** A back stack that survives configuration changes and process death. */
@Composable
fun rememberBackStack(start: Screen): SnapshotStateList<Screen> =
    rememberSaveable(
        saver = listSaver<SnapshotStateList<Screen>, String>(
            save = { stack -> stack.map { it.key } },
            restore = { keys -> keys.mapNotNull(Screen::fromKey).ifEmpty { listOf(start) }.toMutableStateList() },
        ),
    ) {
        mutableStateListOf<Screen>(start)
    }

/** The converter's amount (one of [AMOUNTS]) and currencies. */
class ConverterState(amountIndex: Int, from: String, to: String) {
    var amountIndex: Int by mutableIntStateOf(amountIndex.coerceIn(AMOUNTS.indices))
        private set
    var from: String by mutableStateOf(from)
    var to: String by mutableStateOf(to)

    val amount: BigDecimal get() = BigDecimal(AMOUNTS[amountIndex])
    val canDecrease: Boolean get() = amountIndex > 0
    val canIncrease: Boolean get() = amountIndex < AMOUNTS.lastIndex

    fun decrease() {
        if (canDecrease) amountIndex--
    }

    fun increase() {
        if (canIncrease) amountIndex++
    }

    fun swap() {
        val old = from
        from = to
        to = old
    }

    /** Sets one side; picking the currency of the other side swaps them. */
    fun set(target: PickerTarget, code: String) {
        when (target) {
            PickerTarget.From -> if (code == to) swap() else from = code
            PickerTarget.To -> if (code == from) swap() else to = code
        }
    }

    fun selected(target: PickerTarget): String = if (target == PickerTarget.From) from else to

    companion object {
        /** The amounts the - and + buttons step through. */
        val AMOUNTS: List<Int> = listOf(1, 5, 10, 20, 50, 100, 200, 500, 1_000, 2_000, 5_000, 10_000)

        val Saver: Saver<ConverterState, Any> = listSaver<ConverterState, String>(
            save = { listOf(it.amountIndex.toString(), it.from, it.to) },
            restore = { saved ->
                ConverterState(
                    amountIndex = saved[0].toIntOrNull() ?: AMOUNTS.indexOf(100),
                    from = saved.getOrNull(1)?.takeIf(Currencies::isValidCode) ?: Currencies.EUR,
                    to = saved.getOrNull(2)?.takeIf(Currencies::isValidCode) ?: Currencies.USD,
                )
            },
        )
    }
}
