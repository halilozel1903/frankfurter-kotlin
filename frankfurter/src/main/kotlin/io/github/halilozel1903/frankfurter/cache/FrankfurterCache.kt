package io.github.halilozel1903.frankfurter.cache

/**
 * Stores response bodies by request url, with the time they were stored. [io.github.halilozel1903.frankfurter.FrankfurterClient]
 * decides how old an entry may be: a few minutes for today's rates, much longer for past dates.
 *
 * Implement it to keep responses elsewhere (a file, a database, DataStore) so a watch shows the last rates offline.
 */
public interface FrankfurterCache {
    /** The entry stored for [key], or `null`. */
    public suspend fun get(key: String): Entry?

    /** Stores [entry] for [key]. */
    public suspend fun put(key: String, entry: Entry)

    /** Removes every entry. */
    public suspend fun clear()

    /** A response body and when it was stored, in epoch milliseconds. */
    public data class Entry(val body: String, val storedAtMillis: Long)

    public companion object {
        /** An in-memory LRU cache of up to [maxEntries] responses. */
        public fun memory(maxEntries: Int = MemoryCache.DEFAULT_MAX_ENTRIES): MemoryCache = MemoryCache(maxEntries)
    }
}

/** How [io.github.halilozel1903.frankfurter.FrankfurterClient] uses its cache. */
public enum class CachePolicy {
    /**
     * Use a fresh cached response when there is one, otherwise request it and cache it. When the request fails and
     * an older entry exists, return that instead of failing (offline). The default.
     */
    CacheFirst,

    /** Like [CacheFirst], but fail instead of returning an expired entry. */
    FreshOnly,

    /** Always request and never read or write the cache. */
    NetworkOnly,
}
