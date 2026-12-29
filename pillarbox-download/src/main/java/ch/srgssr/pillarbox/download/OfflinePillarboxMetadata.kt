/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.download

import android.net.Uri
import androidx.media3.common.MediaMetadata
import ch.srgssr.pillarbox.player.asset.PillarboxMetadata
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ch.srgssr.pillarbox.player.asset.timeRange.BlockedTimeRange as PlayerBlockedTimeRange
import ch.srgssr.pillarbox.player.asset.timeRange.Chapter as PlayerChapter
import ch.srgssr.pillarbox.player.asset.timeRange.Credit as PlayerCredit

/**
 * The [PillarboxMetadata] of a media (chapters, credits and blocked time ranges), stored with its download so that it is available during
 * offline playback.
 *
 * Only the title, description and artwork URI of the [MediaMetadata] of the chapters are stored.
 */
@Serializable
internal data class OfflinePillarboxMetadata(
    @SerialName("chapters") val chapters: List<Chapter> = emptyList(),
    @SerialName("credits") val credits: List<Credit> = emptyList(),
    @SerialName("blockedTimeRanges") val blockedTimeRanges: List<BlockedTimeRange> = emptyList(),
) {
    @Serializable
    data class Chapter(
        @SerialName("id") val id: String,
        @SerialName("start") val start: Long,
        @SerialName("end") val end: Long,
        @SerialName("title") val title: String? = null,
        @SerialName("description") val description: String? = null,
        @SerialName("artworkUri") val artworkUri: String? = null,
    )

    @Serializable
    data class Credit(
        @SerialName("type") val type: Type,
        @SerialName("start") val start: Long,
        @SerialName("end") val end: Long,
    ) {
        @Serializable
        enum class Type {
            @SerialName("opening")
            Opening,

            @SerialName("closing")
            Closing,
        }
    }

    @Serializable
    data class BlockedTimeRange(
        @SerialName("start") val start: Long,
        @SerialName("end") val end: Long,
        @SerialName("reason") val reason: String? = null,
        @SerialName("id") val id: String? = null,
    )

    fun toPillarboxMetadata(): PillarboxMetadata {
        return PillarboxMetadata(
            chapters = chapters.map { it.toChapter() },
            credits = credits.map { it.toCredit() },
            blockedTimeRanges = blockedTimeRanges.map { it.toBlockedTimeRange() },
        )
    }

    fun encode(): ByteArray {
        return json.encodeToString(this).encodeToByteArray()
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Returns the [OfflinePillarboxMetadata] of [metadata], or `null` if it is empty.
         */
        fun from(metadata: PillarboxMetadata): OfflinePillarboxMetadata? {
            if (metadata.chapters.isEmpty() && metadata.credits.isEmpty() && metadata.blockedTimeRanges.isEmpty()) return null
            return OfflinePillarboxMetadata(
                chapters = metadata.chapters.map { it.toOfflineChapter() },
                credits = metadata.credits.map { it.toOfflineCredit() },
                blockedTimeRanges = metadata.blockedTimeRanges.map { it.toOfflineBlockedTimeRange() },
            )
        }

        /**
         * Decodes the data encoded with [encode], or returns `null` if it is invalid.
         */
        fun decode(data: ByteArray): OfflinePillarboxMetadata? {
            return try {
                json.decodeFromString<OfflinePillarboxMetadata>(data.decodeToString())
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun PlayerChapter.toOfflineChapter(): Chapter {
            return Chapter(
                id = id,
                start = start,
                end = end,
                title = mediaMetadata.title?.toString(),
                description = mediaMetadata.description?.toString(),
                artworkUri = mediaMetadata.artworkUri?.toString(),
            )
        }

        private fun Chapter.toChapter(): PlayerChapter {
            return PlayerChapter(
                id = id,
                start = start,
                end = end,
                mediaMetadata = MediaMetadata.Builder()
                    .setTitle(title)
                    .setDescription(description)
                    .setArtworkUri(artworkUri?.let(Uri::parse))
                    .build(),
            )
        }

        private fun PlayerCredit.toOfflineCredit(): Credit {
            val type = when (this) {
                is PlayerCredit.Opening -> Credit.Type.Opening
                is PlayerCredit.Closing -> Credit.Type.Closing
            }
            return Credit(type = type, start = start, end = end)
        }

        private fun Credit.toCredit(): PlayerCredit {
            return when (type) {
                Credit.Type.Opening -> PlayerCredit.Opening(start = start, end = end)
                Credit.Type.Closing -> PlayerCredit.Closing(start = start, end = end)
            }
        }

        private fun PlayerBlockedTimeRange.toOfflineBlockedTimeRange(): BlockedTimeRange {
            return BlockedTimeRange(start = start, end = end, reason = reason, id = id)
        }

        private fun BlockedTimeRange.toBlockedTimeRange(): PlayerBlockedTimeRange {
            return PlayerBlockedTimeRange(start = start, end = end, reason = reason, id = id)
        }
    }
}
