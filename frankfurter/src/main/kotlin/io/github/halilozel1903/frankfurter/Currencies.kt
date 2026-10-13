package io.github.halilozel1903.frankfurter

/** Currency codes and helpers. Frankfurter uses ISO 4217 codes such as `EUR`, `USD` and `TRY`. */
public object Currencies {
    /** Euro, Frankfurter's default base. */
    public const val EUR: String = "EUR"
    public const val USD: String = "USD"
    public const val GBP: String = "GBP"
    public const val JPY: String = "JPY"
    public const val CHF: String = "CHF"
    public const val TRY: String = "TRY"

    /**
     * The currencies Frankfurter publishes (the European Central Bank reference rates), with English names, as of
     * this release. Call [FrankfurterClient.currencies] for the live list.
     */
    public val known: Map<String, String> = linkedMapOf(
        "AUD" to "Australian Dollar",
        "BGN" to "Bulgarian Lev",
        "BRL" to "Brazilian Real",
        "CAD" to "Canadian Dollar",
        "CHF" to "Swiss Franc",
        "CNY" to "Chinese Renminbi Yuan",
        "CZK" to "Czech Koruna",
        "DKK" to "Danish Krone",
        "EUR" to "Euro",
        "GBP" to "British Pound",
        "HKD" to "Hong Kong Dollar",
        "HUF" to "Hungarian Forint",
        "IDR" to "Indonesian Rupiah",
        "ILS" to "Israeli New Sheqel",
        "INR" to "Indian Rupee",
        "ISK" to "Icelandic Króna",
        "JPY" to "Japanese Yen",
        "KRW" to "South Korean Won",
        "MXN" to "Mexican Peso",
        "MYR" to "Malaysian Ringgit",
        "NOK" to "Norwegian Krone",
        "NZD" to "New Zealand Dollar",
        "PHP" to "Philippine Peso",
        "PLN" to "Polish Złoty",
        "RON" to "Romanian Leu",
        "SEK" to "Swedish Krona",
        "SGD" to "Singapore Dollar",
        "THB" to "Thai Baht",
        "TRY" to "Turkish Lira",
        "USD" to "United States Dollar",
        "ZAR" to "South African Rand",
    )

    private val codePattern = Regex("^[A-Za-z]{3}$")

    /** True when [code] looks like a currency code (three letters). */
    public fun isValidCode(code: String): Boolean = codePattern.matches(code.trim())

    /** [code] trimmed and upper-cased. Throws [IllegalArgumentException] when it is not three letters. */
    public fun normalize(code: String): String {
        val trimmed = code.trim()
        require(codePattern.matches(trimmed)) { "Not a currency code: \"$code\" (expected three letters like EUR)" }
        return trimmed.uppercase()
    }

    /**
     * A flag emoji for [code]: the EU flag for EUR, otherwise the flag of the country in the code's first two
     * letters (`USD` -> US, `TRY` -> TR). Empty for codes that do not start with a country (like `XAU`).
     */
    public fun flag(code: String): String {
        val upper = code.trim().uppercase()
        if (upper.length < 2) return ""
        val country = if (upper == EUR) "EU" else upper.substring(0, 2)
        if (country[0] == 'X' || !country.all { it in 'A'..'Z' }) return ""
        val first = 0x1F1E6 + (country[0] - 'A')
        val second = 0x1F1E6 + (country[1] - 'A')
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
