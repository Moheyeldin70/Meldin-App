package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FeedFilter {
    FOR_YOU,
    FOLLOWING,
    LATEST,
    TRENDING,
    LOCAL
}

enum class VerificationStatus {
    NOT_SUBMITTED,
    PENDING_REVIEW,
    UNDER_REVIEW,
    ADDITIONAL_INFO_REQUIRED,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_SUBMITTED

        fun isActiveApplication(status: VerificationStatus): Boolean =
            status == PENDING_REVIEW || status == UNDER_REVIEW || status == ADDITIONAL_INFO_REQUIRED
    }
}

enum class NotificationType {
    NEW_POST,
    NEW_FOLLOWER,
    VERIFICATION,
    INTERACTION,
    ACCOUNT,
    BROADCAST;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ACCOUNT
    }
}

enum class ReportTargetType {
    POST,
    USER,
    COMMENT
}

enum class ReportStatus {
    OPEN,
    RESOLVED,
    DISMISSED;

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val countryCode: String = "",
    val verified: Boolean = false,
    val suspended: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val interests: List<String> = emptyList(),
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEntry(
    @DocumentId val id: String = "",
    val targetId: String = "",
    val targetName: String = "",
    val targetPhotoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowerEntry(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followerName: String = "",
    val followerPhotoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubcategoryItem(
    val id: String = "",
    val name: String = "",
    val nameAr: String = "",
    val parentId: String = "",
    val active: Boolean = true
) {
    fun localizedName(langCode: String): String =
        if (langCode == "ar" && nameAr.isNotBlank()) nameAr else name
}

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val docId: String = "",
    val id: String = "",
    val name: String = "",
    val nameAr: String = "",
    val description: String = "",
    val iconName: String = "menu_book",
    val sortOrder: Int = 0,
    val active: Boolean = true,
    val subcategories: List<SubcategoryItem> = emptyList()
) {
    fun resolvedId(): String = id.ifBlank { docId }
    fun localizedName(langCode: String): String =
        if (langCode == "ar" && nameAr.isNotBlank()) nameAr else name
}

@Keep
@IgnoreExtraProperties
data class DraftPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = ContentType.ARTICLE.name,
    val title: String = "",
    val description: String = "",
    val bodyText: String = "",
    val mediaUrl: String = "",
    val thumbnailUrl: String = "",
    val categoryId: String = "",
    val category: String = "",
    val subcategoryIds: List<String> = emptyList(),
    val subcategoryNames: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    val languageTag: String = "en",
    val countryCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): ContentType = ContentType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class VerificationApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val bio: String = "",
    val reason: String = "",
    val evidenceLinks: List<String> = emptyList(),
    val additionalInfo: String = "",
    val status: String = VerificationStatus.PENDING_REVIEW.name,
    val adminFeedback: String = "",
    val requestedInfo: String = "",
    val internalNotes: String = "",
    val history: List<Map<String, String>> = emptyList(),
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): VerificationStatus = VerificationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = NotificationType.ACCOUNT.name,
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    val targetPostId: String = "",
    val targetUserId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): NotificationType = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class NotificationPreferences(
    val newPosts: Boolean = true,
    val followers: Boolean = true,
    val verification: Boolean = true,
    val interactions: Boolean = true,
    val account: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = ReportTargetType.POST.name,
    val targetId: String = "",
    val targetTitle: String = "",
    val reason: String = "",
    val status: String = ReportStatus.OPEN.name,
    val adminNote: String = "",
    val resolvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedStatus(): ReportStatus = ReportStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CountryOption(
    val code: String,
    val name: String,
    val nameAr: String,
    val region: String
) {
    fun localizedName(langCode: String): String =
        if (langCode == "ar") nameAr else name
}
