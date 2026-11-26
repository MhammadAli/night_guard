package com.nightguard.detox.domain.repository

interface BlockedDomainRepository {
    fun findMatchingCategoryMask(
        candidateStrippedDomains: List<String>,
        activeCategoryMask: Long
    ): Long
}
