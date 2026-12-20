package com.example.data.discovery

import com.example.data.model.CountryOption
import com.example.data.model.FeedFilter
import com.example.data.model.Post
import kotlin.math.ln

object CountryCatalog {
    val countries: List<CountryOption> = listOf(
        CountryOption("EG", "Egypt", "مصر", "MENA"),
        CountryOption("SA", "Saudi Arabia", "السعودية", "MENA"),
        CountryOption("AE", "United Arab Emirates", "الإمارات", "MENA"),
        CountryOption("JO", "Jordan", "الأردن", "MENA"),
        CountryOption("MA", "Morocco", "المغرب", "MENA"),
        CountryOption("DZ", "Algeria", "الجزائر", "MENA"),
        CountryOption("TN", "Tunisia", "تونس", "MENA"),
        CountryOption("IQ", "Iraq", "العراق", "MENA"),
        CountryOption("QA", "Qatar", "قطر", "MENA"),
        CountryOption("KW", "Kuwait", "الكويت", "MENA"),
        CountryOption("US", "United States", "الولايات المتحدة", "AMERICAS"),
        CountryOption("CA", "Canada", "كندا", "AMERICAS"),
        CountryOption("BR", "Brazil", "البرازيل", "AMERICAS"),
        CountryOption("MX", "Mexico", "المكسيك", "AMERICAS"),
        CountryOption("GB", "United Kingdom", "المملكة المتحدة", "EUROPE"),
        CountryOption("DE", "Germany", "ألمانيا", "EUROPE"),
        CountryOption("FR", "France", "فرنسا", "EUROPE"),
        CountryOption("ES", "Spain", "إسبانيا", "EUROPE"),
        CountryOption("IT", "Italy", "إيطاليا", "EUROPE"),
        CountryOption("TR", "Turkey", "تركيا", "EUROPE"),
        CountryOption("RU", "Russia", "روسيا", "EUROPE"),
        CountryOption("JP", "Japan", "اليابان", "EAST_ASIA"),
        CountryOption("KR", "South Korea", "كوريا الجنوبية", "EAST_ASIA"),
        CountryOption("CN", "China", "الصين", "EAST_ASIA"),
        CountryOption("IN", "India", "الهند", "SOUTH_ASIA"),
        CountryOption("PK", "Pakistan", "باكستان", "SOUTH_ASIA"),
        CountryOption("ID", "Indonesia", "إندونيسيا", "SE_ASIA"),
        CountryOption("AU", "Australia", "أستراليا", "OCEANIA")
    )

    fun findByCode(code: String?): CountryOption? {
        if (code.isNullOrBlank()) return null
        return countries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
    }

    fun regionOf(code: String?): String? = findByCode(code)?.region
}

/**
 * Multi-signal feed ranking engine for Meldin 2.0.
 * Combines user interests, following affinity, category/subcategory relevance,
 * recency decay, engagement quality, and non-strict country/region prioritization.
 */
object FeedRanker {

