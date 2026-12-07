package com.mnzonex.sonara.source.api

import android.net.Uri

/**
 * Resolves media only through source capabilities the app is permitted to use.
 * Catalogue lookup and playable-media access remain separate concerns.
 */
interface AudioSourceProvider {
    val providerId: String

    suspend fun resolvePlayableUri(mediaId: String): ResolvedAudio?

    data class ResolvedAudio(
        val uri: Uri,
        val mimeType: String? = null,
        val title: String,
        val artist: String? = null,
        val expiresAtEpochMs: Long? = null
    )
}
