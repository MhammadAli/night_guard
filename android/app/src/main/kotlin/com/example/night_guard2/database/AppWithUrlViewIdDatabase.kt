package com.example.night_guard2.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * High-performance database manager for dynamic address-bar View IDs.
 * Uses native Android SQLite storage when Context is available, with an in-memory
 * fallback for test environments.
 */
class AppWithUrlViewIdDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION),
    AppWithUrlViewIdDao {

    companion object {
        const val DATABASE_NAME = "app_with_url_view_id.db"
        const val DATABASE_VERSION = 1
        const val TABLE_NAME = "app_with_url_view_id"
        const val COLUMN_PACKAGE = "appPackageName"
        const val COLUMN_VIEW_ID = "viewIdResName"

        @Volatile
        private var instance: AppWithUrlViewIdDatabase? = null

        @Volatile
        private var inMemoryDao: AppWithUrlViewIdDao? = null

        fun init(context: Context) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        instance = AppWithUrlViewIdDatabase(context.applicationContext)
                    }
                }
            }
        }

        /**
         * Resolves the DAO instance. If Context was initialized, returns the SQLite DAO.
         * Otherwise returns the in-memory DAO (useful for unit tests and early boot).
         */
        fun getDao(context: Context? = null): AppWithUrlViewIdDao {
            if (context != null && instance == null) {
                init(context)
            }
            instance?.let { return it }

            // In-memory fallback
            if (inMemoryDao == null) {
                synchronized(this) {
                    if (inMemoryDao == null) {
                        inMemoryDao = InMemoryAppWithUrlViewIdDao()
                    }
                }
            }
            return inMemoryDao!!
        }

        /**
         * Allows tests to explicitly supply an in-memory DAO.
         */
        fun setMockDao(dao: AppWithUrlViewIdDao?) {
            inMemoryDao = dao
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createQuery = """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                $COLUMN_PACKAGE TEXT NOT NULL,
                $COLUMN_VIEW_ID TEXT NOT NULL,
                PRIMARY KEY ($COLUMN_PACKAGE, $COLUMN_VIEW_ID)
            )
        """.trimIndent()
        db.execSQL(createQuery)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pkg ON $TABLE_NAME ($COLUMN_PACKAGE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    override fun findViewIdUsingPackageName(pkg: String): List<AppWithUrlViewIdInfo> {
        val results = mutableListOf<AppWithUrlViewIdInfo>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(COLUMN_PACKAGE, COLUMN_VIEW_ID),
            "$COLUMN_PACKAGE = ?",
            arrayOf(pkg),
            null,
            null,
            null
        )
        cursor.use {
            val pkgIdx = it.getColumnIndexOrThrow(COLUMN_PACKAGE)
            val viewIdx = it.getColumnIndexOrThrow(COLUMN_VIEW_ID)
            while (it.moveToNext()) {
                results.add(
                    AppWithUrlViewIdInfo(
                        appPackageName = it.getString(pkgIdx),
                        viewIdResName = it.getString(viewIdx)
                    )
                )
            }
        }
        return results
    }

    override fun getAll(): List<AppWithUrlViewIdInfo> {
        val results = mutableListOf<AppWithUrlViewIdInfo>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(COLUMN_PACKAGE, COLUMN_VIEW_ID),
            null,
            null,
            null,
            null,
            null
        )
        cursor.use {
            val pkgIdx = it.getColumnIndexOrThrow(COLUMN_PACKAGE)
            val viewIdx = it.getColumnIndexOrThrow(COLUMN_VIEW_ID)
            while (it.moveToNext()) {
                results.add(
                    AppWithUrlViewIdInfo(
                        appPackageName = it.getString(pkgIdx),
                        viewIdResName = it.getString(viewIdx)
                    )
                )
            }
        }
        return results
    }

    override fun insertPackageName(info: AppWithUrlViewIdInfo) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_PACKAGE, info.appPackageName)
            put(COLUMN_VIEW_ID, info.viewIdResName)
        }
        db.insertWithOnConflict(
            TABLE_NAME,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    override fun deleteAll() {
        val db = writableDatabase
        db.delete(TABLE_NAME, null, null)
    }

    /**
     * Thread-safe In-Memory implementation used when Android SQLite context is unavailable.
     */
    class InMemoryAppWithUrlViewIdDao : AppWithUrlViewIdDao {
        private val storage = CopyOnWriteArrayList<AppWithUrlViewIdInfo>()

        override fun findViewIdUsingPackageName(pkg: String): List<AppWithUrlViewIdInfo> {
            return storage.filter { it.appPackageName == pkg }
        }

        override fun getAll(): List<AppWithUrlViewIdInfo> {
            return ArrayList(storage)
        }

        override fun insertPackageName(info: AppWithUrlViewIdInfo) {
            storage.removeIf { it.appPackageName == info.appPackageName && it.viewIdResName == info.viewIdResName }
            storage.add(info)
        }

        override fun deleteAll() {
            storage.clear()
        }
    }
}
