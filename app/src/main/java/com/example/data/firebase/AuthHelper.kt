package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return try {
        context.getString(resId).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("امکان باز کردن پنجره ورود گوگل در این حالت وجود ندارد.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("فایل پیکربندی Firebase (google-services.json) در این بیلد یافت نشد.")
        return
    }

    scope.launch {
        try {
            val cred = try {
                val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                val primaryRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(signInOption)
                    .build()
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (cancel: GetCredentialCancellationException) {
                Log.w("Auth", "Primary Google Sign-In cancelled/rejected: ${cancel.type} | ${cancel.message}", cancel)
                val detail = cancel.message?.take(120).orEmpty()
                if (detail.isNotBlank() && !detail.equals("activity is cancelled by the user.", ignoreCase = true)) {
                    onAuthError("ورود گوگل انجام نشد (${cancel.type}): $detail")
                } else {
                    onAuthError("پنجره ورود گوگل بسته یا توسط سیستم رد شد. اگر حساب را انتخاب کرده‌اید، اتصال اینترنت/VPN و تنظیم Google Play Services را بررسی کنید. (جزئیات: ${detail.ifBlank { "لغو توسط سیستم" }})")
                }
                onAuthCancelled()
                return@launch
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException) throw primaryErr
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed, trying GetGoogleIdOption fallback", primaryErr)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .setServerClientId(clientId)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = kotlinx.coroutines.withTimeout(20_000L) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                if (authResult.user != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("پاسخ احراز هویت گوگل خالی بود. دوباره تلاش کنید.")
                }
            } else {
                onAuthError("نوع اعتبارنامه دریافتی معتبر نیست (${cred.type}).")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Fallback Google Sign-In cancelled: ${e.message}", e)
            val detail = e.message?.take(120).orEmpty()
            onAuthError("ورود گوگل لغو یا رد شد: ${detail.ifBlank { "لغو توسط کاربر یا سیستم" }}")
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e("Auth", "Firebase signInWithCredential timed out", e)
            onAuthError("پاسخ سرور احراز هویت گوگل/فایربیس دیر شد (Timeout). اینترنت یا VPN را بررسی و دوباره تلاش کنید.")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
            val suffix = if (!code.isNullOrBlank()) " [$code]" else ""
            onAuthError("${e.localizedMessage ?: "ورود با گوگل ناموفق بود."}$suffix")
        }
    }
}

fun signOutFromGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
