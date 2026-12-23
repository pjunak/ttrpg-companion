package eu.junak.ttrpg.companion.core.network

import eu.junak.ttrpg.companion.core.model.CampaignPage
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.campaign
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.event
import eu.junak.ttrpg.companion.core.network.campaign.WriteResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AudienceWriterTest {

    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var f: Fixture

    @Before
    fun start() {
        f = Fixture(folder.newFolder())
    }

    @After
    fun stop() = f.close()

    @Test
    fun aRevealKeepsAChangeMadeMeanwhile() = runTest {
        f.host.dmCampaign = campaign(event("ambush", 2, """{"name":"Ambush","visibility":"dm"}"""))
        val site = f.site("dm")
        f.campaigns.refresh(site)
        f.host.dmCampaign = campaign(event("ambush", 3, """{"name":"Night ambush","visibility":"dm"}"""))
        f.host.commitAnswers += FakeHost.error(409, "WRITE_CONFLICT")

        assertEquals(WriteResult.Saved, f.audience.set(site, CampaignPage.EVENTS, "ambush", hidden = false))

        val retry = Json.parseToJsonElement(f.host.commits[1]).jsonObject["mutations"]!!.jsonArray.single().jsonObject
        assertEquals("3", retry["expectedRevision"]?.jsonPrimitive?.content)
        assertEquals("Night ambush", retry["value"]!!.jsonObject["name"]?.jsonPrimitive?.content)
        assertEquals("public", retry["value"]!!.jsonObject["visibility"]?.jsonPrimitive?.content)
    }
}
