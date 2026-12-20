package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminAuditLog
import com.example.data.model.AppNotification
import com.example.data.model.CategoryItem
import com.example.data.model.ContentReport
import com.example.data.model.ContentType
import com.example.data.model.DraftPost
import com.example.data.model.FollowerEntry
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import com.example.data.model.ReportStatus
import com.example.data.model.ReportTargetType
import com.example.data.model.SubcategoryItem
import com.example.data.model.UserProfile
import com.example.data.model.VerificationApplication
import com.example.data.model.VerificationStatus
import com.example.data.taxonomy.DefaultTaxonomy
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Meldin2Repository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun isoNow(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun handleFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }

    // -------------------------------------------------------------------------
    // Public Creator Profiles
    // -------------------------------------------------------------------------
    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        isAdmin: Boolean
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "profiles/$uid"
        return try {
            val ref = db.collection("profiles").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val baseUsername = (email?.substringBefore("@") ?: displayName)
                    .lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .trim('_')
                    .take(24)
                    .ifBlank { "member_${uid.take(6)}" }
                val payload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to displayName.trim().ifBlank { "Meldin Member" }.take(80),
                    "username" to baseUsername,
                    "bio" to "",
                    "photoUrl" to (photoUrl ?: "").take(500),
                    "countryCode" to "",
                    "verified" to isAdmin,
                    "suspended" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "interests" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                val created = ref.get().await()
                Result.success(
                    created.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(id = uid, uid = uid, displayName = displayName, username = baseUsername, verified = isAdmin)
                )
            } else {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, uid = uid, displayName = displayName)
                if (isAdmin && !existing.verified) {
                    runCatching {
                        ref.update(mapOf("verified" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
                    }
                }
                Result.success(if (isAdmin) existing.copy(verified = true) else existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("profiles").snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, "profiles") }
        )
    }

    suspend fun updateOwnProfile(
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        interests: List<String>
    ): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            val cleanName = displayName.trim().ifBlank { "Meldin Member" }.take(80)
            val cleanUsername = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9._]"), "").take(40)
            db.document(path).update(
                mapOf(
                    "displayName" to cleanName,
                    "username" to cleanUsername,
                    "bio" to bio.trim().take(500),
                    "countryCode" to countryCode.trim().uppercase(Locale.US).take(8),
                    "interests" to interests.distinct().take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Follow System (Atomic Transactions, Duplicate & Self-Follow Prevention)
    // -------------------------------------------------------------------------
    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following").snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    fun observeFollowers(targetUserId: String): Flow<List<FollowerEntry>> = flow {
        val uid = requireUserId()
        val path = "profiles/$targetUserId/followers"
        emitAll(
            db.collection("profiles").document(targetUserId).collection("followers").snapshots()
                .map { snap ->
                    snap.toObjects(FollowerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    suspend fun toggleFollow(
        targetProfile: UserProfile,
        actorName: String,
        actorPhotoUrl: String?
    ): Result<Boolean> {
        val targetId = targetProfile.uid.ifBlank { targetProfile.id }
        var path = "users/unauth/following/$targetId"
        return try {
            val uid = requireUserId()
            require(targetId.isNotBlank() && targetId != uid) { "You cannot follow yourself." }
            path = "users/$uid/following/$targetId"

            val followingRef = db.collection("users").document(uid).collection("following").document(targetId)
            val followerRef = db.collection("profiles").document(targetId).collection("followers").document(uid)
            val myProfileRef = db.collection("profiles").document(uid)
            val targetProfileRef = db.collection("profiles").document(targetId)

            val nowFollowing = db.runTransaction { tx ->
                val followSnap = tx.get(followingRef)
                val mySnap = tx.get(myProfileRef)
                val targetSnap = tx.get(targetProfileRef)
                val myFollowingCount = mySnap.getLong("followingCount") ?: 0L
                val targetFollowersCount = targetSnap.getLong("followersCount") ?: 0L

                if (followSnap.exists()) {
                    tx.delete(followingRef)
                    tx.delete(followerRef)
                    if (mySnap.exists()) {
                        tx.update(
                            myProfileRef,
                            mapOf(
                                "followingCount" to (myFollowingCount - 1L).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (targetSnap.exists()) {
                        tx.update(
                            targetProfileRef,
                            mapOf(
                                "followersCount" to (targetFollowersCount - 1L).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    false
                } else {
                    tx.set(
                        followingRef,
                        mapOf(
                            "targetId" to targetId,
                            "targetName" to targetProfile.displayName.take(80),
                            "targetPhotoUrl" to targetProfile.photoUrl.take(500),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        followerRef,
                        mapOf(
                            "followerId" to uid,
                            "followerName" to actorName.take(80),
                            "followerPhotoUrl" to (actorPhotoUrl ?: "").take(500),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (mySnap.exists()) {
                        tx.update(
                            myProfileRef,
                            mapOf(
                                "followingCount" to myFollowingCount + 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (targetSnap.exists()) {
                        tx.update(
                            targetProfileRef,
                            mapOf(
                                "followersCount" to targetFollowersCount + 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    true
                }
            }.await()

            if (nowFollowing) {
                runCatching {
                    createNotification(
                        recipientUid = targetId,
                        type = NotificationType.NEW_FOLLOWER,
                        title = "New follower",
                        body = "$actorName started following you on Meldin.",
                        targetUserId = uid,
                        actorId = uid,
                        actorName = actorName
                    )
                }
            }
            Result.success(nowFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Dynamic Category & Subcategory Taxonomy
    // -------------------------------------------------------------------------
    fun observeCategories(): Flow<List<CategoryItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("categories").snapshots()
                .map { snap ->
                    val items = snap.toObjects(CategoryItem::class.java)
                        .sortedBy { it.sortOrder }
                    if (items.isEmpty()) DefaultTaxonomy.categories else items
                }
                .catch {
                    // Fall back safely to bundled taxonomy if Firestore categories not yet seeded
                    emit(DefaultTaxonomy.categories)
                    if (it is CancellationException) throw it
                }
        )
    }

    suspend fun seedDefaultCategories(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            DefaultTaxonomy.categories.forEach { cat ->
                val ref = db.collection("categories").document(cat.id)
                batch.set(ref, mapOf(
                    "id" to cat.id,
                    "name" to cat.name,
                    "nameAr" to cat.nameAr,
                    "description" to cat.description,
                    "iconName" to cat.iconName,
                    "sortOrder" to cat.sortOrder,
                    "active" to cat.active,
                    "subcategories" to cat.subcategories.map { sub ->
                        mapOf(
                            "id" to sub.id,
                            "name" to sub.name,
                            "nameAr" to sub.nameAr,
                            "parentId" to cat.id,
                            "active" to sub.active
                        )
                    }
                ))
            }
            batch.commit().await()
            logAdminAction(uid, "SEED_TAXONOMY", "CATEGORY", "all", "Seeded ${DefaultTaxonomy.categories.size} default categories.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "categories")
            Result.failure(e)
        }
    }

    suspend fun adminSaveCategory(category: CategoryItem): Result<Unit> {
        val cleanId = category.resolvedId()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .trim('_')
            .take(64)
        val path = "categories/$cleanId"
        return try {
            val uid = requireUserId()
            require(cleanId.isNotBlank()) { "Category ID is required." }
            require(category.name.isNotBlank()) { "Category name is required." }
            db.document(path).set(
                mapOf(
                    "id" to cleanId,
                    "name" to category.name.trim().take(80),
                    "nameAr" to category.nameAr.trim().take(80),
                    "description" to category.description.trim().take(300),
                    "iconName" to category.iconName.ifBlank { "menu_book" }.take(40),
                    "sortOrder" to category.sortOrder.coerceIn(0, 1000),
                    "active" to category.active,
                    "subcategories" to category.subcategories.take(40).map { sub ->
                        val subId = sub.id.lowercase(Locale.US).replace(Regex("[^a-z0-9_\\-]"), "_").ifBlank { "${cleanId}_${sub.name.lowercase(Locale.US).take(12).replace(" ", "_")}" }
                        mapOf(
                            "id" to subId,
                            "name" to sub.name.trim().take(80),
                            "nameAr" to sub.nameAr.trim().take(80),
                            "parentId" to cleanId,
                            "active" to sub.active
                        )
                    }
                )
            ).await()
            logAdminAction(uid, "SAVE_CATEGORY", "CATEGORY", cleanId, "Saved category ${category.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Drafts (Author-Private)
    // -------------------------------------------------------------------------
    fun observeDrafts(userId: String): Flow<List<DraftPost>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/drafts"
        emitAll(
            db.collection("users").document(userId).collection("drafts").snapshots()
                .map { snap ->
                    snap.toObjects(DraftPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    suspend fun saveDraft(
        draftId: String?,
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        categoryId: String,
        category: String,
        subcategoryIds: List<String>,
        subcategoryNames: List<String>,
        durationSeconds: Long,
        languageTag: String,
        countryCode: String
    ): Result<String> {
        var path = "users/unauth/drafts"
        return try {
            val uid = requireUserId()
            val collection = db.collection("users").document(uid).collection("drafts")
            val docRef = if (draftId.isNullOrBlank()) collection.document() else collection.document(draftId)
            path = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "type" to type.name,
                "title" to title.trim().take(160),
                "description" to description.trim().take(1000),
                "bodyText" to bodyText.trim().take(20000),
                "mediaUrl" to mediaUrl.trim().take(350000),
                "thumbnailUrl" to thumbnailUrl.trim().take(350000),
                "categoryId" to categoryId.trim().take(80),
                "category" to category.trim().take(80),
                "subcategoryIds" to subcategoryIds.distinct().take(12),
                "subcategoryNames" to subcategoryNames.distinct().take(12),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "languageTag" to languageTag.take(10).ifBlank { "en" },
                "countryCode" to countryCode.trim().uppercase(Locale.US).take(8),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (draftId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDraft(draftId: String): Result<Unit> {
        var path = "users/unauth/drafts/$draftId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/drafts/$draftId"
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Meldin Verification Application System
    // -------------------------------------------------------------------------
    fun observeMyVerificationApps(userId: String): Flow<List<VerificationApplication>> = flow {
        val uid = requireUserId()
        val path = "verification_applications"
        emitAll(
            db.collection(path).whereEqualTo("userId", userId).snapshots()
                .map { snap ->
                    snap.toObjects(VerificationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    fun observeAllVerificationApps(): Flow<List<VerificationApplication>> = flow {
        val uid = requireUserId()
        val path = "verification_applications"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(VerificationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    suspend fun submitVerificationApplication(
        fullName: String,
        username: String,
        bio: String,
        reason: String,
        evidenceLinks: List<String>,
        additionalInfo: String
    ): Result<String> {
        val path = "verification_applications"
        return try {
            val uid = requireUserId()
            val cleanFullName = fullName.trim()
            val cleanUsername = username.trim().removePrefix("@")
            val cleanReason = reason.trim()
            require(cleanFullName.length >= 2) { "Full name must be at least 2 characters." }
            require(cleanUsername.length >= 2) { "Username must be at least 2 characters." }
            require(cleanReason.length >= 10) { "Please describe why you are requesting verification (at least 10 characters)." }

            // Duplicate active application prevention
            val existingSnap = db.collection(path).whereEqualTo("userId", uid).get().await()
            val hasActive = existingSnap.toObjects(VerificationApplication::class.java).any {
                VerificationStatus.isActiveApplication(it.resolvedStatus())
            }
            if (hasActive) {
                return Result.failure(IllegalStateException("You already have an active verification application under review."))
            }

            val ref = db.collection(path).document()
            val historyEntry = mapOf(
                "status" to VerificationStatus.PENDING_REVIEW.name,
                "note" to "Application submitted",
                "timestamp" to isoNow(),
                "actor" to uid
            )
            ref.set(
                mapOf(
                    "userId" to uid,
                    "fullName" to cleanFullName.take(120),
                    "username" to cleanUsername.take(50),
                    "bio" to bio.trim().take(500),
                    "reason" to cleanReason.take(1500),
                    "evidenceLinks" to evidenceLinks.map { it.trim() }.filter { it.isNotBlank() }.take(15),
                    "additionalInfo" to additionalInfo.trim().take(2000),
                    "status" to VerificationStatus.PENDING_REVIEW.name,
                    "adminFeedback" to "",
                    "requestedInfo" to "",
                    "internalNotes" to "",
                    "history" to listOf(historyEntry),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAdditionalVerificationInfo(
        app: VerificationApplication,
        additionalInfo: String,
        evidenceLinks: List<String>
    ): Result<Unit> {
        val path = "verification_applications/${app.id}"
        return try {
            val uid = requireUserId()
            val updatedHistory = app.history + mapOf(
                "status" to VerificationStatus.PENDING_REVIEW.name,
                "note" to "User submitted requested additional information",
                "timestamp" to isoNow(),
                "actor" to uid
            )
            db.document(path).update(
                mapOf(
                    "additionalInfo" to additionalInfo.trim().take(2000),
                    "evidenceLinks" to evidenceLinks.map { it.trim() }.filter { it.isNotBlank() }.take(15),
                    "status" to VerificationStatus.PENDING_REVIEW.name,
                    "history" to updatedHistory.takeLast(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateVerificationStatus(
        app: VerificationApplication,
        newStatus: VerificationStatus,
        feedback: String,
        requestedInfo: String,
        internalNotes: String
    ): Result<Unit> {
        val path = "verification_applications/${app.id}"
        return try {
            val adminUid = requireUserId()
            val updatedHistory = app.history + mapOf(
                "status" to newStatus.name,
                "note" to feedback.trim().ifBlank { "Status changed to ${newStatus.name}" }.take(200),
                "timestamp" to isoNow(),
                "actor" to adminUid
            )
            db.document(path).update(
                mapOf(
                    "status" to newStatus.name,
                    "adminFeedback" to feedback.trim().take(1500),
                    "requestedInfo" to requestedInfo.trim().take(1500),
                    "internalNotes" to internalNotes.trim().take(2000),
                    "reviewedBy" to adminUid,
                    "history" to updatedHistory.takeLast(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Sync verified status to user profile on approval or rejection
            val profileRef = db.collection("profiles").document(app.userId)
            val profileSnap = profileRef.get().await()
            if (profileSnap.exists()) {
                when (newStatus) {
                    VerificationStatus.APPROVED -> profileRef.update(
                        mapOf("verified" to true, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    VerificationStatus.REJECTED -> profileRef.update(
                        mapOf("verified" to false, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    else -> Unit
                }
            }

            // Send in-app notification to applicant
            val statusTitle = when (newStatus) {
                VerificationStatus.UNDER_REVIEW -> "Verification Under Review"
                VerificationStatus.ADDITIONAL_INFO_REQUIRED -> "More Info Needed for Verification"
                VerificationStatus.APPROVED -> "Meldin Verification Approved!"
                VerificationStatus.REJECTED -> "Verification Application Update"
                else -> "Verification Status Updated"
            }
            val body = feedback.trim()
                .ifBlank { requestedInfo.trim() }
                .ifBlank { "Your application status is now ${newStatus.name.replace('_', ' ')}." }
            runCatching {
                createNotification(
                    recipientUid = app.userId,
                    type = NotificationType.VERIFICATION,
                    title = statusTitle,
                    body = body,
                    targetUserId = app.userId,
                    actorId = adminUid,
                    actorName = "Meldin Review Team"
                )
            }

            logAdminAction(
                adminUid,
                "VERIFICATION_${newStatus.name}",
                "VERIFICATION",
                app.id,
                "Set verification for @${app.username} to ${newStatus.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Notifications & Preferences
    // -------------------------------------------------------------------------
    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications").snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, path) }
        )
    }

    fun observeNotificationPrefs(userId: String): Flow<NotificationPreferences> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notification_prefs/default"
        emitAll(
            db.document(path).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(NotificationPreferences::class.java) ?: NotificationPreferences()
                    } else {
                        NotificationPreferences()
                    }
                }
                .catch { handleFlowError(it, uid, OperationType.GET, path) }
        )
    }

    suspend fun saveNotificationPrefs(prefs: NotificationPreferences): Result<Unit> {
        var path = "users/unauth/notification_prefs/default"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notification_prefs/default"
            db.document(path).set(prefs).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createNotification(
        recipientUid: String,
        type: NotificationType,
        title: String,
        body: String,
        targetPostId: String = "",
        targetUserId: String = "",
        actorId: String = "",
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$recipientUid/notifications"
        return try {
            val ref = db.collection("users").document(recipientUid).collection("notifications").document()
            val payload = mutableMapOf<String, Any>(
                "type" to type.name,
                "title" to title.take(140),
                "body" to body.take(600),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (targetPostId.isNotBlank()) payload["targetPostId"] = targetPostId.take(128)
            if (targetUserId.isNotBlank()) payload["targetUserId"] = targetUserId.take(128)
            if (actorId.isNotBlank()) payload["actorId"] = actorId.take(128)
            if (actorName.isNotBlank()) payload["actorName"] = actorName.take(80)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun notifyFollowersOfNewPost(
        authorUid: String,
        authorName: String,
        postId: String,
        postTitle: String
    ) {
        runCatching {
            val followersSnap = db.collection("profiles").document(authorUid)
                .collection("followers").limit(50).get().await()
            followersSnap.documents.forEach { doc ->
                val followerUid = doc.id
                if (followerUid != authorUid) {
                    createNotification(
                        recipientUid = followerUid,
                        type = NotificationType.NEW_POST,
                        title = "New from $authorName",
                        body = postTitle,
                        targetPostId = postId,
                        targetUserId = authorUid,
                        actorId = authorUid,
                        actorName = authorName
                    )
                }
            }
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var path = "users/unauth/notifications/$notifId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notifId"
            db.document(path).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                batch.update(db.collection("users").document(uid).collection("notifications").document(id), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/notifications")
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Reports, Moderation, User Suspension & Immutable Audit Logs
    // -------------------------------------------------------------------------
    suspend fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        targetTitle: String,
        reason: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.length >= 5) { "Please provide a brief reason (at least 5 characters)." }
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType.name,
                    "targetId" to targetId,
                    "targetTitle" to targetTitle.take(160),
                    "reason" to cleanReason.take(1000),
                    "status" to ReportStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (targetType == ReportTargetType.POST) {
                runCatching {
                    db.collection("posts").document(targetId).update(
                        mapOf(
                            "reportCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeReports(): Flow<List<ContentReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports").snapshots()
                .map { snap ->
                    snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, "reports") }
        )
    }

    suspend fun adminResolveReport(
        reportId: String,
        status: ReportStatus,
        note: String
    ): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            val adminUid = requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to status.name,
                    "adminNote" to note.trim().take(1000),
                    "resolvedBy" to adminUid
                )
            ).await()
            logAdminAction(adminUid, "REPORT_${status.name}", "REPORT", reportId, note.take(200))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserSuspended(targetUid: String, suspend: Boolean): Result<Unit> {
        val path = "profiles/$targetUid"
        return try {
            val adminUid = requireUserId()
            db.document(path).update(
                mapOf("suspended" to suspend, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            createNotification(
                recipientUid = targetUid,
                type = NotificationType.ACCOUNT,
                title = if (suspend) "Account Suspended" else "Account Restored",
                body = if (suspend) "Your publishing access has been temporarily suspended by moderation."
                else "Your Meldin publishing access has been restored."
            )
            logAdminAction(
                adminUid,
                if (suspend) "SUSPEND_USER" else "RESTORE_USER",
                "USER",
                targetUid,
                if (suspend) "Suspended user $targetUid" else "Restored user $targetUid"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminModeratePost(postId: String, moderationStatus: String, reason: String = ""): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val adminUid = requireUserId()
            db.document(path).update(
                mapOf("moderationStatus" to moderationStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            logAdminAction(adminUid, "MODERATE_POST_$moderationStatus", "POST", postId, reason.ifBlank { "Set post status to $moderationStatus" })
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admin_audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleFlowError(it, uid, OperationType.LIST, "admin_audit_logs") }
        )
    }

    suspend fun logAdminAction(
        adminId: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        runCatching {
            db.collection("admin_audit_logs").document().set(
                mapOf(
                    "adminId" to adminId,
                    "action" to action.take(80),
                    "targetType" to targetType.take(40),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
