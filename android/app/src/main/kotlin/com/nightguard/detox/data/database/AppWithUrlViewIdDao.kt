package com.nightguard.detox.data.database

/**
 * Data Access Object (DAO) interface for managing address-bar view IDs.
 */
interface AppWithUrlViewIdDao {
    fun findViewIdUsingPackageName(pkg: String): List<AppWithUrlViewIdInfo>
    fun getAll(): List<AppWithUrlViewIdInfo>
    fun insertPackageName(info: AppWithUrlViewIdInfo)
    fun deleteAll()
}
