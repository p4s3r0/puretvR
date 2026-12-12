package com.puretv.twitch.core.stream

import com.puretv.twitch.core.adblock.AdMarkers
import com.puretv.twitch.core.adblock.MediaPlaylistCleaner
import com.puretv.twitch.core.adblock.TwitchPrefetch
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.takeFrom

internal data class RoutedHlsMaster(val content: String, val media: Map<String, HlsMediaRoute>)

internal data class HlsMediaRoute(val url: String, val quality: MediaPlaylistCleaner.VariantQuality?)

/** The HLS player loads this master from a different origin; every child playlist stays behind the filter. */
internal fun routeHlsMaster(masterUrl: String, master: String): RoutedHlsMaster {
    val videoMaster = HlsMasterParser.forPlayback(master, audioOnly = false)
    val variants = HlsMasterParser.parseVariants(videoMaster).associateBy { it.url }
    check(variants.isNotEmpty()) { "Twitch returned no HLS video renditions" }
    val separateAudio = videoMaster.lineSequence().any {
        it.startsWith("#EXT-X-MEDIA:") && audioRendition.containsMatchIn(it) && quotedUri.containsMatchIn(it)
    }
    val routes = linkedMapOf<String, HlsMediaRoute>()
    fun localRoute(reference: String, quality: MediaPlaylistCleaner.VariantQuality?): String {
        val route = "media-${routes.size}.m3u8"
        routes[route] = HlsMediaRoute(absoluteHlsUrl(masterUrl, reference), quality)
        return route
    }
    val content = videoMaster.lineSequence()
        // Local rendition URLs already select their upstream CDN. Don't let a
        // steering server substitute an origin outside the playlist transport.
        .filterNot { it.startsWith("#EXT-X-CONTENT-STEERING:") }
        .joinToString("\n") { line ->
            when {
                line.isBlank() -> line
                !line.startsWith("#") -> {
                    val reference = line.trim()
                    val variant = variants[reference]
                    val quality = if (separateAudio || variant == null) null else
                        MediaPlaylistCleaner.VariantQuality(variant.resolution, variant.frameRate)
                    localRoute(reference, quality)
                }
                line.startsWith("#EXT-X-MEDIA:") || line.startsWith("#EXT-X-I-FRAME-STREAM-INF:") ||
                    line.startsWith("#EXT-X-IMAGE-STREAM-INF:") ->
                    rewriteQuotedUris(line) { localRoute(it, null) }
                else -> rewriteQuotedUris(line) { absoluteHlsUrl(masterUrl, it) }
            }
        }
    return RoutedHlsMaster(content, routes)
}

/** Segment data, init maps and encryption keys go directly to their HTTPS origin. */
internal fun rebaseHlsMedia(mediaUrl: String, playlist: String): String {
    check(playlist.trimStart().startsWith("#EXTM3U") &&
        !playlist.contains("#EXT-X-STREAM-INF") && !playlist.contains("#EXT-X-SKIP:")) {
        "Twitch did not return a complete HLS media playlist"
    }
    return TwitchPrefetch.strip(playlist).lineSequence()
        .filterNot { it.substringBefore(':') in partialPlaylistTags }
        .joinToString("\n") { line ->
            when {
                line.isBlank() -> line
                line.startsWith("#") -> rewriteQuotedUris(line) { absoluteHlsUrl(mediaUrl, it) }
                else -> absoluteHlsUrl(mediaUrl, line.trim())
            }
        }
}

/** An AVPlayer response must never include a failed or still ad-marked window. */
internal fun MediaPlaylistCleaner.Result.protectedHlsContent(): String? =
    content.takeIf {
        strategy != MediaPlaylistCleaner.Strategy.FAILED &&
            !AdMarkers.containsAds(it) &&
            it.lineSequence().any { line -> line.startsWith("#EXTINF:") } &&
            MediaPlaylistCleaner.segmentCount(it) > 0
    }

private val partialPlaylistTags = setOf(
    "#EXT-X-RENDITION-REPORT",
    "#EXT-X-PRELOAD-HINT",
    "#EXT-X-PART",
    "#EXT-X-PART-INF",
    "#EXT-X-SERVER-CONTROL",
)
private val audioRendition = Regex("[:,]TYPE=AUDIO(,|$)")
private val quotedUri = Regex("""(^|[:,])URI="([^"]+)"""")

private fun rewriteQuotedUris(line: String, transform: (String) -> String): String =
    quotedUri.replace(line) { match ->
        val (delimiter, reference) = match.destructured
        delimiter + "URI=\"" + transform(reference) + "\""
    }

private fun absoluteHlsUrl(base: String, reference: String): String {
    // Drop the parent's signed query when resolving a child, and append the
    // child's own query verbatim so its signature is never re-encoded.
    val basePath = base.substringBefore('#').substringBefore('?')
    val referencePath = reference.substringBefore('#').substringBefore('?')
    val suffix = reference.drop(referencePath.length)
    val path = when {
        referencePath.isEmpty() -> basePath
        referencePath.startsWith("https://", ignoreCase = true) -> referencePath
        else -> URLBuilder(basePath).takeFrom(referencePath).buildString()
    }
    val url = Url(path)
    check(url.protocol == URLProtocol.HTTPS && url.host.isNotEmpty() && url.user == null && url.password == null) {
        "An HLS URI did not resolve to an HTTPS resource"
    }
    return path + suffix
}
