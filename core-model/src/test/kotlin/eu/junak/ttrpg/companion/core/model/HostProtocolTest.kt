package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HostProtocolTest {

    @Test
    fun siteAddressDefaultsToHttpsAndKeepsAPrefix() {
        assertEquals(
            SiteAddressResult.Valid("https://aeltera.junak.eu"),
            SiteAddress.normalize(" aeltera.junak.eu/ ", allowLocalHttp = false),
        )
        assertEquals(
            SiteAddressResult.Valid("https://example.com:8443/codex"),
            SiteAddress.normalize("https://Example.com:8443/codex/?x=1#y", allowLocalHttp = false),
        )
    }

    @Test
    fun plainHttpOnlyForLocalHostsInDebugBuilds() {
        val https = SiteAddressResult.Invalid(SiteAddressResult.Reason.HTTPS_REQUIRED)
        assertEquals(https, SiteAddress.normalize("http://aeltera.junak.eu", allowLocalHttp = true))
        assertEquals(https, SiteAddress.normalize("http://10.0.2.2:3017", allowLocalHttp = false))
        assertEquals(
            SiteAddressResult.Valid("http://10.0.2.2:3017"),
            SiteAddress.normalize("http://10.0.2.2:3017", allowLocalHttp = true),
        )
        assertEquals(
            SiteAddressResult.Invalid(SiteAddressResult.Reason.MALFORMED),
            SiteAddress.normalize("https://user@host", allowLocalHttp = false),
        )
    }

    @Test
    fun authStateFollowsTheHostShapes() {
        assertEquals(AuthState.Anonymous, AuthState.parse(Json.parseToJsonElement("""{"role":null}""")))
        val token = "a".repeat(43)
        assertEquals(
            AuthState.SignedIn(Role.PLAYER, token, "2026-12-09T10:00:00Z"),
            AuthState.parse(
                Json.parseToJsonElement(
                    """{"ok":true,"role":"player","csrfToken":"$token","expiresAt":"2026-12-09T10:00:00Z"}""",
                ),
            ),
        )
        assertThrows(HostFormatException::class.java) {
            AuthState.parse(Json.parseToJsonElement("""{"ok":true,"role":"admin","csrfToken":"$token","expiresAt":"x"}"""))
        }
    }

    @Test
    fun eventsCarryTheirCursor() {
        assertEquals(
            HostEvent.Hello(41),
            HostEvent.parse("hello", Json.parseToJsonElement("""{"cursor":41,"audience":"public"}"""), "41"),
        )
        assertEquals(
            HostEvent.CampaignChanged(42, "characters"),
            HostEvent.parse(
                "campaign-data-changed",
                Json.parseToJsonElement("""{"sequence":42,"topic":"campaign-data-changed","resourceId":"characters"}"""),
                "42",
            ),
        )
        assertEquals(
            HostEvent.AddonsChanged(43),
            HostEvent.parse("browser-addons-changed", Json.parseToJsonElement("{}"), "43"),
        )
        assertEquals(HostEvent.Other(44, "unknown"), HostEvent.parse("unknown", Json.parseToJsonElement("{}"), "44"))
    }

    /** As a second session received it while a character sheet was saved (`character/events-addon-data-changed.txt`). */
    @Test
    fun anAddOnDataChangeNamesItsAddOn() {
        val data = """{"sequence":9,"topic":"addon-data-changed","resourceId":"dnd-sheets/record-extension/dnd-sheets","revision":"2","occurredAt":"2026-11-23T10:37:03.3430801Z","metadata":{}}"""
        val event = HostEvent.parse("addon-data-changed", Json.parseToJsonElement(data), "9")
        assertEquals(HostEvent.AddonDataChanged(9, "dnd-sheets/record-extension/dnd-sheets"), event)
        assertEquals(true, (event as HostEvent.AddonDataChanged).isFrom("dnd-sheets"))
        assertEquals(false, event.isFrom("dnd"))
    }

    /** The host's recovery restore (`docs/reference/EVENT_STREAM.md`, "Campaign recovery"). */
    @Test
    fun aRestoreAsksForAReload() {
        val restored = """{"sequence":44,"topic":"campaign-restored","revision":"3","occurredAt":"2026-11-23T10:00:00Z","metadata":{}}"""
        assertEquals(HostEvent.CampaignRestored(44), HostEvent.parse("campaign-restored", Json.parseToJsonElement(restored), "44"))
    }
}
