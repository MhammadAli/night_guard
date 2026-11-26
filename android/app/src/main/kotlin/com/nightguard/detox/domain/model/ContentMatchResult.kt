package com.nightguard.detox.domain.model

/**
 * Result of evaluating raw screen/URL content against the 4-layer matching engine.
 */
data class ContentMatchResult(
    val shouldBlock: Boolean,
    val title: String = "",
    val message: String = "",
    val category: String = "",
    val matchedTerm: String = ""
)
