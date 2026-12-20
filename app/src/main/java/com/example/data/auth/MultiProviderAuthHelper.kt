package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.result.ActivityResultRegistryOwner
import com.example.BuildConfig
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.firebase.Firebase
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val MULTI_AUTH_TAG = "MultiProviderAuth"
internal const val FIREBASE_AUTH_REDIRECT_URL =
    "https://gen-lang-client-0262354371.firebaseapp.com/__/auth/handler"

object AuthProviderIds {
    const val MICROSOFT = "microsoft.com"
    const val YAHOO = "yahoo.com"
    const val FACEBOOK = "facebook.com"
}

private tailrec fun Context.resolveActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.resolveActivity()
    else -> null
}

internal fun formatProviderAuthError(
    providerDisplayName: String,
    e: Throwable,
    isOAuthWebProvider: Boolean = false
): String {
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val raw = e.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "${e::class.java.simpleName}"
    val lower = raw.lowercase()
    val codeLower = authCode.lowercase()

    return when {
        codeLower.contains("operation-not-allowed") ||
            codeLower.contains("operation_not_allowed") ||
            lower.contains("operation-not-allowed") ||
            lower.contains("operation_not_allowed") ||
            lower.contains("operation is not allowed") ||
            lower.contains("not enabled") ||
            lower.contains("configuration_not_found") -> {
            val redirectHint = if (isOAuthWebProvider) {
                "\nRedirect / Callback URL: $FIREBASE_AUTH_REDIRECT_URL"
            } else {
                ""
            }
            "$providerDisplayName is not enabled yet in Firebase Console.\nEnable it under Authentication → Sign-in method → $providerDisplayName.$redirectHint"
        }

        codeLower.contains("invalid-credential") ||
            codeLower.contains("wrong-password") ||
            lower.contains("invalid_login_credentials") ->
            "Invalid email/credentials or password. Please check your details and try again."

        codeLower.contains("user-not-found") ->
            "No account found with this email address. Switch to Create Account to sign up."

        codeLower.contains("email-already-in-use") ->
            "An account with this email already exists. Switch to Sign In instead."

        codeLower.contains("weak-password") ->
            "Password is too weak. Please use at least 6 characters."

        codeLower.contains("invalid-email") ->
            "Please enter a valid email address."

        codeLower.contains("account-exists-with-different-credential") ->
            "An account already exists with the same email using a different sign-in provider. Sign in using your original provider."

        codeLower.contains("network") || lower.contains("network") ->
            "Network error. Please check your internet connection and try again."

        codeLower.contains("too-many-requests") || e is FirebaseTooManyRequestsException ->
            "Too many attempts right now. Please wait a few minutes and try again."

        else -> raw
    }
}

private fun isOAuthCancelledError(e: Throwable): Boolean {
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty().lowercase()
    val msg = e.localizedMessage.orEmpty().lowercase()
    return authCode.contains("web-context-canceled") ||
        msg.contains("cancelled") ||
        msg.contains("canceled") && !msg.contains("configuration")
}

/**
 * Completes any pending OAuth web sign-in flow after process recreation.
 */
fun handlePendingOAuthResult(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val pending = Firebase.auth.pendingAuthResult ?: return
    pending
        .addOnSuccessListener { onAuthSuccess() }
        .addOnFailureListener { e ->
            if (!isOAuthCancelledError(e)) {
                Log.w(MULTI_AUTH_TAG, "Pending OAuth sign-in failed", e)
                onAuthError(formatProviderAuthError("OAuth provider", e, isOAuthWebProvider = true))
            }
        }
}

/**
 * Starts Firebase OAuth web sign-in for Microsoft ("microsoft.com") or Yahoo ("yahoo.com").
 */
