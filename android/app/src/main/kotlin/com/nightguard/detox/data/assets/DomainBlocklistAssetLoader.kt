package com.nightguard.detox.data.assets

import android.content.Context
import com.nightguard.detox.domain.engine.NormalizedDomainFastMatcher

/**
 * Loads the packaged domain blocklist asset into [NormalizedDomainFastMatcher].
 */
object DomainBlocklistAssetLoader {

    private const val DEFAULT_ASSET_NAME = "normalized_domains.txt"

    fun ensureLoaded(
        context: Context,
        assetName: String = DEFAULT_ASSET_NAME
    ): Pair<Boolean, Long> {
        if (NormalizedDomainFastMatcher.isReady()) {
            return Pair(true, 0L)
        }
        return try {
            context.applicationContext.assets.open(assetName).bufferedReader(Charsets.UTF_8).use { reader ->
                NormalizedDomainFastMatcher.loadFromReader(reader)
            }
        } catch (_: Exception) {
            Pair(false, 0L)
        }
    }
}
