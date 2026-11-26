package com.nightguard.detox.domain.engine

import java.io.BufferedReader
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * High-performance In-Memory Normalized Domain Matcher.
 * Sized for 1,000,000+ entries with O(1) HashSet lookups.
 */
object NormalizedDomainFastMatcher {

    private const val EXPECTED_DOMAIN_COUNT = 1_350_000

    @Volatile
    private var domainSet: HashSet<String> = HashSet(1000)

    private val isLoaded = AtomicBoolean(false)
    private val isLoading = AtomicBoolean(false)

    fun isReady(): Boolean = isLoaded.get()
    fun isLoading(): Boolean = isLoading.get()
    fun count(): Int = domainSet.size

    fun loadFromReader(reader: BufferedReader): Pair<Boolean, Long> {
        if (isLoaded.get()) {
            return Pair(true, 0L)
        }
        if (!isLoading.compareAndSet(false, true)) {
            return Pair(false, 0L)
        }

        val startTime = System.currentTimeMillis()
        return try {
            val tempSet = HashSet<String>(EXPECTED_DOMAIN_COUNT)
            reader.useLines { lines ->
                lines.forEach { line ->
                    val clean = line.trim()
                    if (clean.isNotEmpty()) {
                        tempSet.add(clean)
                    }
                }
            }
            domainSet = tempSet
            isLoaded.set(true)
            isLoading.set(false)
            Pair(true, System.currentTimeMillis() - startTime)
        } catch (_: Exception) {
            isLoading.set(false)
            Pair(false, System.currentTimeMillis() - startTime)
        }
    }

    fun loadFromFile(file: File): Pair<Boolean, Long> {
        if (!file.exists() || !file.canRead()) {
            return Pair(false, 0L)
        }
        if (isLoaded.get()) {
            return Pair(true, 0L)
        }
        return try {
            file.bufferedReader(Charsets.UTF_8, bufferSize = 65536).use { reader ->
                loadFromReader(reader)
            }
        } catch (_: Exception) {
            Pair(false, 0L)
        }
    }

    fun loadFromCollection(collection: Collection<String>): Long {
        val startTime = System.currentTimeMillis()
        val tempSet = HashSet<String>(collection.size * 4 / 3 + 16)
        tempSet.addAll(collection)
        domainSet = tempSet
        isLoaded.set(true)
        return System.currentTimeMillis() - startTime
    }

    fun isBlocked(rawUrlOrDomain: String?): Boolean {
        if (rawUrlOrDomain.isNullOrBlank() || !isLoaded.get()) {
            return false
        }

        val stripped = UrlNormalizerEngine.normalizeDomainStripped(rawUrlOrDomain)
        if (stripped != null && domainSet.contains(stripped)) {
            return true
        }

        val domain = UrlNormalizerEngine.normalizeWebsiteDomain(rawUrlOrDomain)
        if (domain != null && domainSet.contains(domain)) {
            return true
        }

        if (domain != null && domain.contains(".")) {
            var sub: String = domain
            while (sub.contains(".")) {
                sub = sub.substringAfter(".")
                val strippedSub = UrlNormalizerEngine.stripNonAlphanumeric(sub)
                if (domainSet.contains(strippedSub) || domainSet.contains(sub)) {
                    return true
                }
            }
        }

        return false
    }

    fun clear() {
        domainSet = HashSet(1000)
        isLoaded.set(false)
    }
}