fun onOAuthProviderSignInClicked(
    context: Context,
    providerId: String,
    providerDisplayName: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.resolveActivity()
    if (activity == null) {
        onAuthError("Unable to open sign-in browser for $providerDisplayName.")
        return
    }

    val auth = Firebase.auth
    val pending = auth.pendingAuthResult
    if (pending != null) {
        pending
            .addOnSuccessListener { onAuthSuccess() }
            .addOnFailureListener { e ->
                if (isOAuthCancelledError(e)) {
                    onAuthCancelled()
                } else {
                    Log.e(MULTI_AUTH_TAG, "$providerDisplayName pending auth failed", e)
                    onAuthError(formatProviderAuthError(providerDisplayName, e, isOAuthWebProvider = true))
                }
            }
        return
    }

    val providerBuilder = OAuthProvider.newBuilder(providerId)
    if (providerId == AuthProviderIds.MICROSOFT) {
        providerBuilder.addCustomParameter("prompt", "select_account")
    }
    if (providerId == AuthProviderIds.YAHOO) {
        providerBuilder.setScopes(listOf("email", "profile"))
    }

    runCatching {
        auth.startActivityForSignInWithProvider(activity, providerBuilder.build())
            .addOnSuccessListener { onAuthSuccess() }
            .addOnFailureListener { e ->
                if (isOAuthCancelledError(e)) {
                    onAuthCancelled()
                } else {
                    Log.e(MULTI_AUTH_TAG, "$providerDisplayName sign-in failed", e)
                    onAuthError(formatProviderAuthError(providerDisplayName, e, isOAuthWebProvider = true))
                }
            }
    }.onFailure { e ->
        Log.e(MULTI_AUTH_TAG, "Failed launching $providerDisplayName sign-in", e)
        onAuthError(formatProviderAuthError(providerDisplayName, e, isOAuthWebProvider = true))
    }
}

private fun sanitizeCredential(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.isBlank() || trimmed.startsWith("YOUR_", ignoreCase = true)) "" else trimmed
}

private fun resolveFacebookCredentials(context: Context): Pair<String, String> {
    val resAppId = context.resources.getIdentifier("facebook_app_id", "string", context.packageName)
        .takeIf { it != 0 }
        ?.let { runCatching { context.getString(it) }.getOrNull() }
    val resClientToken = context.resources.getIdentifier("facebook_client_token", "string", context.packageName)
        .takeIf { it != 0 }
        ?.let { runCatching { context.getString(it) }.getOrNull() }

    val appId = sanitizeCredential(BuildConfig.FACEBOOK_APP_ID).ifBlank { sanitizeCredential(resAppId) }
    val clientToken = sanitizeCredential(BuildConfig.FACEBOOK_CLIENT_TOKEN).ifBlank { sanitizeCredential(resClientToken) }
    return appId to clientToken
}

/**
 * Checks whether valid Facebook Login credentials are configured via Secrets / BuildConfig
 * or generated string resources (`facebook_app_id` and `facebook_client_token`).
 */
fun isFacebookConfigured(context: Context): Boolean {
    val (appId, clientToken) = resolveFacebookCredentials(context)
    return appId.isNotBlank() && clientToken.isNotBlank()
}

private fun ensureFacebookSdkInitialized(context: Context): Boolean {
    val (appId, clientToken) = resolveFacebookCredentials(context)
    if (appId.isBlank() || clientToken.isBlank()) return false
    return runCatching {
        FacebookSdk.setApplicationId(appId)
        FacebookSdk.setClientToken(clientToken)
        FacebookSdk.setAutoInitEnabled(true)
        FacebookSdk.setAutoLogAppEventsEnabled(false)
        FacebookSdk.setAdvertiserIDCollectionEnabled(false)
        if (!FacebookSdk.isInitialized()) {
            @Suppress("DEPRECATION")
            FacebookSdk.sdkInitialize(context.applicationContext)
        }
        if (!FacebookSdk.isFullyInitialized()) {
            FacebookSdk.fullyInitialize()
        }
        FacebookSdk.isFullyInitialized()
    }.onFailure { e ->
        Log.e(MULTI_AUTH_TAG, "Failed to initialize Facebook SDK", e)
    }.getOrDefault(false)
}

