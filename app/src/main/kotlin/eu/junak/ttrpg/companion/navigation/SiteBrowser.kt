package eu.junak.ttrpg.companion.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Resolves a site's [baseUrl] and relative [path] into an external browser URL,
 * or null when either is not a safe HTTP(S) site address.
 */
internal fun sitePageUrl(baseUrl: String, path: String): String? {
    val scheme = baseUrl.substringBefore("://", "").lowercase()
    if (scheme != "https" && scheme != "http") return null
    val normalizedPath = when {
        path.isEmpty() -> "/"
        path.startsWith("//") -> return null
        path.startsWith("/") -> path
        else -> return null
    }
    return baseUrl.trimEnd('/') + normalizedPath
}

/** Opens a site page in the device's browser; without one, the tap does nothing. */
internal fun openSiteInBrowser(context: Context, baseUrl: String, path: String) {
    val url = sitePageUrl(baseUrl, path) ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser app installed: nothing to open it with.
    }
}
