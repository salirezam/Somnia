package com.salirezam.somnia.cloud

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.salirezam.somnia.model.GoogleAccountInfo
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
class GoogleAuthManager(context: Context) {

    private val appContext: Context = context.applicationContext

    fun getSignedInAccount(): GoogleAccountInfo? {
        val account = GoogleSignIn.getLastSignedInAccount(appContext) ?: return null
        return account.toGoogleAccountInfo()
    }

    fun buildSignInIntent(includeDriveFileScope: Boolean = true): Intent {
        val options = buildSignInOptions(includeDriveFileScope)
        return GoogleSignIn.getClient(appContext, options).signInIntent
    }

    fun handleSignInResult(data: Intent?): Result<GoogleAccountInfo> {
        if (data == null) {
            return Result.failure(
                IllegalStateException(
                    describeSignInError(STATUS_SIGN_IN_CANCELLED, "Google Sign-In was cancelled.")
                )
            )
        }
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val info = account?.toGoogleAccountInfo()
            if (info != null) {
                Result.success(info)
            } else {
                Result.failure(
                    IllegalStateException("Google Sign-In succeeded, but no email address was returned.")
                )
            }
        } catch (e: ApiException) {
            val message = describeSignInError(
                statusCode = e.statusCode,
                fallback = e.localizedMessage ?: "Google Sign-In failed (code ${e.statusCode})."
            )
            Result.failure(IllegalStateException(message, e))
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Google Sign-In failed.", e)
            )
        }
    }

    suspend fun getAccessToken(includeDriveFileScope: Boolean = true): Result<String> =
        withContext(Dispatchers.IO) {
            val signedInAccount = GoogleSignIn.getLastSignedInAccount(appContext)
            val androidAccount = signedInAccount?.account
                ?: return@withContext Result.failure(
                    IllegalStateException("Not signed in to a Google account.")
                )

            val scopeString = buildOAuthScopeString(includeDriveFileScope)
            try {
                val token = GoogleAuthUtil.getToken(appContext, androidAccount, scopeString)
                if (token.isBlank()) {
                    Result.failure(IllegalStateException("Received an empty Google Drive access token."))
                } else {
                    Result.success(token)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UserRecoverableAuthException) {
                Result.failure(
                    IllegalStateException(
                        "Additional Google Drive permission is required. Please sign in again to grant access.",
                        e
                    )
                )
            } catch (e: GoogleAuthException) {
                Result.failure(
                    IllegalStateException(
                        e.localizedMessage ?: "Google authentication error while requesting Drive access token.",
                        e
                    )
                )
            } catch (e: IOException) {
                Result.failure(
                    IllegalStateException(
                        "Network error while obtaining Google Drive access token. Check your connection and try again.",
                        e
                    )
                )
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        e.localizedMessage ?: "Failed to obtain Google Drive access token.",
                        e
                    )
                )
            }
        }

    suspend fun invalidateToken(token: String) {
        if (token.isBlank()) return
        withContext(Dispatchers.IO) {
            try {
                GoogleAuthUtil.clearToken(appContext, token)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort cache eviction; subsequent getAccessToken will request a fresh token.
            }
        }
    }

    suspend fun signOut() {
        val client = GoogleSignIn.getClient(appContext, buildSignInOptions(includeDriveFileScope = true))
        try {
            suspendCancellableCoroutine { continuation ->
                client.revokeAccess().addOnCompleteListener {
                    client.signOut().addOnCompleteListener {
                        if (continuation.isActive) {
                            continuation.resume(Unit)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Ignore sign-out errors so local state can still be cleared cleanly.
        }
    }

    private fun buildSignInOptions(includeDriveFileScope: Boolean): GoogleSignInOptions {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
        if (includeDriveFileScope) {
            builder.requestScopes(Scope(SCOPE_DRIVE_APPDATA), Scope(SCOPE_DRIVE_FILE))
        } else {
            builder.requestScopes(Scope(SCOPE_DRIVE_APPDATA))
        }
        return builder.build()
    }

    private fun GoogleSignInAccount.toGoogleAccountInfo(): GoogleAccountInfo? {
        val resolvedEmail = email?.trim().orEmpty()
        if (resolvedEmail.isEmpty()) return null
        val resolvedName = displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolvedEmail.substringBefore("@")
        return GoogleAccountInfo(
            email = resolvedEmail,
            displayName = resolvedName,
            photoUrl = photoUrl?.toString()
        )
    }

    companion object {
        const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

        private const val STATUS_NETWORK_ERROR = 7
        private const val STATUS_DEVELOPER_ERROR = 10
        private const val STATUS_SIGN_IN_FAILED = 12500
        private const val STATUS_SIGN_IN_CANCELLED = 12501
        private const val STATUS_SIGN_IN_IN_PROGRESS = 12502

        fun buildOAuthScopeString(includeDriveFileScope: Boolean): String {
            return if (includeDriveFileScope) {
                "oauth2:$SCOPE_DRIVE_APPDATA $SCOPE_DRIVE_FILE"
            } else {
                "oauth2:$SCOPE_DRIVE_APPDATA"
            }
        }

        fun describeSignInError(statusCode: Int, fallback: String): String {
            return when (statusCode) {
                STATUS_DEVELOPER_ERROR ->
                    "Google Sign-In configuration error (code 10 / DEVELOPER_ERROR). " +
                        "Verify that an Android OAuth 2.0 Client ID matching package 'com.salirezam.somnia' " +
                        "and this build's SHA-1 signing certificate fingerprint is configured in Google Cloud Console."

                STATUS_SIGN_IN_CANCELLED ->
                    "Google Sign-In was cancelled by the user."

                STATUS_SIGN_IN_IN_PROGRESS ->
                    "Google Sign-In is already in progress. Please wait a moment and try again."

                STATUS_SIGN_IN_FAILED ->
                    "Google Sign-In failed. Ensure Google Play Services is enabled and up to date, then try again."

                STATUS_NETWORK_ERROR ->
                    "Network error during Google Sign-In. Check your internet connection and try again."

                else ->
                    fallback.ifBlank { "Google Sign-In failed (code $statusCode)." }
            }
        }
    }
}
