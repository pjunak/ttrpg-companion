package eu.junak.ttrpg.companion.core.network

import eu.junak.ttrpg.companion.core.model.CampaignMutation
import eu.junak.ttrpg.companion.core.model.Role
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.campaign
import eu.junak.ttrpg.companion.core.network.FakeHost.Companion.event
import eu.junak.ttrpg.companion.core.network.campaign.CampaignProblem
import eu.junak.ttrpg.companion.core.network.campaign.WriteResult
import eu.junak.ttrpg.companion.core.network.site.Site
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CampaignRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var f: Fixture
    private lateinit var directory: File

    @Before
    fun start() {
        directory = folder.newFolder()
        f = Fixture(directory)
    }

    @After
    fun stop() = f.close()

    private val arrival = event("arrival", 2, """{"name":"Arrival","sitting":1}""")
    private val rename = CampaignMutation.Put("events", "arrival", 2, JsonObject(mapOf("name" to JsonPrimitive("Arrival at dusk"))))

    @Test
    fun opensTheCachedCopyThenRefreshesIt() = runTest {
        val site = f.site()
        f.store.writeCampaign(site.id, campaign(), null)
        f.host.campaign = campaign(arrival)

        f.campaigns.open(site)

        val state = f.state(site)
        assertNotNull(state.dataset?.record("events", "arrival"))
        assertEquals(null, state.problem)
        assertFalse(state.refreshing)
        assertEquals(campaign(arrival), f.store.readCampaign(site.id)?.json)
    }

    @Test
    fun aCopyIsShownOnlyToTheRoleItWasReadUnder() = runTest {
        val site = f.site("dm")
        f.host.campaign = campaign(arrival)
        f.campaigns.refresh(site)
        assertEquals(Role.DM, f.store.readCampaign(site.id)?.role)
        f.host.failing += "/api/campaign"

        // The same session, after a restart and without a connection: the copy is its own.
        f.campaigns.forget(site.id)
        f.campaigns.open(site)
        assertNotNull(f.state(site).dataset?.record("events", "arrival"))

        // The session has ended since: the DM's copy is not shown, here or after another restart.
        f.host.role = null
        f.campaigns.refresh(site)
        assertNull("what the ended session read is no longer shown", f.state(site).dataset)
        assertTrue(f.state(site).problem is CampaignProblem.Unavailable)
        f.campaigns.forget(site.id)
        f.campaigns.open(site)
        assertNull(f.state(site).dataset)

        // The public campaign replaces it once the host answers.
        f.host.failing.clear()
        f.campaigns.open(site)
        assertNotNull(f.state(site).dataset)
        assertNull(f.store.readCampaign(site.id)?.role)
    }

    @Test
    fun aCopyKeptWithoutItsRoleIsNotShown() = runTest {
        val site = f.site("dm")
        // An older app kept the campaign alone.
        File(directory, "sites/${site.id}").mkdirs()
        File(directory, "sites/${site.id}/campaign.json").writeText(campaign(arrival))
        f.host.failing += "/api/campaign"

        f.campaigns.open(site)

        assertNull(f.store.readCampaign(site.id))
        assertNull(f.state(site).dataset)
    }

    @Test
    fun aFailedRefreshKeepsTheCachedCopy() = runTest {
        val site = f.site()
        f.store.writeCampaign(site.id, campaign(arrival), null)
        f.host.failing += "/api/campaign"

        f.campaigns.open(site)

        val state = f.state(site)
        assertNotNull(state.dataset?.record("events", "arrival"))
        val failure = (state.problem as CampaignProblem.Unavailable).failure
        assertEquals(HostFailure.Reason.HOST_ERROR, failure.reason)
        assertEquals(500, failure.status)
        assertFalse(state.refreshing)
    }

    @Test
    fun anUnreachableHostIsOffline() = runTest {
        val down = MockWebServer().apply { start() }
        val url = down.url("/").toString().trimEnd('/')
        down.close()
        val site = f.store.save(Site("s2", url, "Tiamat"))

        f.campaigns.refresh(site)

        assertEquals(HostFailure.Reason.OFFLINE, (f.state(site).problem as CampaignProblem.Unavailable).failure.reason)
    }

    @Test
    fun aMalformedSessionAnswerIsAProblemNotACrash() = runTest {
        val site = f.site("dm")
        f.host.role = "wizard"

        f.campaigns.refresh(site)

        assertTrue(f.state(site).problem is CampaignProblem.Unavailable)
        assertFalse("refreshing always ends", f.state(site).refreshing)
    }

    @Test
    fun anEndedSessionShowsThePublicCampaign() = runTest {
        val site = f.site("dm")
        f.host.role = null

        f.campaigns.refresh(site)

        assertEquals(CampaignProblem.SessionExpired, f.state(site).problem)
        assertFalse(f.cookies.hasSession(site.baseUrl))
    }

    @Test
    fun anUnsupportedHostIsItsOwnProblem() = runTest {
        val site = f.site()
        f.store.writeCampaign(site.id, campaign(arrival), null)
        f.host.version = "3.0.0"

        f.campaigns.open(site)

        assertEquals(CampaignProblem.UnsupportedHost("3.0.0"), f.state(site).problem)
        assertNotNull("the cached copy stays", f.state(site).dataset?.record("events", "arrival"))
        assertEquals(listOf("GET /api/version"), f.host.requests)
    }

    @Test
    fun checksTheHostVersionOncePerProcess() = runTest {
        val site = f.site()
        f.campaigns.refresh(site)
        f.campaigns.refresh(site)
        assertEquals(1, f.host.requests.count { it == "GET /api/version" })
    }

    @Test
    fun aCommittedWriteIsSavedEvenWhenTheRefreshFails() = runTest {
        val site = f.site("player")
        f.campaigns.refresh(site)
        // The refresh after the commit reads a session answer it cannot parse.
        f.host.onCommit = { f.host.role = "wizard" }

        assertEquals(WriteResult.Saved, f.campaigns.commit(site, listOf(rename), Role.PLAYER))

        assertTrue(f.state(site).problem is CampaignProblem.Unavailable)
        assertFalse(f.state(site).refreshing)
    }

    @Test
    fun aConflictThatCannotBeRefreshedIsNotRetried() = runTest {
        val site = f.site("player")
        f.campaigns.refresh(site)
        f.host.commitAnswers += FakeHost.error(409, "WRITE_CONFLICT")
        f.host.onCommit = { f.host.failing += "/api/campaign" }

        val failed = f.campaigns.commit(site, listOf(rename), Role.PLAYER) as WriteResult.Failed
        assertEquals("the refresh's own failure explains it", HostFailure(HostFailure.Reason.HOST_ERROR, "GET /api/campaign returned 500", 500), failed.failure)
    }

    @Test
    fun aRefusedWriteChecksWhetherTheSessionEnded() = runTest {
        val site = f.site("player")
        // The host answers 403, never 401, when the session ended.
        f.host.onCommit = { f.host.role = null }
        assertEquals(WriteResult.SignedOut, f.campaigns.commit(site, listOf(rename), Role.PLAYER))

        f.host.role = "player"
        f.host.onCommit = {}
        f.host.commitAnswers += FakeHost.error(403, "FORBIDDEN")
        assertEquals(WriteResult.Forbidden, f.campaigns.commit(site, listOf(rename), Role.PLAYER))
    }

    @Test
    fun remembersTheRoleTheCampaignWasFetchedFor() = runTest {
        val site = f.site("player")
        f.store.writeCampaign(site.id, campaign(arrival), Role.PLAYER)
        f.host.failing += "/api/campaign"
        f.campaigns.open(site)
        assertEquals("the kept copy says whose it is", Role.PLAYER, f.state(site).role)

        f.host.failing.clear()
        f.campaigns.refresh(site)
        assertEquals(Role.PLAYER, f.state(site).role)
    }

    @Test
    fun aChangePreparedForAnotherRoleIsNotSent() = runTest {
        val site = f.site("player")
        f.campaigns.refresh(site)
        // The session's role changed after the campaign was read, as a sign-in beside this change does.
        f.host.role = "dm"

        assertEquals(WriteResult.Conflict, f.campaigns.commit(site, listOf(rename), Role.PLAYER))

        assertTrue(f.host.commits.isEmpty())
        assertEquals("refreshed for the session's role", Role.DM, f.state(site).role)
    }

    @Test
    fun aSignedOutSiteSendsNothing() = runTest {
        val site = f.site()
        assertEquals(WriteResult.SignedOut, f.campaigns.commit(site, listOf(rename), Role.PLAYER))
        assertTrue(f.host.commits.isEmpty())
    }
}
