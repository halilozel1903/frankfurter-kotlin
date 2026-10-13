package io.github.halilozel1903.frankfurter.cache

/** A thread safe, least recently used, in-memory [FrankfurterCache]. */
public class MemoryCache(public val maxEntries: Int = DEFAULT_MAX_ENTRIES) : FrankfurterCache {

    init {
        require(maxEntries > 0) { "maxEntries must be positive, was $maxEntries" }
    }

    private val lock = Any()
    private val entries = object : LinkedHashMap<String, FrankfurterCache.Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FrankfurterCache.Entry>?): Boolean =
            size > maxEntries
    }

    /** The number of stored entries. */
    public val size: Int get() = synchronized(lock) { entries.size }

    override suspend fun get(key: String): FrankfurterCache.Entry? = synchronized(lock) { entries[key] }

    override suspend fun put(key: String, entry: FrankfurterCache.Entry) {
        synchronized(lock) { entries[key] = entry }
    }

    override suspend fun clear() {
        synchronized(lock) { entries.clear() }
    }

    public companion object {
        /** Responses are small (a few KB); a time series of a year with every currency is about 100 KB. */
        public const val DEFAULT_MAX_ENTRIES: Int = 128
    }
}
