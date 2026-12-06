package eu.junak.ttrpg.companion.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which marker a tap opens when finger-wide touch areas overlap: the nearest one, not the one on top. */
class MapTapsTest {

    /** A 1000 × 1000 image at half size and panned 100 px right, so a spot at fraction f sits at 100 + 500 f. */
    private val viewport = MapViewport(1000.0, 1000.0, 600.0, 600.0, scale = 0.5, offsetX = 100.0, offsetY = 0.0)

    /** A marker whose centre is at ([x], [y]) on screen, with a 48 px touch area. */
    private fun spot(x: Double, y: Double, half: Double = 24.0) = MarkerSpot((x - 100.0) / 500.0, y / 500.0, half)

    @Test
    fun theNearestOfOverlappingMarkersWinsOverTheOneOnTop() {
        // 30 px apart, so their 48 px areas overlap between 106 and 124.
        val spots = listOf(spot(100.0, 100.0), spot(130.0, 100.0))
        assertEquals(0, viewport.tappedMarker(spots, 110.0, 100.0))
        assertEquals(1, viewport.tappedMarker(spots, 120.0, 100.0))
    }

    @Test
    fun aTapOutsideEveryTouchAreaOpensNothing() {
        val spots = listOf(spot(100.0, 100.0), spot(300.0, 300.0))
        assertNull(viewport.tappedMarker(spots, 200.0, 200.0))
        assertNull(viewport.tappedMarker(emptyList(), 100.0, 100.0))
    }

    @Test
    fun aNearerCentreDoesNotWinWithoutTheTapInItsArea() {
        // The tap is 20 px from the small marker but outside its 16 px area, and inside the large marker's.
        val spots = listOf(spot(100.0, 100.0, half = 40.0), spot(140.0, 100.0, half = 8.0))
        assertEquals(0, viewport.tappedMarker(spots, 120.0, 100.0))
    }

    @Test
    fun onATieTheMarkerDrawnLastWins() {
        val spots = listOf(spot(100.0, 100.0), spot(120.0, 100.0))
        assertEquals(1, viewport.tappedMarker(spots, 110.0, 100.0))
    }
}
