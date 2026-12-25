<p align="center">
  <img src="docs/banner.svg" alt="frankfurter-kotlin: Kotlin client for the Frankfurter currency API with a Wear OS converter" width="100%">
</p>

<p align="center">
  <a href="https://github.com/halilozel1903/frankfurter-kotlin/actions/workflows/ci.yml"><img src="https://github.com/halilozel1903/frankfurter-kotlin/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://jitpack.io/#halilozel1903/frankfurter-kotlin"><img src="https://jitpack.io/v/halilozel1903/frankfurter-kotlin.svg" alt="JitPack"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Frankfurter-v1-0F4A39" alt="Frankfurter API v1">
  <img src="https://img.shields.io/badge/Ktor-3.6-087CFA?logo=ktor&logoColor=white" alt="Ktor 3.6">
  <img src="https://img.shields.io/badge/Wear%20OS-Compose%20Material%203-4285F4?logo=wearos&logoColor=white" alt="Compose for Wear OS, Material 3">
  <img src="https://img.shields.io/badge/JVM-17%2B-E76F00?logo=openjdk&logoColor=white" alt="JVM 17+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT License"></a>
</p>

**frankfurter-kotlin** is a Kotlin client for [Frankfurter](https://frankfurter.dev), the free and open source currency API with no API key: foreign exchange reference rates published by the European Central Bank for 30+ currencies, going back to 1999. It gives you `suspend` functions for the latest rates, the rates of any past day and time series, exact `BigDecimal` rates (parsed from the JSON text, never through `Double`), conversion with proper rounding to each currency's minor units, cross rates between any two currencies, money and rate formatting with the locale's separators and currency symbols, and a small cache that knows today's rates change and past ones do not.

The core is pure Kotlin/JVM (Ktor and kotlinx.serialization), so it runs on Android, Wear OS, the server and in tests. An optional Compose module adds load states, a rate line chart and currency flags, using Compose Foundation only. The sample is a **Wear OS currency converter** built with Compose for Wear OS and Material 3.

```kotlin
val frankfurter = FrankfurterClient()

val today = frankfurter.latest(base = "EUR", symbols = listOf("USD", "TRY", "GBP"))
today.date                                           // the working day of the rates
today.rates["USD"]                                   // exact BigDecimal, e.g. 1.1659
today.convert(BigDecimal("100"), from = "EUR", to = "TRY")      // Money(4871.20, TRY)
today.crossRate("USD", "TRY")                        // computed through EUR

val month = frankfurter.lastDays(30, base = "EUR", symbols = listOf("USD"))
month.change("USD")?.percent                         // e.g. -0.2054 (%)
month.low("USD"); month.high("USD")                  // RatePoint(date, rate)

MoneyFormat.format(BigDecimal("1234.5"), "EUR", Locale.GERMANY)   // "1.234,50 €"
```

## Screenshots

Captured by CI on a Wear OS emulator (large round) with **live data**: every screen loads today's rates from `api.frankfurter.dev` during the run, with no cache and no recorded responses. If Frankfurter cannot be reached or answers with an error, the screen reports it, the screenshot step fails and the old screenshots stay. JSON fixtures are used only by the unit tests.

| Converter | Rates of one euro | 30-day chart | Currency picker |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/wear-converter.png" alt="The converter on a round watch: 100 euros, the minus, swap and plus buttons, and the amount in Turkish lira with today's rate under it" width="200"> | <img src="docs/screenshots/wear-rates.png" alt="What one euro buys today in US dollars, British pounds, Turkish lira and more, each with a flag and the change since the working day before" width="200"> | <img src="docs/screenshots/wear-chart.png" alt="EUR to USD over the last 30 days: the newest rate, the change in percent, a line chart and the period's low and high" width="200"> | <img src="docs/screenshots/wear-picker.png" alt="The convert to picker with popular currencies first and the Turkish lira selected" width="200"> |

## Features

- **All of Frankfurter v1**: latest rates, the rates of a day, time series between two dates or up to today, and the currency list, each with `base`, `symbols` and `amount`. Works with `api.frankfurter.dev/v1/`, the original `api.frankfurter.app` or a self-hosted Frankfurter.
- **Exact money**: rates are `BigDecimal`s read straight from the JSON text. `Money` keeps an amount with its currency, rounds to the currency's minor units (2 for EUR, 0 for JPY) and refuses to add euros to dollars.
- **Conversion and cross rates**: convert with any `ExchangeRates`, compute USD to TRY from EUR-based rates, rebase a whole response to another currency, or call `client.convert(...)` for the direct pair rate. Half-even (banker's) rounding by default; half-up, down and up on request.
- **Time series helpers**: a rate's series for charts, cross series of any pair, change in percent, low, high and average.
- **Formatting**: money in the locale's format with its localized symbol, the narrow symbol people use at home (`₺`, `zł`, `₹`) or the ISO code; rates with enough significant digits (`1.0892`, `163.12`, `0.0061312`); percent changes with a sign.
- **Caching**: in-memory LRU by default. Today's rates stay fresh for 15 minutes, past dates for 30 days (they never change), and an expired answer is still used when the watch is offline. Plug in your own `FrankfurterCache` to keep rates across app starts.
- **Coroutines**: every call is main-safe and throws a `FrankfurterException` (`NotFound`, `InvalidRequest`, `Http`, `Network`, `Decoding`). Identical requests running at the same time share one network call.
- **Pluggable HTTP**: Ktor with the CIO engine by default; pass OkHttp, Android or Java, a `MockEngine`, a ready `HttpClient`, or replace HTTP with your own `FrankfurterTransport`.
- **Compose helpers** (optional module): `rememberLatestRates`, `rememberTimeSeries`, `rememberCurrencies`, `rememberConversion` and `rememberLoad` with `Loading`, `Success` and `Failure` states and retry; `RateChart`; `CurrencyFlag`. Foundation only, so they fit phone, tablet, TV and Wear OS apps.
- **Explicit API**, unit tested against JSON fixtures in Frankfurter's response format (no network in tests).

### API

| Frankfurter request | Function | Returns |
| --- | --- | --- |
| `GET /latest?base=&symbols=&amount=` | `latest(base, symbols, amount)` | `ExchangeRates` |
| `GET /{date}` | `historical(date, base, symbols, amount)` | `ExchangeRates` |
| `GET /{start}..{end}` | `timeSeries(start, end, base, symbols, amount)`, `timeSeries(range, ...)` | `TimeSeries` |
| `GET /{start}..` (up to today) | `timeSeries(start, null, ...)`, `lastDays(days, base, symbols)` | `TimeSeries` |
| `GET /currencies` | `currencies()` | `Map<String, String>` (code to name) |
| `GET /latest` or `/{date}` with `base` = from, `symbols` = to | `rate(from, to, date)`, `convert(amount, from, to, date)` | `BigDecimal`, `Conversion` |

| Model | Helpers |
| --- | --- |
| `ExchangeRates` | `rate(code)`, `requireRate(code)`, `crossRate(from, to)`, `convert(value, from, to, scale, rounding)`, `convert(money, to)`, `rebase(base)`, `code in rates` |
| `TimeSeries` | `series(code)`, `crossSeries(from, to)`, `change(code)`, `low(code)`, `high(code)`, `average(code)`, `latest()`, `days`, `get(date)` |
| `Money` | `Money.of("19.99", "EUR")`, `+`, `-`, `*`, `rounded()`, `format(locale, symbol)`, `Money.fractionDigits(code)` |
| `MoneyFormat` | `format(amount, currency, locale, symbol, fractionDigits)`, `formatRate(rate, locale)`, `formatPercent(percent, locale)`, `symbol(code, locale, style)`, `displayName(code, locale)` |
| `Currencies` | `known` (the 31 Frankfurter currencies with names), `flag(code)`, `normalize(code)`, `isValidCode(code)` |

## Installation

Add JitPack to `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Then the dependency:

```kotlin
dependencies {
    implementation("com.github.halilozel1903.frankfurter-kotlin:frankfurter:1.1.0")

    // Optional: Compose helpers (load states, rate chart, currency flags).
    implementation("com.github.halilozel1903.frankfurter-kotlin:frankfurter-compose:1.1.0")

    // Optional: use OkHttp instead of Ktor's CIO engine.
    implementation("io.ktor:ktor-client-okhttp:3.6.3")
}
```

> The build is also set up for Maven Central (`io.github.halilozel1903:frankfurter`) via the vanniktech publish plugin.

`frankfurter` is a plain Kotlin/JVM library (JDK 17+), so it also works in server and desktop projects. `frankfurter-compose` needs minSdk 24.

## Usage

**Create a client**

```kotlin
val frankfurter = FrankfurterClient {
    engine = OkHttp.create()                     // default: CIO
    baseUrl = FrankfurterClient.DEFAULT_BASE_URL // https://api.frankfurter.dev/v1/ (or LEGACY_BASE_URL, or your own)
    cache = FrankfurterCache.memory(maxEntries = 64)
    cachePolicy = CachePolicy.CacheFirst         // or FreshOnly, NetworkOnly
    latestTtl = 15.minutes                       // today's rates
    historicalTtl = 30.days                      // past dates never change
    requestTimeoutMillis = 15_000
    retries = 2                                  // network errors and 5xx, with backoff
}
// ...
frankfurter.close()
```

Create one client and share it; it is safe to use from many coroutines.

**Latest and historical rates**

```kotlin
val latest = frankfurter.latest()                                    // every currency against EUR
val usd = frankfurter.latest(base = "USD", symbols = listOf("EUR", "TRY", "JPY"))
val hundred = frankfurter.latest(base = "EUR", symbols = listOf("USD"), amount = BigDecimal("100"))
hundred.rates["USD"]                       // the value of 100 EUR
hundred.rate("USD")                        // per 1 EUR

val newYear = frankfurter.historical(LocalDate.of(2024, 1, 2), symbols = listOf("USD", "GBP"))
// A weekend or holiday returns the working day before it:
frankfurter.historical(LocalDate.of(2026, 10, 3)).date              // 2026-10-02
```

Frankfurter publishes new rates once per working day, around 16:00 CET. Dates are in UTC; `client.today()` uses the client's clock.

**Time series**

```kotlin
val q1 = frankfurter.timeSeries(LocalDate.of(2026, 1, 1)..LocalDate.of(2026, 3, 31), symbols = listOf("USD"))
val month = frankfurter.lastDays(30, base = "EUR", symbols = listOf("USD", "GBP"))

month.series("USD")                        // List<RatePoint(date, rate)>, oldest first
month.crossSeries("GBP", "USD")            // GBP to USD every day
month.change("USD")                        // RateChange(first, last): difference, percent, direction
month.low("USD"); month.high("USD"); month.average("USD")
```

Ask for the `symbols` you need; a long range of every currency is a large response.

**Convert**

```kotlin
// Direct pair rate from the API, result rounded to the target's minor units.
val conversion = frankfurter.convert(BigDecimal("250"), from = "USD", to = "TRY")
conversion.to                               // Money(10445.25, TRY)
conversion.rate; conversion.date

// Or convert locally with rates you already have (no request):
val rates = frankfurter.latest()           // EUR based
rates.convert(BigDecimal("10"), from = "GBP", to = "USD")            // cross rate through EUR
rates.convert(Money.of("5000", "JPY"), to = "CHF", rounding = Rounding.HalfUp)
rates.rebase("USD")                         // the same rates against USD
```

**Money and formatting**

```kotlin
val price = Money.of("19.99", "EUR")
(price * 3).format(Locale.US)                                        // "€59.97"
MoneyFormat.format(BigDecimal("1234.5"), "TRY", Locale.US, CurrencySymbol.Narrow)  // "₺1,234.50"
MoneyFormat.format(BigDecimal("1234.5"), "EUR", Locale.GERMANY)      // "1.234,50 €"
MoneyFormat.format(BigDecimal("1234.56"), "USD", Locale.US, CurrencySymbol.Code)   // "USD 1,234.56"
MoneyFormat.formatRate(BigDecimal("0.00613124"))                     // "0.0061312"
MoneyFormat.formatPercent(BigDecimal("-0.2054"))                     // "-0.21%"
Currencies.flag("TRY")                                               // "🇹🇷"
```

**Errors**

```kotlin
try {
    frankfurter.latest(symbols = listOf("XYZ"))
} catch (e: FrankfurterException.NotFound) {
    e.apiMessage                            // "not found"
} catch (e: FrankfurterException.Network) {
    // offline: with CachePolicy.CacheFirst an older cached answer is returned instead, when there is one
}
```

Invalid codes (not three letters) throw `IllegalArgumentException` before any request is made.

**Compose**

```kotlin
@Composable
fun UsdChart(client: FrankfurterClient) {
    val series = rememberTimeSeries(client, days = 30, base = "EUR", symbols = listOf("USD"))
    when (val state = series.state) {
        LoadState.Loading -> CircularProgressIndicator()
        is LoadState.Failure -> RetryButton(onClick = series::retry)
        is LoadState.Success -> RateChart(
            points = state.value.series("USD"),
            modifier = Modifier.fillMaxWidth().height(72.dp),
            style = RateChartStyle(lineColor = Color(0xFF6EE7B7), baselineColor = Color.Gray),
            contentDescription = "EUR to USD, last 30 days",
        )
    }
}
```

`rememberLoad(keys) { ... }` runs any suspend block the same way, for example two requests at once.

## Wear OS sample

The [`sample`](sample) module is a standalone Wear OS app (Compose for Wear OS, Material 3) built on this library:

- **Converter**: the amount in one currency, `-` / swap / `+`, the result in the other with the rate under it. The pair's rate is loaded once and amounts are converted locally with exact decimals.
- **Rates**: what one unit of the base buys today in every currency, with the change since the working day before.
- **30-day chart**: newest rate, change in percent, a `RateChart` and the period's low and high, laid out inside the round screen's safe area.
- **Currency picker**: Frankfurter's live currency list, popular currencies first.

Lists use `TransformingLazyColumn` in a `ScreenScaffold`, so items morph at the round edges and stay clear of the time; swipe right or press back to go back. Screenshots are made by `scripts/screenshots.sh` on the CI emulator: it opens each screen with `--es scene converter|rates|chart|picker`, waits for the app to log `SCENE_READY` after the live data is on screen, and fails on `SCENE_FAILED`.

## Credits

Exchange rates by [Frankfurter](https://frankfurter.dev) ([source](https://github.com/lineofflight/frankfurter)), which tracks reference rates published by the European Central Bank. This library is not affiliated with Frankfurter or the ECB. Rates are for information, not for trading.

## Requirements

- Android with `minSdk` 24 or higher
- `compileSdk` 37.1 or higher (Compose BOM 2026.12 asks for it)
- For the pure Kotlin module: any JVM or Android project on Java 17
- To build this repository: JDK 17 or newer and Android SDK 37.2; the Gradle wrapper downloads the rest

## Contributing

Issues and pull requests are welcome. Please run `./gradlew test` before opening a PR.

## License

MIT License. Copyright (c) 2026 Halil Özel. See [LICENSE](LICENSE).