    fun filterAndRank(
        posts: List<Post>,
        filter: FeedFilter,
        followingIds: Set<String>,
        userInterests: Set<String>,
        selectedCountryCode: String?,
        searchQuery: String = "",
        selectedCategoryId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Post> {
        val visible = posts.filter { post ->
            if (post.moderationStatus == "REMOVED") return@filter false
            val matchesCat = selectedCategoryId.isNullOrBlank() ||
                post.categoryId.equals(selectedCategoryId, ignoreCase = true) ||
                post.category.equals(selectedCategoryId, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                post.title.lowercase().contains(q) ||
                post.description.lowercase().contains(q) ||
                post.category.lowercase().contains(q) ||
                post.authorName.lowercase().contains(q) ||
                post.subcategoryNames.any { it.lowercase().contains(q) }
            matchesCat && matchesQuery
        }

        return when (filter) {
            FeedFilter.FOLLOWING -> visible
                .filter { it.authorId in followingIds }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

            FeedFilter.LATEST -> visible
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

            FeedFilter.TRENDING -> visible
                .sortedByDescending { post ->
                    trendingScore(post, nowMillis)
                }

            FeedFilter.LOCAL -> {
                val userRegion = CountryCatalog.regionOf(selectedCountryCode)
                visible.sortedByDescending { post ->
                    val geoBoost = countryRelevanceScore(post.countryCode, selectedCountryCode, userRegion)
                    // Prioritize local -> nearby region -> international; never strictly exclude international
                    geoBoost * 100.0 + recencyScore(post, nowMillis) * 20.0 + engagementQualityScore(post) * 10.0
                }
            }

            FeedFilter.FOR_YOU -> visible.sortedByDescending { post ->
                forYouScore(post, followingIds, userInterests, selectedCountryCode, nowMillis)
            }
        }
    }

    fun forYouScore(
        post: Post,
        followingIds: Set<String>,
        userInterests: Set<String>,
        selectedCountryCode: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): Double {
        val followBoost = if (post.authorId in followingIds) 3.5 else 0.0
        val verifiedBoost = if (post.authorVerified) 0.6 else 0.0
        val interestBoost = computeInterestMatch(post, userInterests)
        val recency = recencyScore(post, nowMillis) * 2.5
        val engagement = engagementQualityScore(post) * 2.0
        val geo = countryRelevanceScore(
            post.countryCode,
            selectedCountryCode,
            CountryCatalog.regionOf(selectedCountryCode)
        ) * 1.1
        return followBoost + verifiedBoost + interestBoost + recency + engagement + geo
    }

    fun trendingScore(post: Post, nowMillis: Long = System.currentTimeMillis()): Double {
        val ageHours = ageInHours(post, nowMillis)
        val rawEngagement = (post.likesCount * 2.5) +
            (post.commentsCount * 3.5) +
            (post.sharesCount * 4.0) +
            (post.savesCount * 3.0) +
            (post.viewsCount * 0.2) -
            (post.dislikesCount * 1.5)
        val positiveEngagement = rawEngagement.coerceAtLeast(0.0)
        // Gravity time decay similar to classic editorial ranking
        return positiveEngagement / Math.pow(ageHours + 2.0, 1.35)
    }

    fun engagementQualityScore(post: Post): Double {
        val positive = (post.likesCount * 2L) + (post.savesCount * 3L) + (post.sharesCount * 3L) + (post.commentsCount * 2L)
        val totalReactions = (post.likesCount + post.dislikesCount).coerceAtLeast(1L)
        val approvalRatio = post.likesCount.toDouble() / totalReactions.toDouble()
        val volumeScore = ln(1.0 + positive.toDouble())
        return volumeScore * (0.5 + 0.5 * approvalRatio)
    }

    fun recencyScore(post: Post, nowMillis: Long = System.currentTimeMillis()): Double {
        val ageHours = ageInHours(post, nowMillis)
        return when {
            ageHours <= 6.0 -> 1.0
            ageHours <= 24.0 -> 0.85
            ageHours <= 72.0 -> 0.65
            ageHours <= 168.0 -> 0.45
            ageHours <= 720.0 -> 0.25
            else -> 0.1
        }
    }

    fun countryRelevanceScore(
        postCountryCode: String?,
        userCountryCode: String?,
        userRegion: String?
    ): Double {
        if (userCountryCode.isNullOrBlank()) return 0.0
        if (postCountryCode.isNullOrBlank()) return 0.2 // Global/untagged stays accessible
        if (postCountryCode.equals(userCountryCode, ignoreCase = true)) return 2.0
        val postRegion = CountryCatalog.regionOf(postCountryCode)
        return if (userRegion != null && postRegion == userRegion) 1.0 else 0.15
    }

    private fun computeInterestMatch(post: Post, interests: Set<String>): Double {
        if (interests.isEmpty()) return 0.0
        val normalizedInterests = interests.map { it.lowercase() }.toSet()
        var score = 0.0
        if (post.categoryId.lowercase() in normalizedInterests || post.category.lowercase() in normalizedInterests) {
            score += 2.2
        }
        if (post.subcategoryIds.any { it.lowercase() in normalizedInterests } ||
            post.subcategoryNames.any { it.lowercase() in normalizedInterests }
        ) {
            score += 1.4
        }
        return score
    }

    private fun ageInHours(post: Post, nowMillis: Long): Double {
        val createdMillis = post.createdAt?.toDate()?.time ?: return 720.0
        return ((nowMillis - createdMillis).coerceAtLeast(0L)).toDouble() / 3_600_000.0
    }
}
