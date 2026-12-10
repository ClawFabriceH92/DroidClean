package com.fabrice.droidclean.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoUpdaterUrlTest {

    @Test
    fun `accepte un APK servi par GitHub en HTTPS`() {
        assertTrue(
            AutoUpdater.isTrustedDownloadUrl(
                "https://github.com/o/r/releases/download/v1/droidclean.apk"
            )
        )
        assertTrue(
            AutoUpdater.isTrustedDownloadUrl("https://objects.githubusercontent.com/abc")
        )
    }

    @Test
    fun `refuse un autre hôte`() {
        assertFalse(AutoUpdater.isTrustedDownloadUrl("https://evil.example/a.apk"))
        assertFalse(AutoUpdater.isTrustedDownloadUrl("https://github.com.evil.example/a.apk"))
    }

    @Test
    fun `refuse HTTP et les schémas inattendus`() {
        assertFalse(AutoUpdater.isTrustedDownloadUrl("http://github.com/a.apk"))
        assertFalse(AutoUpdater.isTrustedDownloadUrl("file:///etc/passwd"))
        assertFalse(AutoUpdater.isTrustedDownloadUrl("javascript:alert(1)"))
        assertFalse(AutoUpdater.isTrustedDownloadUrl("pas une url"))
    }
}
