package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseTooManyRequestsException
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

/**
 * Checks whether Facebook Login credentials are configured in Android string resources
 * (`facebook_app_id` and `facebook_client_token`). Without valid Meta credentials,
 * displays honest setup instructions rather than initializing an unconfigured SDK.
 */
fun isFacebookConfigured(context: Context): Boolean {
    val appIdRes = context.resources.getIdentifier("facebook_app_id", "string", context.packageName)
    val tokenRes = context.resources.getIdentifier("facebook_client_token", "string", context.packageName)
    if (appIdRes == 0 || tokenRes == 0) return false
    val appId = runCatching { context.getString(appIdRes) }.getOrNull().orEmpty()
    val clientToken = runCatching { context.getString(tokenRes) }.getOrNull().orEmpty()
    return appId.isNotBlank() && clientToken.isNotBlank()
}

fun onFacebookSignInClicked(
    context: Context,
    onConfigurationRequired: (String) -> Unit
) {
    if (!isFacebookConfigured(context)) {
        onConfigurationRequired(
            "Facebook Login requires your Meta Developer credentials before it can open:\n" +
                "1. Create an app at developers.facebook.com and enable Facebook Login.\n" +
                "2. Add your Android package (${context.packageName}) and release/debug Key Hash.\n" +
                "3. Enable Facebook in Firebase Console → Authentication → Sign-in method (App ID & App Secret).\n" +
                "   OAuth Redirect URI: $FIREBASE_AUTH_REDIRECT_URL\n" +
                "4. Provide FACEBOOK_APP_ID and FACEBOOK_CLIENT_TOKEN in AI Studio Secrets so the Facebook Login SDK can be activated."
        )
        return
    }
    onConfigurationRequired(
        "Facebook credentials were detected, but the Facebook Login SDK needs to be enabled in app/build.gradle.kts and AndroidManifest.xml."
    )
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
