package eu.junak.ttrpg.companion.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteBrowserTest {

    @Test
    fun resolvesSiteRootAndRelativePaths() {
        assertEquals("https://aeltera.example/", sitePageUrl("https://aeltera.example", "/"))
        assertEquals("https://aeltera.example/", sitePageUrl("https://aeltera.example/", ""))
        assertEquals("https://aeltera.example/characters/kael", sitePageUrl("https://aeltera.example", "/characters/kael"))
        assertEquals("http://localhost:3077/map/world", sitePageUrl("http://localhost:3077", "/map/world"))
    }

    @Test
    fun rejectsUnsafeSchemesAndNonRelativePaths() {
        assertNull(sitePageUrl("javascript:alert(1)", "/"))
        assertNull(sitePageUrl("file:///etc/hosts", "/"))
        assertNull(sitePageUrl("https://aeltera.example", "//evil.example/login"))
        assertNull(sitePageUrl("https://aeltera.example", "https://evil.example"))
    }
}
