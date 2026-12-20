package com.example

import com.example.data.discovery.CountryCatalog
import com.example.data.discovery.FeedRanker
import com.example.data.model.ContentType
import com.example.data.model.FeedFilter
import com.example.data.model.Post
import com.example.data.model.VerificationStatus
import com.example.data.taxonomy.DefaultTaxonomy
import com.example.localization.SupportedLanguages
import com.example.localization.getStringsForLanguage
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class Meldin2UnitTest {

    @Test
    fun `default taxonomy has 20 educational categories and excludes gaming`() {
        val categories = DefaultTaxonomy.categories
        assertEquals(20, categories.size)

        val allLabels = categories.flatMap { cat ->
            listOf(cat.name, cat.nameAr, cat.description) + cat.subcategories.flatMap { listOf(it.name, it.nameAr) }
        }.joinToString(" ").lowercase()

        assertFalse("Taxonomy must not contain gaming", allLabels.contains("gaming"))
        assertFalse("Taxonomy must not contain video games", allLabels.contains("video game"))
        assertFalse("Taxonomy must not contain esports", allLabels.contains("esports"))

        val languages = DefaultTaxonomy.findCategory("languages")
        assertNotNull(languages)
        val subIds = languages!!.subcategories.map { it.id }.toSet()
        assertTrue(subIds.contains("lang_grammar"))
        assertTrue(subIds.contains("lang_vocabulary"))
        assertTrue(subIds.contains("lang_translation"))
        assertTrue(subIds.contains("lang_linguistics"))

        val searchHits = DefaultTaxonomy.searchCategories("quantum")
        assertTrue(searchHits.any { it.id == "physics" })

        val arabicHits = DefaultTaxonomy.searchCategories("الرياضيات")
        assertTrue(arabicHits.any { it.id == "mathematics" })
    }

    @Test
    fun `feed ranker orders local, region, and international without excluding global content`() {
        val now = 1_750_000_000_000L
        val oneHourAgo = Timestamp(Date(now - 3_600_000L))
        val posts = listOf(
            Post(id = "jp", authorId = "u1", type = ContentType.ARTICLE.name, title = "Tokyo Optics", category = "Physics", countryCode = "JP", createdAt = oneHourAgo),
            Post(id = "sa", authorId = "u2", type = ContentType.ARTICLE.name, title = "Riyadh Algebra", category = "Mathematics", countryCode = "SA", createdAt = oneHourAgo),
            Post(id = "eg", authorId = "u3", type = ContentType.ARTICLE.name, title = "Cairo History", category = "History", countryCode = "EG", createdAt = oneHourAgo),
            Post(id = "removed", authorId = "u4", type = ContentType.ARTICLE.name, title = "Removed", category = "History", countryCode = "EG", moderationStatus = "REMOVED", createdAt = oneHourAgo)
        )

        val localFeed = FeedRanker.filterAndRank(
            posts = posts,
            filter = FeedFilter.LOCAL,
            followingIds = emptySet(),
            userInterests = emptySet(),
            selectedCountryCode = "EG",
            nowMillis = now
        )
        assertEquals(listOf("eg", "sa", "jp"), localFeed.map { it.id })
        assertEquals("MENA", CountryCatalog.regionOf("EG"))
        assertEquals("MENA", CountryCatalog.regionOf("SA"))
    }

    @Test
    fun `feed ranker supports following, latest, trending, and for you`() {
        val now = 1_750_000_000_000L
        val recent = Timestamp(Date(now - 2 * 3_600_000L))
        val older = Timestamp(Date(now - 48 * 3_600_000L))
        val posts = listOf(
            Post(
                id = "followed_old",
                authorId = "creator_a",
                authorVerified = true,
                type = ContentType.ARTICLE.name,
                title = "Linear Algebra Guide",
                category = "Mathematics",
                categoryId = "mathematics",
                createdAt = older
            ),
            Post(
                id = "viral_new",
                authorId = "creator_b",
                type = ContentType.LONG_VIDEO.name,
                title = "Quantum Basics",
                category = "Physics",
                categoryId = "physics",
                likesCount = 200,
                commentsCount = 40,
                sharesCount = 30,
                savesCount = 50,
                viewsCount = 1000,
                createdAt = recent
            )
        )

        val following = FeedRanker.filterAndRank(posts, FeedFilter.FOLLOWING, setOf("creator_a"), emptySet(), null, nowMillis = now)
        assertEquals(listOf("followed_old"), following.map { it.id })

        val latest = FeedRanker.filterAndRank(posts, FeedFilter.LATEST, emptySet(), emptySet(), null, nowMillis = now)
        assertEquals(listOf("viral_new", "followed_old"), latest.map { it.id })

        val trending = FeedRanker.filterAndRank(posts, FeedFilter.TRENDING, emptySet(), emptySet(), null, nowMillis = now)
        assertEquals(listOf("viral_new", "followed_old"), trending.map { it.id })

        val baselineScore = FeedRanker.forYouScore(posts[0], emptySet(), emptySet(), null, nowMillis = now)
        val boostedScore = FeedRanker.forYouScore(posts[0], setOf("creator_a"), setOf("mathematics"), null, nowMillis = now)
        assertTrue("Following and interest match should boost For You score", boostedScore > baselineScore + 5.0)

        val forYou = FeedRanker.filterAndRank(
            posts,
            FeedFilter.FOR_YOU,
            setOf("creator_a"),
            setOf("mathematics"),
            null,
            nowMillis = now
        )
        assertEquals(2, forYou.size)
    }

    @Test
    fun `verification status transitions identify active vs resumable states`() {
        assertEquals(VerificationStatus.NOT_SUBMITTED, VerificationStatus.fromRaw("UNKNOWN"))
        assertTrue(VerificationStatus.isActiveApplication(VerificationStatus.PENDING_REVIEW))
        assertTrue(VerificationStatus.isActiveApplication(VerificationStatus.UNDER_REVIEW))
        assertTrue(VerificationStatus.isActiveApplication(VerificationStatus.ADDITIONAL_INFO_REQUIRED))
        assertFalse(VerificationStatus.isActiveApplication(VerificationStatus.NOT_SUBMITTED))
        assertFalse(VerificationStatus.isActiveApplication(VerificationStatus.APPROVED))
        assertFalse(VerificationStatus.isActiveApplication(VerificationStatus.REJECTED))
    }

    @Test
    fun `all 12 localized string packs contain no palette code numbers`() {
        assertEquals(12, SupportedLanguages.size)
        SupportedLanguages.forEach { lang ->
            val s = getStringsForLanguage(lang.code)
            val combined = listOf(
                s.themeLight,
                s.themeDark,
                s.themeSystem,
                s.appName,
                s.tagline,
                s.home,
                s.explore,
                s.publishTab
            ).joinToString(" ")
            assertFalse("Language ${lang.code} still contains 3752", combined.contains("3752"))
            assertFalse("Language ${lang.code} still contains 4191", combined.contains("4191"))
        }
    }
}
