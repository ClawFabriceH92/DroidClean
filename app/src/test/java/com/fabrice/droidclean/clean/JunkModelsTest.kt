package com.fabrice.droidclean.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JunkModelsTest {

    private val now = 1_700_000_000_000L

    private fun item(category: JunkCategory, ageDays: Long, size: Long = 10L) = JunkItem(
        file = File("/tmp/x"),
        category = category,
        sizeBytes = size,
        lastModified = now - ageDays * 86_400_000L,
        isDirectory = false,
    )

    @Test
    fun `seuls les caches et les vignettes sont sans risque`() {
        val safe = JunkCategory.entries.filter { it.isSafe }.toSet()

        assertEquals(setOf(JunkCategory.APP_CACHE, JunkCategory.THUMBNAILS), safe)
    }

    @Test
    fun `les fragments LOST_DIR et les tmp d'autres apps ne sont jamais automatiques`() {
        assertFalse(JunkCategory.LOST_DIR.isSafe)
        assertFalse(JunkCategory.APP_MEDIA_CACHE.isSafe)
    }

    @Test
    fun `filtre d'ancienneté - un horodatage futur n'a pas d'âge`() {
        val future = item(JunkCategory.DOWNLOADS, ageDays = -5)

        assertFalse(JunkFilter(olderThanDays = 30).matches(future, now))
    }

    @Test
    fun `filtre d'ancienneté - un horodatage inconnu est exclu`() {
        val unknown = item(JunkCategory.DOWNLOADS, ageDays = 0).copy(lastModified = 0L)

        assertFalse(JunkFilter(olderThanDays = 30).matches(unknown, now))
    }

    @Test
    fun `filtre d'ancienneté - un fichier de 31 jours est retenu`() {
        val old = item(JunkCategory.DOWNLOADS, ageDays = 31)

        assertTrue(JunkFilter(olderThanDays = 30).matches(old, now))
    }
}
