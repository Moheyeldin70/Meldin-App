package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.PreferencesManager
import com.example.data.auth.attemptAutoSignIn
import com.example.data.model.ContentType
import com.example.data.model.Post
import com.example.data.model.ReportTargetType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.notifications.MeldinNotifications
import com.example.data.repository.Meldin2Repository
import com.example.data.repository.MeldinRepository
import com.example.localization.LocalMeldinStrings
import com.example.localization.SupportedLanguages
import com.example.localization.getStringsForLanguage
import com.example.ui.components.AccountScreen
import com.example.ui.components.AdminHubDialog
import com.example.ui.components.AuthScreen
import com.example.ui.components.ContentFeedScreen
import com.example.ui.components.CreatorProfileDialog
import com.example.ui.components.HomeFeedScreen
import com.example.ui.components.LibraryScreen
import com.example.ui.components.LocationSettingsDialog
import com.example.ui.components.MeldinSplashScreen
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.PostDetailDialog
import com.example.ui.components.PublishScreen
import com.example.ui.components.VerificationCenterDialog
import com.example.ui.components.parsePostIdFromDeepLink
import com.example.ui.components.resolveCountryCodeCoarse
import com.example.ui.theme.MeldinTheme
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.MeldinViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object MeldinRoutes {
    const val ROUTE_EXPLORE = "explore"
    const val ROUTE_PUBLISH = "publish"
    const val ROUTE_HOME = "home"
    const val ROUTE_LIBRARY = "library"
    const val ROUTE_ACCOUNT = "account"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkPostId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MeldinNotifications.ensureChannels(this)
        pendingDeepLinkPostId.value = parsePostIdFromDeepLink(intent)
        setContent {
            MeldinRoot(
                pendingDeepLinkPostId = pendingDeepLinkPostId.value,
                onDeepLinkConsumed = { pendingDeepLinkPostId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parsePostIdFromDeepLink(intent)?.let { postId ->
            pendingDeepLinkPostId.value = postId
        }
    }
}

@Composable
fun MeldinRoot(
    pendingDeepLinkPostId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }

    val themePreference by prefsManager.themePreference.collectAsStateWithLifecycle(ThemePreference.SYSTEM)
    val languageCode by prefsManager.languageCode.collectAsStateWithLifecycle("en")
    val countryCode by prefsManager.countryCode.collectAsStateWithLifecycle("")
    val locationDiscoveryEnabled by prefsManager.locationDiscoveryEnabled.collectAsStateWithLifecycle(false)
    val userInterests by prefsManager.userInterests.collectAsStateWithLifecycle(emptySet())
    val initialPermissionsRequested by prefsManager.initialPermissionsRequested.collectAsStateWithLifecycle(null)

    val strings = remember(languageCode) { getStringsForLanguage(languageCode) }
    val isRtl = remember(languageCode) {
        SupportedLanguages.firstOrNull { it.code == languageCode }?.isRtl == true
    }

    var showSplash by rememberSaveable { mutableStateOf(true) }

    val initialPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locationGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        if (locationGranted) {
            scope.launch {
                prefsManager.setLocationDiscoveryEnabled(true)
                val detected = resolveCountryCodeCoarse(context)
                if (!detected.isNullOrBlank()) {
                    prefsManager.setCountryCode(detected)
                }
            }
        }
    }

    LaunchedEffect(showSplash, initialPermissionsRequested) {
        if (!showSplash && initialPermissionsRequested == false) {
            prefsManager.setInitialPermissionsRequested(true)
            val toRequest = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
            if (toRequest.isNotEmpty()) {
                runCatching {
                    initialPermissionsLauncher.launch(toRequest.toTypedArray())
                }
            }
        }
    }

    val isFirebaseReady = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() || runCatching {
            FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    CompositionLocalProvider(
        LocalMeldinStrings provides strings,
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MeldinTheme(themePreference = themePreference) {
            AnimatedContent(
                targetState = showSplash,
                transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(380)) },
                label = "splash_to_app"
            ) { splashActive ->
                if (splashActive) {
                    MeldinSplashScreen(onFinished = { showSplash = false })
                } else if (!isFirebaseReady) {
                    FirebaseConfigMissingScreen()
                } else {
                    MeldinAuthenticatedHost(
                        themePreference = themePreference,
                        languageCode = languageCode,
                        countryCode = countryCode,
                        locationDiscoveryEnabled = locationDiscoveryEnabled,
                        userInterests = userInterests,
                        pendingDeepLinkPostId = pendingDeepLinkPostId,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        onChangeTheme = { pref -> scope.launch { prefsManager.setThemePreference(pref) } },
                        onSelectLanguage = { code -> scope.launch { prefsManager.setLanguageCode(code) } },
                        onSelectCountry = { code -> scope.launch { prefsManager.setCountryCode(code) } },
                        onSetLocationEnabled = { enabled -> scope.launch { prefsManager.setLocationDiscoveryEnabled(enabled) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun MeldinAuthenticatedHost(
    themePreference: ThemePreference,
    languageCode: String,
    countryCode: String,
    locationDiscoveryEnabled: Boolean,
    userInterests: Set<String>,
    pendingDeepLinkPostId: String?,
    onDeepLinkConsumed: () -> Unit,
    onChangeTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onSetLocationEnabled: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth, lifecycleOwner) {
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val refreshed = auth.currentUser
                if (currentUser?.uid != refreshed?.uid || (currentUser == null) != (refreshed == null)) {
                    currentUser = refreshed
                }
            }
        }
        currentUser = auth.currentUser
        auth.addAuthStateListener(authListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            auth.removeAuthStateListener(authListener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            runCatching {
                val credentialManager = CredentialManager.create(context)
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { currentUser = auth.currentUser },
                    onUnauthenticated = {},
                    scope = scope
                )
            }
        } else {
            currentUser = auth.currentUser
        }
    }

    val user = currentUser
    if (user == null || user.uid.isBlank()) {
        AuthScreen(
            themePreference = themePreference,
            currentLanguageCode = languageCode,
            onChangeTheme = onChangeTheme,
            onSelectLanguage = onSelectLanguage,
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedMeldinShell(
                user = user,
                themePreference = themePreference,
                currentLanguageCode = languageCode,
                selectedCountryCode = countryCode,
                locationDiscoveryEnabled = locationDiscoveryEnabled,
                userInterests = userInterests,
                pendingDeepLinkPostId = pendingDeepLinkPostId,
                onDeepLinkConsumed = onDeepLinkConsumed,
                onChangeTheme = onChangeTheme,
                onSelectLanguage = onSelectLanguage,
                onSelectCountry = onSelectCountry,
                onSetLocationEnabled = onSetLocationEnabled,
                onAccountSwitched = { currentUser = auth.currentUser }
            )
        }
    }
}

@Composable
private fun FirebaseConfigMissingScreen(
    detail: String = "This APK was built without app/google-services.json. Add app/google-services.json to your repository or set the GOOGLE_SERVICES_JSON secret in GitHub Actions and rebuild the APK."
) {
    val strings = LocalMeldinStrings.current
    Box(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.meldin_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                )
                Text(
                    text = "Firebase Configuration Missing",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedMeldinShell(
    user: FirebaseUser,
    themePreference: ThemePreference,
    currentLanguageCode: String,
    selectedCountryCode: String,
    locationDiscoveryEnabled: Boolean,
    userInterests: Set<String>,
    pendingDeepLinkPostId: String?,
    onDeepLinkConsumed: () -> Unit,
    onChangeTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onSetLocationEnabled: (Boolean) -> Unit,
    onAccountSwitched: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalMeldinStrings.current
    val uid = user.uid
    val displayName = user.displayName?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")
        ?: "Meldin Member"
    val photoUrl = user.photoUrl?.toString()

    val firestoreResult = remember(context) {
        runCatching {
            val databaseId = context.getString(R.string.firestore_database_id)
            require(databaseId.isNotBlank()) { "firestore_database_id is blank" }
            FirebaseFirestore.getInstance(databaseId)
        }
    }
    firestoreResult.exceptionOrNull()?.let { err ->
        FirebaseConfigMissingScreen(err.localizedMessage ?: "Failed to initialize Firestore database.")
        return
    }
    val db = firestoreResult.getOrThrow()

    val viewModel: MeldinViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                checkNotNull(this[APPLICATION_KEY])
                MeldinViewModel(
                    repository = MeldinRepository(db),
                    m2Repository = Meldin2Repository(db),
                    currentUserId = uid,
                    currentUserName = displayName,
                    currentUserEmail = user.email,
                    isEmailVerified = user.isEmailVerified,
                    currentUserPhotoUrl = photoUrl
                )
            }
        }
    )

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val savedPostsState by viewModel.savedPostsState.collectAsStateWithLifecycle()
    val privateItemsState by viewModel.privateItemsState.collectAsStateWithLifecycle()
    val profiles by viewModel.profilesState.collectAsStateWithLifecycle()
    val currentUserProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val categories by viewModel.categoriesState.collectAsStateWithLifecycle()
    val drafts by viewModel.draftsState.collectAsStateWithLifecycle()
    val myVerificationApps by viewModel.myVerificationApps.collectAsStateWithLifecycle()
    val allVerificationApps by viewModel.allVerificationApps.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val notifPrefs by viewModel.notificationPrefs.collectAsStateWithLifecycle()
    val reports by viewModel.reportsState.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val adminConfig by viewModel.adminSecurityConfig.collectAsStateWithLifecycle()
    val feedFilter by viewModel.feedFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val activePostId by viewModel.activePostId.collectAsStateWithLifecycle()
    val activeProfileUserId by viewModel.activeProfileUserId.collectAsStateWithLifecycle()
    val activeProfileFollowers by viewModel.activeProfileFollowers.collectAsStateWithLifecycle()
    val editingPost by viewModel.editingPost.collectAsStateWithLifecycle()
    val editingDraft by viewModel.editingDraft.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val isActivePostLiked by viewModel.isActivePostLiked.collectAsStateWithLifecycle()
    val isActivePostDisliked by viewModel.isActivePostDisliked.collectAsStateWithLifecycle()
    val userLikedPostIds by viewModel.userLikedPostIds.collectAsStateWithLifecycle()
    val userDislikedPostIds by viewModel.userDislikedPostIds.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.takeIf { it.isNotBlank() }?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    LaunchedEffect(pendingDeepLinkPostId) {
        if (!pendingDeepLinkPostId.isNullOrBlank()) {
            viewModel.openPost(pendingDeepLinkPostId)
            onDeepLinkConsumed()
        }
    }

    var showNotifications by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showVerificationCenter by remember { mutableStateOf(false) }
    var showAdminHub by remember { mutableStateOf(false) }
    var reportingPost by remember { mutableStateOf<Post?>(null) }
    var fallbackPost by remember { mutableStateOf<Post?>(null) }
    var libraryInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    var exploreFormatIndex by rememberSaveable { mutableIntStateOf(0) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val myPublishedPosts = remember(allPosts, uid) { allPosts.filter { it.authorId == uid } }
    val savedPostIds = remember(savedPostsState) {
        (savedPostsState as? UiState.Success)?.data?.map { it.postId }?.toSet() ?: emptySet()
    }

    // 5 balanced tabs with HOME FEED strictly CENTERED at index 2!
    val bottomNavItems = remember(strings) {
        listOf(
            BottomNavItem(MeldinRoutes.ROUTE_EXPLORE, strings.explore, Icons.Filled.Explore, Icons.Outlined.Explore),
            BottomNavItem(MeldinRoutes.ROUTE_PUBLISH, strings.publishTab, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
            BottomNavItem(MeldinRoutes.ROUTE_HOME, strings.home, Icons.Filled.Home, Icons.Outlined.Home),
            BottomNavItem(MeldinRoutes.ROUTE_LIBRARY, strings.library, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks),
            BottomNavItem(MeldinRoutes.ROUTE_ACCOUNT, strings.account, Icons.Filled.Person, Icons.Outlined.Person)
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        bottomNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(item.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, fontSize = 10.sp)
                                },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        bottomNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = MeldinRoutes.ROUTE_HOME,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = { fadeIn(tween(220)) },
                        exitTransition = { fadeOut(tween(180)) }
                    ) {
                        // Index 0: Explore (Long/Short/Images/Articles)
                        composable(MeldinRoutes.ROUTE_EXPLORE) {
                            val formatTabs = listOf(
                                ContentType.LONG_VIDEO to strings.longVideos,
                                ContentType.SHORT_VIDEO to strings.shortVideos,
                                ContentType.IMAGE to strings.images,
                                ContentType.ARTICLE to strings.articles
                            )
                            Column(modifier = Modifier.fillMaxSize()) {
                                ScrollableTabRow(selectedTabIndex = exploreFormatIndex, edgePadding = 12.dp) {
                                    formatTabs.forEachIndexed { idx, (_, title) ->
                                        Tab(
                                            selected = exploreFormatIndex == idx,
                                            onClick = { exploreFormatIndex = idx },
                                            text = { Text(title, maxLines = 1) }
                                        )
                                    }
                                }
                                ContentFeedScreen(
                                    contentType = formatTabs[exploreFormatIndex].first,
                                    postsState = postsState,
                                    savedPostIds = savedPostIds,
                                    likedPostIds = userLikedPostIds,
                                    dislikedPostIds = userDislikedPostIds,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectCategory = viewModel::selectCategory,
                                    onOpenPost = { post ->
                                        fallbackPost = post
                                        viewModel.openPost(post.id)
                                    },
                                    onToggleSave = viewModel::toggleSavePost,
                                    onToggleLike = { post -> viewModel.toggleLikePost(post.id) },
                                    onToggleDislike = { post -> viewModel.toggleDislikePost(post.id) },
                                    onSharePost = { post -> viewModel.recordShare(post.id) },
                                    onNavigateToPrivateStudio = {
                                        libraryInitialSubTab = 1
                                        navigateToTab(MeldinRoutes.ROUTE_LIBRARY)
                                    },
                                    onOpenAccount = { navigateToTab(MeldinRoutes.ROUTE_ACCOUNT) },
                                    onRetryPosts = viewModel::retryPosts,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Index 1: Open Public Publishing + Drafts + My Posts
                        composable(MeldinRoutes.ROUTE_PUBLISH) {
                            PublishScreen(
                                categories = categories,
                                drafts = drafts,
                                myPublishedPosts = myPublishedPosts,
                                editingPost = editingPost,
                                editingDraft = editingDraft,
                                isSuspended = currentUserProfile?.suspended == true,
                                isBusy = isBusy,
                                defaultCountryCode = selectedCountryCode,
                                languageCode = currentLanguageCode,
                                onPublishNew = { type, title, desc, body, media, thumb, cat, dur, lang, catId, subIds, subNames, cCode, draftId, done ->
                                    viewModel.publishPost(type, title, desc, body, media, thumb, cat, dur, lang, catId, subIds, subNames, cCode, draftId) {
                                        done()
                                        navigateToTab(MeldinRoutes.ROUTE_HOME)
                                    }
                                },
                                onUpdatePost = viewModel::updatePost,
                                onSaveDraft = viewModel::saveDraft,
                                onDeleteDraft = viewModel::deleteDraft,
                                onEditPost = { viewModel.startEditingPost(it) },
                                onDeletePost = viewModel::deletePost,
                                onEditDraft = { viewModel.startEditingDraft(it) },
                                onClearEditing = { viewModel.startEditingPost(null) }
                            )
                        }

                        // Index 2 (CENTER): Personalized Home Feed
                        composable(MeldinRoutes.ROUTE_HOME) {
                            HomeFeedScreen(
                                currentUserId = uid,
                                postsState = postsState,
                                profiles = profiles,
                                followingIds = followingIds,
                                savedPostIds = savedPostIds,
                                likedPostIds = userLikedPostIds,
                                dislikedPostIds = userDislikedPostIds,
                                feedFilter = feedFilter,
                                userInterests = userInterests + (currentUserProfile?.interests ?: emptyList()),
                                selectedCountryCode = selectedCountryCode,
                                locationDiscoveryEnabled = locationDiscoveryEnabled,
                                searchQuery = searchQuery,
                                unreadNotificationsCount = unreadNotifCount,
                                languageCode = currentLanguageCode,
                                onSelectFilter = viewModel::selectFeedFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onOpenNotifications = { showNotifications = true },
                                onOpenLocationSettings = { showLocationDialog = true },
                                onOpenPost = { post ->
                                    fallbackPost = post
                                    viewModel.openPost(post.id)
                                },
                                onOpenCreatorProfile = { viewModel.openCreatorProfile(it) },
                                onToggleFollow = viewModel::toggleFollow,
                                onToggleLike = { viewModel.toggleLikePost(it.id) },
                                onToggleDislike = { viewModel.toggleDislikePost(it.id) },
                                onToggleSave = viewModel::toggleSavePost,
                                onSharePost = { viewModel.recordShare(it.id) },
                                onReportPost = { reportingPost = it },
                                onRetryPosts = viewModel::retryPosts
                            )
                        }

                        // Index 3: Library & Private Studio
                        composable(MeldinRoutes.ROUTE_LIBRARY) {
                            LibraryScreen(
                                savedPostsState = savedPostsState,
                                privateItemsState = privateItemsState,
                                allPosts = allPosts,
                                initialSubTab = libraryInitialSubTab,
                                isBusy = isBusy,
                                onOpenPost = { post ->
                                    fallbackPost = post
                                    viewModel.openPost(post.id)
                                },
                                onUnsavePost = { saved ->
                                    viewModel.toggleSavePost(Post(id = saved.postId, title = saved.title, type = saved.type), true)
                                },
                                onCreatePrivateItem = viewModel::createPrivateItem,
                                onUpdatePrivateItem = viewModel::updatePrivateItem,
                                onDeletePrivateItem = viewModel::deletePrivateItem,
                                onOpenAccount = { navigateToTab(MeldinRoutes.ROUTE_ACCOUNT) }
                            )
                        }

                        // Index 4: Account, Verification, Notifications, Location, Appearance, Language & Admin Hub
                        composable(MeldinRoutes.ROUTE_ACCOUNT) {
                            AccountScreen(
                                userName = currentUserProfile?.displayName?.ifBlank { displayName } ?: displayName,
                                userEmail = user.email,
                                userPhotoUrl = photoUrl,
                                isAdmin = isAdmin,
                                isAdminUnlocked = isAdminUnlocked,
                                adminConfig = adminConfig,
                                postsState = postsState,
                                isBusy = isBusy,
                                themePreference = themePreference,
                                currentLanguageCode = currentLanguageCode,
                                onChangeTheme = onChangeTheme,
                                onSelectLanguage = onSelectLanguage,
                                onVerifyAdminPassword = viewModel::verifyAndUnlockAdmin,
                                onSetAdminPassword = viewModel::setAndUnlockAdminPassword,
                                onLockAdmin = viewModel::lockAdminDashboard,
                                onPublishPost = { type, title, desc, body, media, thumb, cat, dur, lang, done ->
                                    viewModel.publishPost(type, title, desc, body, media, thumb, cat, dur, lang, onComplete = done)
                                },
                                onUpdatePost = { id, type, title, desc, body, media, thumb, cat, dur, done ->
                                    viewModel.updatePost(id, type, title, desc, body, media, thumb, cat, dur, onComplete = done)
                                },
                                onDeletePost = viewModel::deletePost,
                                onPublishStarterPack = viewModel::publishStarterPack,
                                onAccountSwitched = onAccountSwitched,
                                userProfile = currentUserProfile,
                                unreadNotificationsCount = unreadNotifCount,
                                onOpenVerification = { showVerificationCenter = true },
                                onOpenNotifications = { showNotifications = true },
                                onOpenLocationSettings = { showLocationDialog = true },
                                onOpenAdminHub = { showAdminHub = true },
                                onEditProfile = { name, username, bio, cCode, interests ->
                                    viewModel.updateOwnProfile(name, username, bio, cCode, interests)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Active Post Detail Dialog
    val activePost = activePostId?.let { id ->
        allPosts.firstOrNull { it.id == id } ?: fallbackPost?.takeIf { it.id == id }
    }
    if (activePost != null) {
        val authorProfile = profiles.firstOrNull { (it.uid.ifBlank { it.id }) == activePost.authorId }
        PostDetailDialog(
            post = activePost,
            isLiked = isActivePostLiked,
            isDisliked = isActivePostDisliked,
            isSaved = activePost.id in savedPostIds,
            isFollowingAuthor = activePost.authorId in followingIds,
            commentsState = activeCommentsState,
            currentUserId = uid,
            isAdmin = isAdmin,
            onToggleLike = viewModel::toggleLikeActivePost,
            onToggleDislike = viewModel::toggleDislikeActivePost,
            onToggleSave = { viewModel.toggleSavePost(activePost, activePost.id in savedPostIds) },
            onSharePost = { viewModel.recordShare(activePost.id) },
            onOpenAuthorProfile = { viewModel.openCreatorProfile(activePost.authorId) },
            onToggleFollowAuthor = {
                viewModel.toggleFollow(
                    authorProfile ?: UserProfile(
                        id = activePost.authorId,
                        uid = activePost.authorId,
                        displayName = activePost.authorName,
                        photoUrl = activePost.authorPhotoUrl,
                        verified = activePost.authorVerified
                    )
                )
            },
            onReportPost = { reason ->
                viewModel.submitReport(ReportTargetType.POST, activePost.id, activePost.title, reason)
            },
            onAddComment = { text -> viewModel.addComment(activePost.id, text) },
            onDeleteComment = { commentId -> viewModel.deleteComment(activePost.id, commentId) },
            onDismiss = {
                fallbackPost = null
                viewModel.closePost()
            }
        )
    }

    // Public Creator Profile Dialog
    activeProfileUserId?.let { targetUid ->
        val profile = profiles.firstOrNull { (it.uid.ifBlank { it.id }) == targetUid }
            ?: allPosts.firstOrNull { it.authorId == targetUid }?.let {
                UserProfile(id = targetUid, uid = targetUid, displayName = it.authorName, photoUrl = it.authorPhotoUrl, verified = it.authorVerified)
            }
        if (profile != null) {
            CreatorProfileDialog(
                profile = profile,
                posts = allPosts.filter { it.authorId == targetUid },
                followers = activeProfileFollowers,
                isOwnProfile = targetUid == uid,
                isFollowing = targetUid in followingIds,
                languageCode = currentLanguageCode,
                onToggleFollow = { viewModel.toggleFollow(profile) },
                onOpenPost = { post ->
                    viewModel.closeCreatorProfile()
                    fallbackPost = post
                    viewModel.openPost(post.id)
                },
                onDismiss = viewModel::closeCreatorProfile
            )
        }
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            prefs = notifPrefs,
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onUpdatePrefs = viewModel::updateNotificationPrefs,
            onOpenPost = { postId -> viewModel.openPost(postId) },
            onOpenProfile = { userId -> viewModel.openCreatorProfile(userId) },
            onDismiss = { showNotifications = false }
        )
    }

    if (showLocationDialog) {
        LocationSettingsDialog(
            locationDiscoveryEnabled = locationDiscoveryEnabled,
            selectedCountryCode = selectedCountryCode,
            languageCode = currentLanguageCode,
            onSetEnabled = onSetLocationEnabled,
            onSelectCountry = onSelectCountry,
            onDismiss = { showLocationDialog = false }
        )
    }

    if (showVerificationCenter) {
        VerificationCenterDialog(
            profile = currentUserProfile,
            applications = myVerificationApps,
            defaultFullName = displayName,
            isBusy = isBusy,
            onSubmit = { fullName, username, bio, reason, links, info ->
                viewModel.submitVerificationApp(fullName, username, bio, reason, links, info)
            },
            onSubmitAdditionalInfo = { app, info, links ->
                viewModel.submitAdditionalVerificationInfo(app, info, links)
            },
            onDismiss = { showVerificationCenter = false }
        )
    }

    if (showAdminHub && isAdmin) {
        AdminHubDialog(
            posts = allPosts,
            profiles = profiles,
            categories = categories,
            verificationApps = allVerificationApps,
            reports = reports,
            auditLogs = auditLogs,
            languageCode = currentLanguageCode,
            onLockAndClose = {
                viewModel.lockAdminDashboard()
                showAdminHub = false
            },
            onPublishStarterPack = viewModel::publishStarterPack,
            onSeedTaxonomy = viewModel::seedDefaultCategories,
            onSaveCategory = { viewModel.adminSaveCategory(it) },
            onUpdateVerificationStatus = viewModel::adminUpdateVerificationStatus,
            onToggleSuspendUser = viewModel::adminToggleSuspendUser,
            onModeratePost = { postId, status -> viewModel.adminModeratePost(postId, status) },
            onDeletePost = viewModel::deletePost,
            onResolveReport = viewModel::adminResolveReport,
            onDismiss = { showAdminHub = false }
        )
    }

    reportingPost?.let { post ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportingPost = null },
            title = { Text(strings.reportContent) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 1000) reason = it },
                    placeholder = { Text(strings.reportReasonHint) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport(ReportTargetType.POST, post.id, post.title, reason.trim())
                        reportingPost = null
                    },
                    enabled = reason.trim().length >= 5
                ) { Text(strings.reportContent) }
            },
            dismissButton = {
                TextButton(onClick = { reportingPost = null }) { Text(strings.cancel) }
            }
        )
    }
}
