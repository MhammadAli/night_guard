package com.nightguard.detox

import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.KeywordRuleNormalizer
import com.nightguard.detox.domain.model.BlockCategory
import com.nightguard.detox.domain.repository.BlockedDomainRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class KeywordRuleNormalizerTest {

    @Before
    fun setUp() {
        ContentMatchingEngine.resetOverrides()
    }

    @After
    fun tearDown() {
        ContentMatchingEngine.resetOverrides()
    }

    @Test
    fun `normalizes multi-word phrase by lowercasing and deleting all whitespace`() {
        val entry = KeywordRuleNormalizer.normalizeInput("  Bad   Trigger  Phrase  ")
        assertNotNull(entry)
        assertTrue(entry!!.isPhrase)
        assertEquals("badtriggerphrase", entry.value)
    }

    @Test
    fun `normalizes single word without spaces as exact word entry`() {
        val entry = KeywordRuleNormalizer.normalizeInput("  GamblingTerm  ")
        assertNotNull(entry)
        assertFalse(entry!!.isPhrase)
        assertEquals("gamblingterm", entry.value)
    }

    @Test
    fun `exact custom single word does not match inside, at start, or at end of larger words`() {
        ContentMatchingEngine.customUserBlockedKeywords.add("cat")

        // Exact matches should block
        assertTrue(ContentMatchingEngine.evaluateContent("https://example.com/cat/feed", "com.android.chrome").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("https://www.google.com/search?q=my+cat&safe=active", "com.android.chrome").shouldBlock)

        // Substring at beginning, center, or end must NOT match
        assertFalse(ContentMatchingEngine.evaluateContent("https://example.com/category", "com.android.chrome").shouldBlock)
        assertFalse(ContentMatchingEngine.evaluateContent("https://example.com/location", "com.android.chrome").shouldBlock)
        assertFalse(ContentMatchingEngine.evaluateContent("https://example.com/bobcat", "com.android.chrome").shouldBlock)
    }

    @Test
    fun `normalized custom phrase matches spaced, plus-joined, and concatenated text`() {
        val entry = KeywordRuleNormalizer.normalizeInput("bad trigger phrase")!!
        ContentMatchingEngine.customUserBlockedPhrases.add(entry.value)

        assertTrue(ContentMatchingEngine.evaluateContent("bad trigger phrase", "com.instagram.android").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("https://google.com/search?q=bad+trigger+phrase&safe=active", "com.android.chrome").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("badtriggerphrase", "com.instagram.android").shouldBlock)
        assertFalse(ContentMatchingEngine.evaluateContent("bad only trigger", "com.instagram.android").shouldBlock)
    }

    @Test
    fun `whitelisted word or phrase suppresses layer 3 keyword matching`() {
        ContentMatchingEngine.customUserBlockedKeywords.add("nude")
        ContentMatchingEngine.customUserWhitelistedPhrases.add("nudeartmuseum")

        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.google.com/search?q=nude+art+museum&safe=active",
                "com.android.chrome"
            ).shouldBlock
        )
        assertTrue(
            ContentMatchingEngine.evaluateContent(
                "https://www.google.com/search?q=nude+gallery&safe=active",
                "com.android.chrome"
            ).shouldBlock
        )
    }

    @Test
    fun `findBannedDomainCategory detects banned DB domains across all categories`() {
        ContentMatchingEngine.blockedDomainRepository = object : BlockedDomainRepository {
            override fun findMatchingCategoryMask(
                candidateStrippedDomains: List<String>,
                activeCategoryMask: Long
            ): Long {
                return if ("badgamblingcom" in candidateStrippedDomains && (activeCategoryMask and BlockCategory.GAMBLING.bitFlag) != 0L) {
                    BlockCategory.GAMBLING.bitFlag
                } else {
                    0L
                }
            }
        }

        assertEquals(BlockCategory.GAMBLING, ContentMatchingEngine.findBannedDomainCategory("https://www.badgambling.com/play"))
        assertNull(ContentMatchingEngine.findBannedDomainCategory("https://example.com"))
    }
}
