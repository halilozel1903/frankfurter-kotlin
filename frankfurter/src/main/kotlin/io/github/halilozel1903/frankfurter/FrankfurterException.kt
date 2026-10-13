package io.github.halilozel1903.frankfurter

/** Every failure of [FrankfurterClient]. Catch the subclasses you care about, or all of them. */
public sealed class FrankfurterException(
    /** The requested url. */
    public val url: String,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** Frankfurter answered 404: an unknown currency, or no rates for that date or range. */
    public class NotFound(url: String, public val apiMessage: String? = null) :
        FrankfurterException(url, "Not found: $url" + (apiMessage?.let { " ($it)" } ?: ""))

    /** Frankfurter rejected the request (400 or 422), for example a malformed date. [apiMessage] says why. */
    public class InvalidRequest(url: String, public val status: Int, public val apiMessage: String?) :
        FrankfurterException(url, "HTTP $status for $url" + (apiMessage?.let { ": $it" } ?: ""))

    /** Frankfurter answered with another unsuccessful [status] (429, 5xx, ...). */
    public class Http(url: String, public val status: Int) : FrankfurterException(url, "HTTP $status for $url")

    /** The request failed before a response arrived (offline, timeout, DNS). */
    public class Network(url: String, cause: Throwable) :
        FrankfurterException(url, "Request failed for $url: ${cause.message ?: cause::class.simpleName}", cause)

    /** The response was not the JSON this library expects. */
    public class Decoding(url: String, cause: Throwable) :
        FrankfurterException(url, "Could not decode the response of $url: ${cause.message}", cause)
}
