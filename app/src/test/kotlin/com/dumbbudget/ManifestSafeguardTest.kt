package com.dumbbudget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Safeguard test enforcing SAFEGUARD.md Section 1:
 * The main :app module MUST NEVER declare android.permission.INTERNET or enable unencrypted backup.
 */
class ManifestSafeguardTest {

    @Test
    fun `app manifest does not declare INTERNET permission and disables unencrypted backups`() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).first { it.exists() }

        val manifestText = manifestFile.readText()
        val hasInternetPermission = Regex(
            pattern = """<uses-permission[^>]*android\.permission\.INTERNET""",
        ).containsMatchIn(manifestText)

        assertFalse(
            "SAFEGUARD VIOLATION: :app AndroidManifest.xml must NEVER request android.permission.INTERNET",
            hasInternetPermission,
        )
        assertTrue(
            "SAFEGUARD VIOLATION: :app AndroidManifest.xml must disable allowBackup",
            manifestText.contains("""android:allowBackup="false""""),
        )
    }
}
