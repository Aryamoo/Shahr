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

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String? {
    return try {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val sig = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners?.firstOrNull()
            } else {
                signingInfo?.signingCertificateHistory?.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return null
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (e: Exception) {
        Log.w("Auth", "Could not read signing SHA-1: ${e.message}")
        null
    }
}

private fun isDeveloperConsoleError(t: Throwable): Boolean {
    val msg = t.message.orEmpty()
    return msg.contains("28444") ||
        msg.contains("Developer console", ignoreCase = true) ||
        msg.contains("DEVELOPER_ERROR", ignoreCase = true)
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    onSha1Diagnostic: (String?) -> Unit = {}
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
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException && primaryErr !is GetCredentialCancellationException) {
                    throw primaryErr
                }
                if (isDeveloperConsoleError(primaryErr)) {
                    Log.w("Auth", "One Tap/Credential Manager returned 28444; auto-falling back to browser Google OAuth")
                    val sha1 = getAppSigningSha1(context)
                    onSha1Diagnostic(sha1)
                    onGoogleWebSignInClicked(
                        context = context,
                        onAuthSuccess = {
                            onSha1Diagnostic(null)
                            onAuthSuccess()
                        },
                        onAuthError = { webErr ->
                            onAuthError(
                                "ورود بومی گوگل به دلیل خطای 28444 (عدم تطابق SHA-1 یا تنظیمات کنسول گوگل) انجام نشد. " +
                                    "ورود مرورگری نیز ناموفق بود: $webErr"
                            )
                        }
                    )
                    return@launch
                }
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryErr.javaClass.simpleName}: ${primaryErr.message}), trying GetGoogleIdOption fallback")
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
                    onSha1Diagnostic(null)
                    onAuthSuccess()
                } else {
                    onAuthError("پاسخ احراز هویت گوگل خالی بود. دوباره تلاش کنید.")
                }
            } else {
                onAuthError("نوع اعتبارنامه دریافتی معتبر نیست (${cred.type}).")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled/rejected: ${e.message}", e)
            onAuthError("ورود بومی گوگل توسط سیستم رد یا بسته شد. دکمه «ورود گوگل از طریق مرورگر» را امتحان کنید.")
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e("Auth", "Firebase signInWithCredential timed out", e)
            onAuthError("پاسخ سرور احراز هویت گوگل/فایربیس دیر شد. اینترنت یا VPN را بررسی کنید یا «ورود گوگل از طریق مرورگر» را امتحان نمایید.")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            if (isDeveloperConsoleError(e)) {
                val sha1 = getAppSigningSha1(context)
                onSha1Diagnostic(sha1)
                onGoogleWebSignInClicked(
                    context = context,
                    onAuthSuccess = {
                        onSha1Diagnostic(null)
                        onAuthSuccess()
                    },
                    onAuthError = { webErr ->
                        onAuthError(
                            "ورود بومی با خطای 28444 رد شد (تنظیمات SHA-1 یا OAuth در کنسول). " +
                                "ورود مرورگری نیز ناموفق بود: $webErr"
                        )
                    }
                )
            } else {
                val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
                val suffix = if (!code.isNullOrBlank()) " [$code]" else ""
                onAuthError("${e.localizedMessage ?: "ورود با گوگل ناموفق بود."}$suffix")
            }
        }
    }
}

/**
 * Browser-based Google OAuth fallback that bypasses Android Credential Manager quirks
 * on OEM ROMs and SHA-1 mismatches while producing a real verified Firebase Google user.
 */
fun onGoogleWebSignInClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onAuthError("امکان باز کردن مرورگر برای ورود گوگل وجود ندارد.")
        return
    }
    val provider = com.google.firebase.auth.OAuthProvider.newBuilder("google.com")
        .addCustomParameter("prompt", "select_account")
        .build()
    Firebase.auth.startActivityForSignInWithProvider(activity, provider)
        .addOnSuccessListener {
            onAuthSuccess()
        }
        .addOnFailureListener { e ->
            Log.e("Auth", "Browser Google OAuth failed", e)
            val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
            val suffix = if (!code.isNullOrBlank()) " [$code]" else ""
            onAuthError("ورود از طریق مرورگر ناموفق بود: ${e.localizedMessage ?: "خطای نامشخص"}$suffix")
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
