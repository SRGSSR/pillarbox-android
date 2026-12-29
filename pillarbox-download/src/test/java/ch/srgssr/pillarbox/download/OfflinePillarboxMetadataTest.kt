/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.download

import android.net.Uri
import androidx.media3.common.MediaMetadata
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.srgssr.pillarbox.player.asset.PillarboxMetadata
import ch.srgssr.pillarbox.player.asset.timeRange.BlockedTimeRange
import ch.srgssr.pillarbox.player.asset.timeRange.Chapter
import ch.srgssr.pillarbox.player.asset.timeRange.Credit
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class OfflinePillarboxMetadataTest {
    @Test
    fun `encode and decode metadata`() {
        val offlineMetadata = assertNotNull(OfflinePillarboxMetadata.from(METADATA))
        val decoded = OfflinePillarboxMetadata.decode(offlineMetadata.encode())

        assertEquals(METADATA, decoded?.toPillarboxMetadata())
    }

    @Test
    fun `encode and decode chapter without media metadata`() {
        val metadata = PillarboxMetadata(chapters = listOf(Chapter(id = "c1", start = 0L, end = 10L, mediaMetadata = MediaMetadata.EMPTY)))
        val decoded = OfflinePillarboxMetadata.decode(assertNotNull(OfflinePillarboxMetadata.from(metadata)).encode())

        assertEquals(metadata, decoded?.toPillarboxMetadata())
    }

    @Test
    fun `only title, description and artwork URI of chapters are stored`() {
        val chapter = Chapter(
            id = "c1",
            start = 0L,
            end = 10L,
            mediaMetadata = MediaMetadata.Builder()
                .setTitle("Title")
                .setSubtitle("Subtitle")
                .build(),
        )
        val decoded = OfflinePillarboxMetadata.decode(
            assertNotNull(OfflinePillarboxMetadata.from(PillarboxMetadata(chapters = listOf(chapter)))).encode()
        )

        val decodedChapter = decoded?.toPillarboxMetadata()?.chapters?.single()
        assertEquals("Title", decodedChapter?.mediaMetadata?.title)
        assertNull(decodedChapter?.mediaMetadata?.subtitle)
    }

    @Test
    fun `empty metadata is not stored`() {
        assertNull(OfflinePillarboxMetadata.from(PillarboxMetadata.EMPTY))
    }

    @Test
    fun `decode invalid data`() {
        assertNull(OfflinePillarboxMetadata.decode("invalid".encodeToByteArray()))
        assertNull(OfflinePillarboxMetadata.decode("""{"credits":[{"type":"unknown","start":0,"end":1}]}""".encodeToByteArray()))
    }

    @Test
    fun `decode ignores unknown keys`() {
        val decoded = OfflinePillarboxMetadata.decode("""{"blockedTimeRanges":[{"start":1,"end":2}],"unknown":true}""".encodeToByteArray())

        assertEquals(
            PillarboxMetadata(blockedTimeRanges = listOf(BlockedTimeRange(start = 1L, end = 2L))),
            decoded?.toPillarboxMetadata(),
        )
    }

    private companion object {
        private val METADATA = PillarboxMetadata(
            chapters = listOf(
                Chapter(
                    id = "urn:rts:video:1",
                    start = 0L,
                    end = 60_000L,
                    mediaMetadata = MediaMetadata.Builder()
                        .setTitle("Chapter 1")
                        .setDescription("Description 1")
                        .setArtworkUri(Uri.parse("https://example.com/image1.jpg"))
                        .build(),
                ),
                Chapter(
                    id = "urn:rts:video:2",
                    start = 60_000L,
                    end = 120_000L,
                    mediaMetadata = MediaMetadata.Builder()
                        .setTitle("Chapter 2")
                        .build(),
                ),
            ),
            credits = listOf(
                Credit.Opening(start = 0L, end = 5_000L),
                Credit.Closing(start = 110_000L, end = 120_000L),
            ),
            blockedTimeRanges = listOf(
                BlockedTimeRange(start = 30_000L, end = 40_000L, reason = "GEOBLOCK", id = "segment1"),
                BlockedTimeRange(start = 50_000L, end = 55_000L),
            ),
        )
    }
}
