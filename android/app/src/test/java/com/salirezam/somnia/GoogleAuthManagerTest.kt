package com.salirezam.somnia

import com.salirezam.somnia.cloud.GoogleAuthManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthManagerTest {

    @Test
    fun buildOAuthScopeString_withDriveFileScope_includesBothScopes() {
        val scope = GoogleAuthManager.buildOAuthScopeString(includeDriveFileScope = true)

        assertTrue(scope.startsWith("oauth2:"))
        assertTrue(scope.contains(GoogleAuthManager.SCOPE_DRIVE_APPDATA))
        assertTrue(scope.contains(GoogleAuthManager.SCOPE_DRIVE_FILE))
        assertEquals(
            "oauth2:https://www.googleapis.com/auth/drive.appdata https://www.googleapis.com/auth/drive.file",
            scope
        )
    }

    @Test
    fun buildOAuthScopeString_withoutDriveFileScope_includesOnlyAppData() {
        val scope = GoogleAuthManager.buildOAuthScopeString(includeDriveFileScope = false)

        assertTrue(scope.startsWith("oauth2:"))
        assertTrue(scope.contains(GoogleAuthManager.SCOPE_DRIVE_APPDATA))
        assertFalse(scope.contains(GoogleAuthManager.SCOPE_DRIVE_FILE))
        assertEquals(
            "oauth2:https://www.googleapis.com/auth/drive.appdata",
            scope
        )
    }

    @Test
    fun describeSignInError_developerError_explainsSha1AndOAuthClientSetup() {
        val message = GoogleAuthManager.describeSignInError(10, "Developer error")

        assertTrue(message.contains("SHA-1", ignoreCase = true))
        assertTrue(message.contains("OAuth", ignoreCase = true))
        assertTrue(message.contains("Client ID", ignoreCase = true))
    }

    @Test
    fun describeSignInError_cancelled_returnsUserCancelledMessage() {
        val message = GoogleAuthManager.describeSignInError(12501, "Cancelled")

        assertTrue(message.contains("cancelled", ignoreCase = true))
    }

    @Test
    fun describeSignInError_unknownCode_returnsFallback() {
        val message = GoogleAuthManager.describeSignInError(999, "Custom fallback error")

        assertEquals("Custom fallback error", message)
    }
}
