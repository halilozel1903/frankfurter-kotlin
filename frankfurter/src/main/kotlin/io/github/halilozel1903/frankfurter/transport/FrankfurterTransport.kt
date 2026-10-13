package io.github.halilozel1903.frankfurter.transport

/**
 * Fetches the body of a Frankfurter url. The client uses a Ktor based transport by default; supply your own through
 * `FrankfurterConfig.transport` to serve recorded responses or use another HTTP stack.
 *
 * Throw a [io.github.halilozel1903.frankfurter.FrankfurterException] for unsuccessful responses; other exceptions
 * are reported as [io.github.halilozel1903.frankfurter.FrankfurterException.Network].
 */
public fun interface FrankfurterTransport {
    public suspend fun get(url: String): String
}
