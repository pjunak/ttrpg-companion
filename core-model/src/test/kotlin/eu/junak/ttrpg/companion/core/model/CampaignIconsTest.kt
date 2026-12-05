package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignIconsTest {

    @Test
    fun storedIconNameResolvesSemanticTokensAndLegacyDefaults() {
        assertEquals("dragon", storedIconName("icon:dragon"))
        assertEquals("shield-filled", storedIconName(" icon:shield-filled "))
        assertEquals("party", storedIconName("🛡"))
        assertEquals("party", storedIconName("🛡️"))
        assertEquals("flag", storedIconName("⚑"))
        assertEquals("cross", storedIconName("✝"))
        assertEquals("companions", storedIconName("🐾"))
        assertEquals("locations", storedIconName("📍"))
        assertNull(storedIconName("icon:not-a-real-icon"))
        assertNull(storedIconName("🐺"))
        assertNull(storedIconName(""))
        assertEquals("", storedIconPlainText("icon:dragon"))
        assertEquals("🐺", storedIconPlainText("🐺"))
    }

    @Test
    fun recordSummariesAndMapPinsKeepSemanticIconTokens() {
        val dataset = CampaignDataset.parse(
            Json.parseToJsonElement(
                """
                {
                  "contractVersion": "campaign-data.v1",
                  "collections": [
                    {"name": "settings", "materialized": true, "revision": 1, "records": [
                      {"key": "playerParty", "revision": 1, "value": {"name": "Vanguard", "badge": "icon:dragon"}},
                      {"key": "pinTypes", "revision": 1, "value": [
                        {"id": "shrine", "label": "Shrine", "icon": "icon:concentration"}
                      ]}
                    ]},
                    {"name": "factions", "materialized": true, "revision": 1, "records": [
                      {"key": "watch", "revision": 1, "value": {"name": "City Watch", "badge": "icon:shield-filled"}},
                      {"key": "bogus", "revision": 1, "value": {"name": "Bogus", "badge": "icon:does-not-exist"}}
                    ]},
                    {"name": "characters", "materialized": true, "revision": 1, "records": [
                      {"key": "mira", "revision": 1, "value": {"name": "Mira", "faction": "party", "updatedAt": 100}}
                    ]},
                    {"name": "locations", "materialized": true, "revision": 1, "records": [
                      {"key": "altar", "revision": 1, "value": {"name": "Altar", "pinType": "shrine", "x": 0.4, "y": 0.6}}
                    ]}
                  ]
                }
                """.trimIndent(),
            ),
        )

        assertEquals(listOf("icon:shield-filled", ""), dataset.summaries(CampaignPage.FACTIONS).map { it.icon })
        assertEquals("icon:dragon", dataset.summaries(CampaignPage.CHARACTERS).single().icon)
        assertEquals("icon:dragon", dataset.recentChanges(5).single().summary.icon)
        assertEquals("icon:concentration", dataset.campaignMap(null)!!.pins.single().glyph)
    }

    @Test
    fun parsesCustomIconPacksAndResolvesActiveSiteStyle() {
        val pixelPng = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
        val dataset = CampaignDataset.parse(
            Json.parseToJsonElement(
                """
                {
                  "contractVersion": "campaign-data.v1",
                  "collections": [
                    {"name": "settings", "materialized": true, "revision": 1, "records": [
                      {"key": "appearance", "revision": 1, "value": {"theme": "moonlit", "iconStyle": "arcane-pack"}},
                      {"key": "iconPacks", "revision": 1, "value": {
                        "packs": [
                          {"contractVersion": "codex-icon-pack.v1", "id": "broken", "name": ""},
                          {
                            "contractVersion": "codex-icon-pack.v1",
                            "id": "arcane-pack",
                            "name": "Arcane Pack",
                            "description": "Custom vectors and sprites",
                            "extends": "scifi",
                            "sheets": {
                              "atlas": {"src": "$pixelPng", "columns": 2, "rows": 2, "pixelated": true}
                            },
                            "icons": {
                              "overview": {
                                "kind": "vector",
                                "paths": [
                                  {"kind": "path", "d": "M4 11 12 4l8 7v9H4v-9Z"},
                                  {"kind": "rect", "x": 9.5, "y": 13.5, "width": 5, "height": 6.5, "fill": "currentColor"}
                                ]
                              },
                              "party": {"kind": "sprite", "sheet": "atlas", "col": 1, "row": 0},
                              "dragon": {"kind": "image", "src": "$pixelPng", "pixelated": true}
                            },
                            "art": {
                              "loading-seal": {"paths": [{"kind": "circle", "cx": 12, "cy": 12, "r": 8}]},
                              "fallback-party": "$pixelPng"
                            },
                            "markers": {
                              "castle": {"kind": "sprite", "sheet": "atlas", "col": 0, "row": 1},
                              "tower": {"paths": [{"kind": "polygon", "points": "12,3 20,20 4,20"}]}
                            }
                          }
                        ]
                      }}
                    ]}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val settings = dataset.settings
        assertEquals("arcane-pack", settings.iconStyle)
        assertEquals(1, settings.iconPacks.size)
        val pack = settings.iconPacks.single()
        assertEquals(BuiltInIconStyle.SCIFI, pack.extends)
        assertTrue(pack.icons["overview"] is IconDef.Vector)
        assertEquals(IconDef.Sprite("atlas", 1, 0), pack.icons["party"])
        assertEquals(IconDef.Image(pixelPng, pixelated = true), pack.icons["dragon"])
        assertTrue(pack.art[UiArtSlot.LOADING_SEAL] is IconDef.Vector)
        assertEquals(IconDef.Image(pixelPng), pack.art[UiArtSlot.FALLBACK_PARTY])
        assertEquals(IconDef.Sprite("atlas", 0, 1), pack.markers["castle"])
        assertTrue(pack.markers["tower"] is IconDef.Vector)

        val fallbackDataset = CampaignDataset.parse(
            Json.parseToJsonElement(
                """
                {
                  "contractVersion": "campaign-data.v1",
                  "collections": [
                    {"name": "settings", "materialized": true, "revision": 1, "records": [
                      {"key": "appearance", "revision": 1, "value": {"iconStyle": "missing-pack"}}
                    ]}
                  ]
                }
                """.trimIndent(),
            ),
        )
        assertEquals("medieval", fallbackDataset.settings.iconStyle)
    }

    @Test
    fun rejectsPathDataOutsideSvgPathCommands() {
        fun packWithPath(d: String) = parseCustomIconPack(
            Json.parseToJsonElement(
                """
                {"contractVersion": "codex-icon-pack.v1", "id": "paths", "name": "Paths",
                 "icons": {"overview": {"paths": [{"kind": "path", "d": ${JsonPrimitive(d)}}]}}}
                """.trimIndent(),
            ),
        )
        assertTrue(packWithPath("M4 11-2.5 4e-1L20 7Z") != null)
        assertNull(packWithPath("M4 11 L20 7 <"))
        assertNull(packWithPath("M4 11 L20 7 @"))
    }
}
