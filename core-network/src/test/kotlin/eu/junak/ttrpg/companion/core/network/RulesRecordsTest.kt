package eu.junak.ttrpg.companion.core.network

import eu.junak.ttrpg.companion.core.model.HostJson
import eu.junak.ttrpg.companion.core.model.character.RecordRef
import eu.junak.ttrpg.companion.core.model.character.RulesRecord
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.error
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.provider
import eu.junak.ttrpg.companion.core.network.services.AddonServices
import eu.junak.ttrpg.companion.core.network.services.RulesRecords
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RulesRecordsTest {

    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var f: Fixture
    private lateinit var records: RulesRecords

    private val rope = RulesRecord("gear", "rope", "Rope", text = "Placeholder: compendium text removed.", weight = "5 lb.", cost = "1 GP")
    private val seen = RecordRef("gear", "rope", hash = "a".repeat(64))

    @Before
    fun start() {
        f = Fixture(folder.newFolder())
        records = RulesRecords(f.services, f.store)
        f.host.providers[RulesRecords.CONTRACT.name] = listOf(provider("dnd-engine", "6.1.0"))
        f.host.serviceResult = SheetAnswers.recording("rules-get-record-item").getValue("response").jsonObject.getValue("result").toString()
    }

    @After
    fun stop() = f.close()

    /** The `get-record` calls the host received. */
    private fun calls() = f.host.serviceRequests.count { it.url.encodedPath.endsWith("/call") }

    @Test
    fun aRecordIsFetchedByContractOnceForItsContent() = runTest {
        val site = f.site("player")
        assertEquals(rope, records.record(site, seen))
        val sent = HostJson.parseToJsonElement(f.host.serviceRequests.last().body?.utf8().orEmpty()).jsonObject
        assertEquals(SheetAnswers.params("rules-get-record-item"), sent.getValue("params"))
        assertEquals("dnd5e.rules-engine", sent.getValue("contract").jsonPrimitive.content)
        assertEquals("get-record", sent.getValue("method").jsonPrimitive.content)
        assertEquals(rope, records.record(site, seen))
        assertEquals("the same content is not asked for twice", 1, calls())

        // The rules changed: the sheet names the record at another hash.
        assertEquals(rope, records.record(site, seen.copy(hash = "b".repeat(64))))
        assertEquals(2, calls())
    }

    @Test
    fun aKeptRecordOpensWithoutAConnectionAndAfterARestart() = runTest {
        val site = f.site("player")
        records.record(site, seen)
        f.host.failing += "/api/services/call"
        f.host.failing += "/api/services/connect"

        val restarted = RulesRecords(AddonServices(f.client), f.reopenedStore())
        assertEquals(rope, restarted.record(site, seen))
        assertEquals("an older copy is better than none", rope, restarted.record(site, seen.copy(hash = "b".repeat(64))))
        assertNull("nothing is kept of another record", restarted.record(site, RecordRef("gear", "torch", hash = "c".repeat(64))))
    }

    @Test
    fun aRecordTheSiteCannotAnswerIsNone() = runTest {
        val site = f.site("player")
        // The Engine answers a record it does not have with a failure (rules-get-record-missing).
        f.host.serviceAnswers += error(500, "INTERNAL")
        assertNull(records.record(site, RecordRef("spell", "no-such-spell")))
        // An answer for another record is not shown as this one.
        assertNull(records.record(site, RecordRef("gear", "torch")))
        // No add-on provides rules records.
        f.host.providers.clear()
        f.services.forget(site.baseUrl)
        assertNull(records.record(site, RecordRef("gear", "rope")))
    }

    @Test
    fun removingTheSiteRemovesItsRecords() = runTest {
        val site = f.site("player")
        records.record(site, seen)
        f.sites.remove(site)
        assertNull(f.store.readRule(site.id, "gear", "rope"))
    }
}
