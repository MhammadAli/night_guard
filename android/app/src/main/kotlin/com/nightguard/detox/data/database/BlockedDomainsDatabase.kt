package com.nightguard.detox.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.nightguard.detox.domain.model.BlockCategory
import com.nightguard.detox.domain.repository.BlockedDomainRepository
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

/**
 * Read-only SQLite repository backed by the pre-built `blocked_domains.db.gzip` asset.
 * Extracts once to disk and uses a 1 MB SQLite page cache cap + 64-entry LRU cache.
 */
class BlockedDomainsDatabase private constructor(
    private val context: Context
) : BlockedDomainRepository {

    companion object {
        private const val TAG = "BlockedDomainsDatabase"
        private const val ASSET_NAME = "blocked_domains.db.gzip"
        private const val LEGACY_ASSET_NAME = "blocked_domains.db"
        private const val DB_FILE_NAME = "blocked_domains.db"
        private const val EXPECTED_USER_VERSION = 3
        private const val COPY_BUFFER_SIZE = 32 * 1024
        private const val LRU_MAX_ENTRIES = 64

        @Volatile
        private var instance: BlockedDomainsDatabase? = null

        fun getInstance(context: Context): BlockedDomainsDatabase {
            return instance ?: synchronized(this) {
                instance ?: BlockedDomainsDatabase(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    private val dbLock = Any()

    @Volatile
    private var database: SQLiteDatabase? = null

    private val lruCache = object : LinkedHashMap<String, Long>(LRU_MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > LRU_MAX_ENTRIES
    }

    fun ensureInitialized(): SQLiteDatabase? {
        database?.let { if (it.isOpen) return it }

        synchronized(dbLock) {
            database?.let { if (it.isOpen) return it }

            val dbFile = context.getDatabasePath(DB_FILE_NAME)
            if (needsAssetCopy(dbFile)) {
                if (!copyDatabaseFromAssets(dbFile)) {
                    return null
                }
            }

            return openReadOnlyDatabase(dbFile)?.also { opened ->
                database = opened
            }
        }
    }

    override fun findMatchingCategoryMask(
        candidateStrippedDomains: List<String>,
        activeCategoryMask: Long
    ): Long {
        if (candidateStrippedDomains.isEmpty() || activeCategoryMask == 0L) {
            return 0L
        }

        val cacheKey = "${candidateStrippedDomains[0]}|$activeCategoryMask"
        synchronized(lruCache) {
            lruCache[cacheKey]?.let { return it }
        }

        val db = ensureInitialized() ?: return 0L
        val placeholders = candidateStrippedDomains.joinToString(",") { "?" }
        val sql =
            "SELECT category_mask FROM blocked_domains WHERE domain IN ($placeholders) AND (category_mask & ?) != 0 LIMIT 1"

        val args = Array(candidateStrippedDomains.size + 1) { index ->
            if (index < candidateStrippedDomains.size) {
                candidateStrippedDomains[index]
            } else {
                activeCategoryMask.toString()
            }
        }

        var matchedMask = 0L
        try {
            db.rawQuery(sql, args).use { cursor ->
                if (cursor.moveToFirst()) {
                    matchedMask = cursor.getLong(0)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying blocked_domains.db", e)
            return 0L
        }

        synchronized(lruCache) {
            lruCache[cacheKey] = matchedMask
        }
        return matchedMask
    }

    fun findAnyMatchingCategory(candidateStrippedDomains: List<String>): BlockCategory? {
        if (candidateStrippedDomains.isEmpty()) return null
        val mask = findMatchingCategoryMask(candidateStrippedDomains, BlockCategory.ALL_MASK)
        return BlockCategory.firstMatching(mask)
    }

    fun clearCache() {
        synchronized(lruCache) {
            lruCache.clear()
        }
    }

    private fun needsAssetCopy(dbFile: File): Boolean {
        if (!dbFile.exists() || dbFile.length() == 0L) return true
        return try {
            SQLiteDatabase.openDatabase(
                dbFile.path,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { db ->
                db.rawQuery("PRAGMA user_version", null).use { cursor ->
                    !cursor.moveToFirst() || cursor.getInt(0) != EXPECTED_USER_VERSION
                }
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun copyDatabaseFromAssets(dbFile: File): Boolean {
        dbFile.parentFile?.mkdirs()
        val tmpFile = File(dbFile.parentFile, "$DB_FILE_NAME.tmp")
        return try {
            val stream = try {
                GZIPInputStream(context.assets.open(ASSET_NAME), COPY_BUFFER_SIZE)
            } catch (_: Exception) {
                context.assets.open(LEGACY_ASSET_NAME)
            }
            stream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
            if (dbFile.exists()) {
                dbFile.delete()
            }
            if (!tmpFile.renameTo(dbFile)) {
                Log.e(TAG, "Failed to rename temp database file to ${dbFile.path}")
                tmpFile.delete()
                false
            } else {
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract $ASSET_NAME from assets", e)
            tmpFile.delete()
            false
        }
    }

    private fun openReadOnlyDatabase(dbFile: File): SQLiteDatabase? {
        return try {
            SQLiteDatabase.openDatabase(
                dbFile.path,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).apply {
                rawQuery("PRAGMA cache_size = -1024", null).close()
                rawQuery("PRAGMA temp_store = FILE", null).close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open read-only blocked_domains.db", e)
            null
        }
    }
}
