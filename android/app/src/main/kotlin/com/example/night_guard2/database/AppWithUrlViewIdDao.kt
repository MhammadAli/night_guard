package com.example.night_guard2.database

/**
 * Data Access Object (DAO) interface for managing address-bar view IDs.
 */
interface AppWithUrlViewIdDao {
    fun findViewIdUsingPackageName(pkg: String): List<AppWithUrlViewIdInfo>
    fun getAll(): List<AppWithUrlViewIdInfo>
    fun insertPackageName(info: AppWithUrlViewIdInfo)
    fun deleteAll()
}
