package eu.junak.ttrpg.companion.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteBrowserTest {

    @Test
    fun resolvesSiteRootAndRelativePaths() {
        assertEquals("https://asurai.example/", sitePageUrl("https://asurai.example", "/"))
        assertEquals("https://asurai.example/", sitePageUrl("https://asurai.example/", ""))
        assertEquals("https://asurai.example/characters/kael", sitePageUrl("https://asurai.example", "/characters/kael"))
        assertEquals("http://localhost:3077/map/world", sitePageUrl("http://localhost:3077", "/map/world"))
    }

    @Test
    fun rejectsUnsafeSchemesAndNonRelativePaths() {
        assertNull(sitePageUrl("javascript:alert(1)", "/"))
        assertNull(sitePageUrl("file:///etc/hosts", "/"))
        assertNull(sitePageUrl("https://asurai.example", "//evil.example/login"))
        assertNull(sitePageUrl("https://asurai.example", "https://evil.example"))
    }
}
