package eu.junak.ttrpg.companion.core.model

import kotlin.math.abs

/**
 * A marker's spot on the map, as fractions of the image, and half the side of
 * its square touch area in pixels. The touch area is centred on the spot.
 */
data class MarkerSpot(val x: Double, val y: Double, val half: Double)

/**
 * The marker a tap at ([tapX], [tapY]), in the view's pixels, lands on.
 * Touch areas are at least a finger wide, so close markers' areas overlap: of
 * the markers whose area holds the tap, the one whose centre is nearest wins,
 * and on a tie the later one, which is drawn on top. Null when the tap misses
 * every marker.
 */
fun MapViewport.tappedMarker(spots: List<MarkerSpot>, tapX: Double, tapY: Double): Int? {
    var nearest: Int? = null
    var nearestDistance = Double.POSITIVE_INFINITY
    spots.forEachIndexed { index, spot ->
        val dx = tapX - screenX(spot.x)
        val dy = tapY - screenY(spot.y)
        if (abs(dx) > spot.half || abs(dy) > spot.half) return@forEachIndexed
        val distance = dx * dx + dy * dy
        if (distance <= nearestDistance) {
            nearest = index
            nearestDistance = distance
        }
    }
    return nearest
}
