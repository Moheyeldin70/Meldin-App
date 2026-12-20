package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.SecurityHashUtil
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminSecurityConfig
import com.example.data.model.AppNotification
import com.example.data.model.CategoryItem
import com.example.data.model.Comment
import com.example.data.model.ContentReport
import com.example.data.model.ContentType
import com.example.data.model.DraftPost
import com.example.data.model.FeedFilter
import com.example.data.model.FollowerEntry
import com.example.data.model.NotificationPreferences
import com.example.data.model.Post
import com.example.data.model.PrivateItem
import com.example.data.model.ReportStatus
import com.example.data.model.ReportTargetType
import com.example.data.model.SavedPost
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VerificationApplication
import com.example.data.model.VerificationStatus
import com.example.data.repository.Meldin2Repository
import com.example.data.repository.MeldinRepository
import com.example.data.taxonomy.DefaultTaxonomy
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MeldinViewModel(
    private val repository: MeldinRepository,
    private val m2Repository: Meldin2Repository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String?,
    val isEmailVerified: Boolean,
    val currentUserPhotoUrl: String?
) : ViewModel() {

    private companion object {
        const val TAG = "MeldinVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private fun rootFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private val _selectedTab = MutableStateFlow(ContentType.LONG_VIDEO)
    val selectedTab: StateFlow<ContentType> = _selectedTab.asStateFlow()

    private val _feedFilter = MutableStateFlow(FeedFilter.FOR_YOU)
    val feedFilter: StateFlow<FeedFilter> = _feedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activePostId = MutableStateFlow<String?>(null)
    val activePostId: StateFlow<String?> = _activePostId.asStateFlow()

    private val _activeProfileUserId = MutableStateFlow<String?>(null)
    val activeProfileUserId: StateFlow<String?> = _activeProfileUserId.asStateFlow()

    private val _editingPost = MutableStateFlow<Post?>(null)
    val editingPost: StateFlow<Post?> = _editingPost.asStateFlow()

    private val _editingDraft = MutableStateFlow<DraftPost?>(null)
    val editingDraft: StateFlow<DraftPost?> = _editingDraft.asStateFlow()

    private val _userLikedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val userLikedPostIds: StateFlow<Set<String>> = _userLikedPostIds.asStateFlow()

    private val _userDislikedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val userDislikedPostIds: StateFlow<Set<String>> = _userDislikedPostIds.asStateFlow()

    init {
        viewModelScope.launch {
            val admin = repository.checkIsAdmin(currentUserId, currentUserEmail, isEmailVerified)
            _isAdmin.value = admin
            m2Repository.ensureUserProfile(
                displayName = currentUserName,
                email = currentUserEmail,
                photoUrl = currentUserPhotoUrl,
                isAdmin = admin
            )
        }
    }

    private val _postsRetryTrigger = MutableStateFlow(0)
    private var didAutoRefreshPostsToken = false

    fun retryPosts() {
        didAutoRefreshPostsToken = false
        viewModelScope.launch {
            repository.refreshAuthToken()
            _postsRetryTrigger.value++
        }
    }

    val postsState: StateFlow<UiState<List<Post>>> = _postsRetryTrigger
        .flatMapLatest {
            repository.observePublishedPosts()
                .map<List<Post>, UiState<List<Post>>> {
                    didAutoRefreshPostsToken = false
                    UiState.Success(it)
                }
                .catch { error ->
                    val root = rootFirestoreError(error)
                    val isPermDenied = (root as? FirebaseFirestoreException)?.code ==
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    if (isPermDenied && !didAutoRefreshPostsToken) {
                        didAutoRefreshPostsToken = true
                        Log.w(TAG, "PERMISSION_DENIED on posts; refreshing auth token and retrying once", root)
                        repository.refreshAuthToken()
                        _postsRetryTrigger.value++
                        emit(UiState.Loading)
                    } else {
                        Log.w(TAG, "Error observing published posts", root)
                        emit(UiState.Error(root.message ?: "Failed to load posts"))
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val profilesState: StateFlow<List<UserProfile>> = m2Repository.observeProfiles()
        .catch { error ->
            Log.w(TAG, "Error observing profiles", rootFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val currentUserProfile: StateFlow<UserProfile?> = profilesState
        .map { list -> list.firstOrNull { it.uid == currentUserId || it.id == currentUserId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val followingIds: StateFlow<Set<String>> = m2Repository.observeFollowingIds(currentUserId)
        .catch { error ->
            Log.w(TAG, "Error observing following", rootFirestoreError(error))
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val activeProfileFollowers: StateFlow<List<FollowerEntry>> = _activeProfileUserId
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else m2Repository.observeFollowers(uid).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val categoriesState: StateFlow<List<CategoryItem>> = m2Repository.observeCategories()
        .catch { emit(DefaultTaxonomy.categories) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DefaultTaxonomy.categories)

    val draftsState: StateFlow<List<DraftPost>> = m2Repository.observeDrafts(currentUserId)
        .catch { error ->
            Log.w(TAG, "Error observing drafts", rootFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val myVerificationApps: StateFlow<List<VerificationApplication>> =
        m2Repository.observeMyVerificationApps(currentUserId)
            .catch { error ->
                Log.w(TAG, "Error observing my verification apps", rootFirestoreError(error))
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val allVerificationApps: StateFlow<List<VerificationApplication>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else m2Repository.observeAllVerificationApps().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val notificationsState: StateFlow<List<AppNotification>> = m2Repository.observeNotifications(currentUserId)
        .catch { error ->
            Log.w(TAG, "Error observing notifications", rootFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val notificationPrefs: StateFlow<NotificationPreferences> = m2Repository.observeNotificationPrefs(currentUserId)
        .catch { emit(NotificationPreferences()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NotificationPreferences())

    val reportsState: StateFlow<List<ContentReport>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else m2Repository.observeReports().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val auditLogsState: StateFlow<List<AdminAuditLog>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else m2Repository.observeAuditLogs().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val savedPostsState: StateFlow<UiState<List<SavedPost>>> = repository.observeSavedPosts(currentUserId)
        .map<List<SavedPost>, UiState<List<SavedPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = rootFirestoreError(error)
            emit(UiState.Error(root.message ?: "Failed to load saved library"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val privateItemsState: StateFlow<UiState<List<PrivateItem>>> = repository.observePrivateItems(currentUserId)
        .map<List<PrivateItem>, UiState<List<PrivateItem>>> { UiState.Success(it) }
        .catch { error ->
            val root = rootFirestoreError(error)
            emit(UiState.Error(root.message ?: "Failed to load private studio"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminSecurityConfig: StateFlow<AdminSecurityConfig?> = repository.observeAdminSecurityConfig(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = _activePostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeComments(postId)
                .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
                .catch { error -> emit(UiState.Error(rootFirestoreError(error).message ?: "Failed to load comments")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))

    val isActivePostLiked: StateFlow<Boolean> = _activePostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(false)
            else repository.observeIsPostLiked(postId, currentUserId)
                .map { liked ->
                    _userLikedPostIds.value = if (liked) _userLikedPostIds.value + postId else _userLikedPostIds.value - postId
                    liked
                }
                .catch { emit(false) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val isActivePostDisliked: StateFlow<Boolean> = _activePostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(false)
            else repository.observeIsPostDisliked(postId, currentUserId)
                .map { disliked ->
                    _userDislikedPostIds.value = if (disliked) _userDislikedPostIds.value + postId else _userDislikedPostIds.value - postId
                    disliked
                }
                .catch { emit(false) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    private fun isCurrentUserVerified(): Boolean =
        _isAdmin.value || currentUserProfile.value?.verified == true

    private fun currentDisplayName(): String =
        currentUserProfile.value?.displayName?.ifBlank { currentUserName } ?: currentUserName

    // Navigation & filter controls
    fun selectTab(type: ContentType) {
        _selectedTab.value = type
        _selectedCategory.value = null
    }

    fun selectFeedFilter(filter: FeedFilter) { _feedFilter.value = filter }
    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun selectCategory(category: String?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }
    fun openPost(postId: String) {
        _activePostId.value = postId
        viewModelScope.launch { repository.recordUniqueView(postId) }
    }
    fun closePost() { _activePostId.value = null }
    fun openCreatorProfile(userId: String) { _activeProfileUserId.value = userId }
    fun closeCreatorProfile() { _activeProfileUserId.value = null }
    fun startEditingPost(post: Post?) { _editingPost.value = post; _editingDraft.value = null }
    fun startEditingDraft(draft: DraftPost?) { _editingDraft.value = draft; _editingPost.value = null }
    fun clearActionMessage() { _actionMessage.value = null }

    // Engagement
    fun toggleSavePost(post: Post, currentlySaved: Boolean) {
        viewModelScope.launch {
            repository.toggleSavePost(post, currentlySaved).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update library"
            }
        }
    }

    fun toggleLikePost(postId: String) {
        viewModelScope.launch {
            repository.toggleLike(postId).onSuccess { (liked, disliked) ->
                _userLikedPostIds.value = if (liked) _userLikedPostIds.value + postId else _userLikedPostIds.value - postId
                _userDislikedPostIds.value = if (disliked) _userDislikedPostIds.value + postId else _userDislikedPostIds.value - postId
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update like" }
        }
    }

    fun toggleDislikePost(postId: String) {
        viewModelScope.launch {
            repository.toggleDislike(postId).onSuccess { (liked, disliked) ->
                _userLikedPostIds.value = if (liked) _userLikedPostIds.value + postId else _userLikedPostIds.value - postId
                _userDislikedPostIds.value = if (disliked) _userDislikedPostIds.value + postId else _userDislikedPostIds.value - postId
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update dislike" }
        }
    }

    fun toggleLikeActivePost() { _activePostId.value?.let(::toggleLikePost) }
    fun toggleDislikeActivePost() { _activePostId.value?.let(::toggleDislikePost) }
    fun recordShare(postId: String) { viewModelScope.launch { repository.recordShare(postId) } }

    fun addComment(postId: String, text: String) {
        viewModelScope.launch {
            repository.addComment(
                postId = postId,
                authorName = currentDisplayName(),
                authorPhotoUrl = currentUserPhotoUrl,
                text = text,
                authorVerified = isCurrentUserVerified()
            ).onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to post comment" }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to delete comment"
            }
        }
    }

    // Profiles & Follow
    fun updateOwnProfile(
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        interests: List<String>,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.updateOwnProfile(displayName, username, bio, countryCode, interests)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Profile updated"
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun toggleFollow(target: UserProfile) {
        viewModelScope.launch {
            m2Repository.toggleFollow(target, currentDisplayName(), currentUserPhotoUrl)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not update follow status" }
        }
    }

    // Open Public Publishing & Drafts
    fun publishPost(
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        languageTag: String,
        categoryId: String = "",
        subcategoryIds: List<String> = emptyList(),
        subcategoryNames: List<String> = emptyList(),
        countryCode: String = "",
        sourceDraftId: String? = null,
        onComplete: () -> Unit
    ) {
        if (currentUserProfile.value?.suspended == true) {
            _actionMessage.value = "Your account is currently suspended from publishing."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.publishPost(
                authorName = currentDisplayName(),
                type = type,
                title = title,
                description = description,
                bodyText = bodyText,
                mediaUrl = mediaUrl,
                thumbnailUrl = thumbnailUrl,
                category = category,
                durationSeconds = durationSeconds,
                languageTag = languageTag,
                categoryId = categoryId,
                subcategoryIds = subcategoryIds,
                subcategoryNames = subcategoryNames,
                authorUsername = currentUserProfile.value?.username ?: "",
                authorPhotoUrl = currentUserPhotoUrl ?: "",
                authorVerified = isCurrentUserVerified(),
                countryCode = countryCode
            )
            _isBusy.value = false
            res.onSuccess { postId ->
                if (!sourceDraftId.isNullOrBlank()) {
                    m2Repository.deleteDraft(sourceDraftId)
                }
                _editingDraft.value = null
                _actionMessage.value = "Published to Meldin!"
                launch {
                    m2Repository.notifyFollowersOfNewPost(currentUserId, currentDisplayName(), postId, title)
                }
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to publish post" }
        }
    }

    fun updatePost(
        postId: String,
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        categoryId: String = "",
        subcategoryIds: List<String> = emptyList(),
        subcategoryNames: List<String> = emptyList(),
        countryCode: String = "",
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePost(
                postId, type, title, description, bodyText, mediaUrl, thumbnailUrl,
                category, durationSeconds, categoryId, subcategoryIds, subcategoryNames, countryCode
            )
            _isBusy.value = false
            res.onSuccess {
                _editingPost.value = null
                _actionMessage.value = "Publication updated"
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update post" }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to delete post"
            }
        }
    }

    fun saveDraft(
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
        countryCode: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.saveDraft(
                draftId, type, title, description, bodyText, mediaUrl, thumbnailUrl,
                categoryId, category, subcategoryIds, subcategoryNames, durationSeconds, languageTag, countryCode
            )
            _isBusy.value = false
            res.onSuccess {
                _editingDraft.value = null
                _actionMessage.value = "Draft saved privately."
                onSaved()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save draft" }
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            m2Repository.deleteDraft(draftId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to delete draft"
            }
        }
    }

    // Verification
    fun submitVerificationApp(
        fullName: String,
        username: String,
        bio: String,
        reason: String,
        evidenceLinks: List<String>,
        additionalInfo: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.submitVerificationApplication(fullName, username, bio, reason, evidenceLinks, additionalInfo)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Verification application submitted."
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to submit application" }
        }
    }

    fun submitAdditionalVerificationInfo(
        app: VerificationApplication,
        additionalInfo: String,
        evidenceLinks: List<String>,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.submitAdditionalVerificationInfo(app, additionalInfo, evidenceLinks)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Additional information submitted."
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update application" }
        }
    }

    fun adminUpdateVerificationStatus(
        app: VerificationApplication,
        status: VerificationStatus,
        feedback: String,
        requestedInfo: String,
        internalNotes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.adminUpdateVerificationStatus(app, status, feedback, requestedInfo, internalNotes)
            _isBusy.value = false
            res.onSuccess { _actionMessage.value = "Updated status to ${status.name}" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update verification" }
        }
    }

    // Notifications
    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { m2Repository.markNotificationRead(notifId) }
    }

    fun markAllNotificationsRead() {
        val unread = notificationsState.value.filter { !it.read }.map { it.id }
        viewModelScope.launch { m2Repository.markAllNotificationsRead(unread) }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        viewModelScope.launch { m2Repository.saveNotificationPrefs(prefs) }
    }

    // Reports & Moderation
    fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        targetTitle: String,
        reason: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            m2Repository.submitReport(targetType, targetId, targetTitle, reason)
                .onSuccess {
                    _actionMessage.value = "Report submitted for review."
                    onComplete()
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to submit report" }
        }
    }

    fun adminResolveReport(reportId: String, status: ReportStatus, note: String) {
        viewModelScope.launch {
            m2Repository.adminResolveReport(reportId, status, note)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update report" }
        }
    }

    fun adminToggleSuspendUser(targetUid: String, suspend: Boolean) {
        viewModelScope.launch {
            m2Repository.adminSetUserSuspended(targetUid, suspend)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update user status" }
        }
    }

    fun adminModeratePost(postId: String, moderationStatus: String, reason: String = "") {
        viewModelScope.launch {
            m2Repository.adminModeratePost(postId, moderationStatus, reason)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to moderate post" }
        }
    }

    // Taxonomy
    fun seedDefaultCategories() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.seedDefaultCategories()
            _isBusy.value = false
            res.onSuccess { _actionMessage.value = "Default categories synced to Firestore." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to seed taxonomy" }
        }
    }

    fun adminSaveCategory(category: CategoryItem, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = m2Repository.adminSaveCategory(category)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Category saved."
                onComplete()
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save category" }
        }
    }

    // Private Studio
    fun createPrivateItem(
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createPrivateItem(type, title, description, bodyText, mediaUrl, thumbnailUrl, category, durationSeconds)
            _isBusy.value = false
            if (res.isSuccess) onComplete()
            else _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save private item"
        }
    }

    fun updatePrivateItem(
        itemId: String,
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePrivateItem(itemId, type, title, description, bodyText, mediaUrl, thumbnailUrl, category, durationSeconds)
            _isBusy.value = false
            if (res.isSuccess) onComplete()
            else _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update private item"
        }
    }

    fun deletePrivateItem(itemId: String) {
        viewModelScope.launch {
            repository.deletePrivateItem(itemId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to delete item"
            }
        }
    }

    // Admin Vault
    fun setAndUnlockAdminPassword(password: String, hasExisting: Boolean, onError: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAdminPassword(password, hasExisting)
            _isBusy.value = false
            if (res.isSuccess) _isAdminUnlocked.value = true
            else onError(res.exceptionOrNull()?.localizedMessage ?: "Failed to save password")
        }
    }

    fun verifyAndUnlockAdmin(password: String, onWrongPassword: () -> Unit) {
        val config = adminSecurityConfig.value ?: return
        if (SecurityHashUtil.verify(password, config.salt, config.passwordHash)) _isAdminUnlocked.value = true
        else onWrongPassword()
    }

    fun lockAdminDashboard() { _isAdminUnlocked.value = false }

    fun publishStarterPack() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishStarterPack(currentDisplayName()).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to publish starter showcase"
            }
            _isBusy.value = false
        }
    }
}
