/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.core.business.source

import androidx.core.net.toUri
import androidx.media3.common.MediaMetadata
import ch.srgssr.pillarbox.core.business.integrationlayer.ImageScalingService
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Chapter
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaComposition
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlHost

/**
 * A [MediaMetadata.Builder] extension that populates its receiver with default values.
 *
 * The artwork is loaded through the image scaling service of [IlHost.PROD].
 *
 * @param metadata The underlying [MediaMetadata].
 * @param chapter The [Chapter] to extract data from.
 * @param mediaComposition The [MediaComposition] containing information about the media.
 *
 * @receiver A [MediaMetadata.Builder] created from the provided [MediaMetadata].
 */
val DefaultMediaMetaDataProvider: suspend MediaMetadata.Builder.(MediaMetadata, Chapter, MediaComposition) -> Unit =
    { metadata, chapter, _ ->
        setDefaultMediaMetadata(metadata, chapter, IlHost.PROD)
    }

/**
 * Populates this [MediaMetadata.Builder] with default values, loading the artwork through the image scaling service of [ilHost].
 *
 * @param metadata The underlying [MediaMetadata].
 * @param chapter The [Chapter] to extract data from.
 * @param ilHost The [IlHost] used to load the artwork image.
 */
internal fun MediaMetadata.Builder.setDefaultMediaMetadata(
    metadata: MediaMetadata,
    chapter: Chapter,
    ilHost: IlHost = IlHost.PROD,
) {
    metadata.title ?: setTitle(chapter.title)
    metadata.subtitle ?: chapter.lead?.let { setSubtitle(it) }
    metadata.description ?: chapter.description?.let { setDescription(it) }
    metadata.artworkUri ?: setArtworkUri(ImageScalingService(ilHost).getScaledImageUrl(chapter.imageUrl).toUri())
}
