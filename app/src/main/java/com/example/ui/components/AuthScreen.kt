package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.auth.AuthProviderIds
import com.example.data.auth.handlePendingOAuthResult
import com.example.data.auth.isFacebookConfigured
import com.example.data.auth.onFacebookSignInClicked
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.auth.onOAuthProviderSignInClicked
import com.facebook.CallbackManager
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.example.localization.LocalMeldinStrings
import com.example.localization.SupportedLanguages
import com.example.ui.theme.ThemePreference

@Composable
fun AuthScreen(
    themePreference: ThemePreference,
    currentLanguageCode: String,
    onChangeTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val strings = LocalMeldinStrings.current

    var activeProviderLoading by remember { mutableStateOf<String?>(null) }
    var isEmailBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var facebookSetupMessage by remember { mutableStateOf<String?>(null) }
    val facebookConfigured = remember(context) { isFacebookConfigured(context) }
    val facebookCallbackManager = remember(facebookConfigured) {
        if (facebookConfigured) CallbackManager.Factory.create() else null
    }

    val isBusy = activeProviderLoading != null || isEmailBusy

    DisposableEffect(facebookCallbackManager) {
        onDispose {
            if (facebookCallbackManager != null && FacebookSdk.isFullyInitialized()) {
                runCatching { LoginManager.getInstance().unregisterCallback(facebookCallbackManager) }
            }
        }
    }

    // Resume any pending OAuth browser sign-in flow after process recreation.
    LaunchedEffect(Unit) {
        handlePendingOAuthResult(
            onAuthSuccess = onAuthSuccess,
            onAuthError = { msg -> errorMessage = msg }
        )
    }

    fun startOAuth(providerId: String, displayName: String) {
        errorMessage = null
        activeProviderLoading = providerId
        onOAuthProviderSignInClicked(
            context = context,
            providerId = providerId,
            providerDisplayName = displayName,
            onAuthSuccess = {
                activeProviderLoading = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                activeProviderLoading = null
                errorMessage = msg
            },
            onAuthCancelled = {
                activeProviderLoading = null
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Language + Theme Quick Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val langName = SupportedLanguages.firstOrNull { it.code == currentLanguageCode }?.nativeName ?: "English"
                FilledTonalButton(
                    onClick = { showLanguageDialog = true },
                    modifier = Modifier.testTag("auth_language_button")
                ) {
                    Icon(Icons.Filled.Language, contentDescription = strings.languageLabel, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(langName, style = MaterialTheme.typography.labelLarge)
                }

                val nextTheme = when (themePreference) {
                    ThemePreference.SYSTEM -> ThemePreference.DARK
                    ThemePreference.DARK -> ThemePreference.LIGHT
                    ThemePreference.LIGHT -> ThemePreference.SYSTEM
                }
                val themeIcon = if (themePreference == ThemePreference.DARK) Icons.Filled.DarkMode else Icons.Filled.LightMode
                val themeLabel = when (themePreference) {
                    ThemePreference.SYSTEM -> strings.themeSystem
                    ThemePreference.LIGHT -> strings.themeLight
                    ThemePreference.DARK -> strings.themeDark
                }
                FilledTonalButton(
                    onClick = { onChangeTheme(nextTheme) },
                    modifier = Modifier.testTag("auth_theme_button")
                ) {
                    Icon(themeIcon, contentDescription = strings.appearance, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(themeLabel, style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.meldin_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = strings.signInTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Default primary sign-in method: Email & Password inline card
                EmailAuthForm(
                    enabled = activeProviderLoading == null,
                    onBusyChanged = { busy -> isEmailBusy = busy },
                    onAuthSuccess = onAuthSuccess
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Divider separating default Email form from alternative logo options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = strings.orContinueWith,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Alternative sign-in options side-by-side with crisp brand logos
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProviderLogoTile(
                        contentDescription = strings.signInWithGoogle,
                        isLoading = activeProviderLoading == "google.com",
                        enabled = !isBusy,
                        testTag = "google_sign_in_button",
                        modifier = Modifier.weight(1f),
                        logo = { GoogleBrandBadge(size = 26.dp) },
                        onClick = {
                            errorMessage = null
                            val cm = credentialManager
                            if (cm == null) {
                                errorMessage = "Google Credential Manager is unavailable on this device."
                                return@ProviderLogoTile
                            }
                            activeProviderLoading = "google.com"
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = cm,
                                onAuthSuccess = {
                                    activeProviderLoading = null
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    activeProviderLoading = null
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    activeProviderLoading = null
                                }
                            )
                        }
                    )

                    ProviderLogoTile(
                        contentDescription = strings.signInWithMicrosoft,
                        isLoading = activeProviderLoading == AuthProviderIds.MICROSOFT,
                        enabled = !isBusy,
                        testTag = "microsoft_sign_in_button",
                        modifier = Modifier.weight(1f),
                        logo = { MicrosoftBrandBadge(size = 23.dp) },
                        onClick = { startOAuth(AuthProviderIds.MICROSOFT, "Microsoft") }
                    )

                    ProviderLogoTile(
                        contentDescription = strings.signInWithFacebook,
                        isLoading = activeProviderLoading == AuthProviderIds.FACEBOOK,
                        enabled = !isBusy,
                        testTag = "facebook_sign_in_button",
                        modifier = Modifier.weight(1f),
                        logo = { FacebookBrandBadge(size = 27.dp) },
                        onClick = {
                            errorMessage = null
                            if (facebookCallbackManager == null) {
                                facebookSetupMessage =
                                    "Facebook Login requires your Meta Developer credentials before it can open:\n" +
                                        "1. Create an app at developers.facebook.com and enable Facebook Login.\n" +
                                        "2. Add your Android package (${context.packageName}) and release/debug Key Hash.\n" +
                                        "3. Enable Facebook in Firebase Console → Authentication → Sign-in method (App ID & App Secret).\n" +
                                        "   OAuth Redirect URI: https://gen-lang-client-0262354371.firebaseapp.com/__/auth/handler\n" +
                                        "4. Provide FACEBOOK_APP_ID and FACEBOOK_CLIENT_TOKEN in AI Studio Secrets, then rebuild."
                                return@ProviderLogoTile
                            }
                            activeProviderLoading = AuthProviderIds.FACEBOOK
                            onFacebookSignInClicked(
                                context = context,
                                callbackManager = facebookCallbackManager,
                                onAuthSuccess = {
                                    activeProviderLoading = null
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    activeProviderLoading = null
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    activeProviderLoading = null
                                },
                                onConfigurationRequired = { msg ->
                                    activeProviderLoading = null
                                    facebookSetupMessage = msg
                                }
                            )
                        }
                    )

                    ProviderLogoTile(
                        contentDescription = strings.signInWithYahoo,
                        isLoading = activeProviderLoading == AuthProviderIds.YAHOO,
                        enabled = !isBusy,
                        testTag = "yahoo_sign_in_button",
                        modifier = Modifier.weight(1f),
                        logo = { YahooBrandBadge(size = 27.dp) },
                        onClick = { startOAuth(AuthProviderIds.YAHOO, "Yahoo") }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = strings.multiProviderSignInNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentCode = currentLanguageCode,
            onSelect = { code ->
                onSelectLanguage(code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (facebookSetupMessage != null) {
        ProviderSetupInfoDialog(
            title = strings.facebookSetupTitle,
            message = facebookSetupMessage!!,
            onDismiss = { facebookSetupMessage = null }
        )
    }
}

@Composable
private fun ProviderLogoTile(
    contentDescription: String,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    logo: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier
            .height(56.dp)
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                logo()
            }
        }
    }
}