fun onFacebookSignInClicked(
    context: Context,
    callbackManager: CallbackManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
    onConfigurationRequired: (String) -> Unit
) {
    if (!isFacebookConfigured(context)) {
        onConfigurationRequired(
            "Facebook Login requires your Meta Developer credentials before it can open:\n" +
                "1. Create an app at developers.facebook.com and enable Facebook Login.\n" +
                "2. Add your Android package (${context.packageName}) and release/debug Key Hash.\n" +
                "3. Enable Facebook in Firebase Console → Authentication → Sign-in method (App ID & App Secret).\n" +
                "   OAuth Redirect URI: $FIREBASE_AUTH_REDIRECT_URL\n" +
                "4. Provide FACEBOOK_APP_ID and FACEBOOK_CLIENT_TOKEN in AI Studio Secrets, then rebuild."
        )
        return
    }

    if (!ensureFacebookSdkInitialized(context)) {
        onAuthError("Failed to initialize Facebook Login SDK. Verify FACEBOOK_APP_ID and FACEBOOK_CLIENT_TOKEN.")
        return
    }

    val activity = context.resolveActivity()
    val registryOwner = activity as? ActivityResultRegistryOwner
    if (registryOwner == null) {
        onAuthError("Unable to open Facebook Login on this screen.")
        return
    }

    val loginManager = LoginManager.getInstance()
    loginManager.unregisterCallback(callbackManager)
    loginManager.registerCallback(
        callbackManager,
        object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                val credential = FacebookAuthProvider.getCredential(result.accessToken.token)
                Firebase.auth.signInWithCredential(credential)
                    .addOnSuccessListener { onAuthSuccess() }
                    .addOnFailureListener { e ->
                        Log.e(MULTI_AUTH_TAG, "Firebase Facebook credential sign-in failed", e)
                        onAuthError(formatProviderAuthError("Facebook", e, isOAuthWebProvider = true))
                    }
            }

            override fun onCancel() {
                onAuthCancelled()
            }

            override fun onError(error: FacebookException) {
                Log.e(MULTI_AUTH_TAG, "Facebook SDK login failed", error)
                onAuthError(formatProviderAuthError("Facebook", error, isOAuthWebProvider = true))
            }
        }
    )

    runCatching {
        loginManager.logInWithReadPermissions(
            registryOwner,
            callbackManager,
            listOf("email", "public_profile")
        )
    }.onFailure { e ->
        Log.e(MULTI_AUTH_TAG, "Failed launching Facebook Login flow", e)
        onAuthError(formatProviderAuthError("Facebook", e, isOAuthWebProvider = true))
    }
}

fun signInWithEmailPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val trimmedEmail = email.trim()
    if (trimmedEmail.isBlank() || !trimmedEmail.contains("@")) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.isBlank()) {
        onAuthError("Please enter your password.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(trimmedEmail, password).await()
            onAuthSuccess()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(MULTI_AUTH_TAG, "Email sign-in failed", e)
            onAuthError(formatProviderAuthError("Email/Password", e))
        }
    }
}

fun createAccountWithEmailPassword(
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    scope: CoroutineScope,
    onAuthSuccess: (verificationEmailSent: Boolean) -> Unit,
    onAuthError: (String) -> Unit
) {
    val trimmedEmail = email.trim()
    val trimmedName = displayName.trim()
    if (trimmedEmail.isBlank() || !trimmedEmail.contains("@")) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }
    if (password != confirmPassword) {
        onAuthError("Passwords do not match.")
        return
    }
    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
            if (user != null && trimmedName.isNotBlank()) {
                runCatching {
                    val profile = UserProfileChangeRequest.Builder()
                        .setDisplayName(trimmedName)
                        .build()
                    user.updateProfile(profile).await()
                }
            }
            val verificationSent = if (user != null && !user.isEmailVerified) {
                runCatching {
                    user.sendEmailVerification().await()
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            onAuthSuccess(verificationSent)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(MULTI_AUTH_TAG, "Account creation failed", e)
            onAuthError(formatProviderAuthError("Email/Password", e))
        }
    }
}

fun sendPasswordReset(
    email: String,
    scope: CoroutineScope,
    onSent: () -> Unit,
    onError: (String) -> Unit
) {
    val trimmedEmail = email.trim()
    if (trimmedEmail.isBlank() || !trimmedEmail.contains("@")) {
        onError("Enter your email address first to receive a password reset link.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(trimmedEmail).await()
            onSent()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(MULTI_AUTH_TAG, "Password reset failed", e)
            onError(formatProviderAuthError("Email/Password", e))
        }
    }
}
