/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.core.business

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.srgssr.pillarbox.core.business.SRGAssetLoaderTest.DummyMediaCompositionProvider.Companion.RESPONSE_HEADERS
import ch.srgssr.pillarbox.core.business.exception.BlockReasonException
import ch.srgssr.pillarbox.core.business.exception.ResourceNotFoundException
import ch.srgssr.pillarbox.core.business.integrationlayer.ImageScalingService
import ch.srgssr.pillarbox.core.business.integrationlayer.data.BlockReason
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Chapter
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaComposition
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaCompositionResponse
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaType
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Resource
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Segment
import ch.srgssr.pillarbox.core.business.integrationlayer.data.TimeInterval
import ch.srgssr.pillarbox.core.business.integrationlayer.data.TimeIntervalType
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Type
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlHost
import ch.srgssr.pillarbox.core.business.integrationlayer.service.MediaCompositionService
import ch.srgssr.pillarbox.core.business.source.MimeTypeSrg
import ch.srgssr.pillarbox.core.business.source.SRGAssetLoader
import ch.srgssr.pillarbox.core.business.source.SegmentAdapter
import ch.srgssr.pillarbox.core.business.source.TimeIntervalAdapter
import ch.srgssr.pillarbox.core.business.tracker.commandersact.CommandersActTracker
import ch.srgssr.pillarbox.core.business.tracker.comscore.ComScoreTracker
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class SRGAssetLoaderTest {

    private val mediaCompositionService = DummyMediaCompositionProvider()
    private lateinit var assetLoader: SRGAssetLoader

    @BeforeTest
    fun init() {
        val context: Context = ApplicationProvider.getApplicationContext()
        assetLoader = SRGAssetLoader(context) {
            mediaCompositionService(mediaCompositionService)
        }
    }

    @Test
    fun testCanLoadAsset() {
        assertTrue(assetLoader.canLoadAsset(SRGMediaItem("urn:rts:video:123")))
    }

    @Test
    fun testCanLoadAsset_emptyMediaItem() {
        assertFalse(assetLoader.canLoadAsset(MediaItem.EMPTY))
    }

    @Test
    fun testCanLoadAsset_invalidUri() {
        assertFalse(
            assetLoader.canLoadAsset(
                MediaItem.Builder()
                    .setMimeType(MimeTypeSrg)
                    .setUri("https://fake.il/mediaComposition/urn:rts:video:123/path")
                    .build()
            )
        )
    }

    @Test(expected = IllegalStateException::class)
    fun testNoMediaId() = runTest {
        assetLoader.loadAsset(MediaItem.Builder().build())
    }

    @Test(expected = IllegalArgumentException::class)
    fun testInvalidMediaId() = runTest {
        assetLoader.loadAsset(SRGMediaItem("urn:rts:show:radio:1234"))
    }

    @Test(expected = ResourceNotFoundException::class)
    fun testNoResource() = runTest {
        assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_NO_RESOURCES))
    }

    @Test
    fun testCompatibleResource() = runTest {
        assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_HLS_RESOURCE))
    }

    @Test
    fun testMetadata() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA))
        val metadata = asset.mediaMetadata
        val expected =
            MediaMetadata.Builder()
                .setTitle("Title")
                .setSubtitle("Lead")
                .setDescription("Description")
                .setArtworkUri(metadata.artworkUri)
                .build()
        assertEquals(expected, metadata)
    }

    @Test
    fun `artwork uses the host of the media item`() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA) {
                host(IlHost.STAGE)
            }
        )
        val expected = ImageScalingService(IlHost.STAGE).getScaledImageUrl(DummyMediaCompositionProvider.DUMMY_IMAGE_URL).toUri()
        assertEquals(expected, asset.mediaMetadata.artworkUri)
    }

    @Test
    fun testHeaders() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA))
        val responseHeaders = asset.responseHeaders
        assertEquals(RESPONSE_HEADERS, responseHeaders)
    }

    @Test
    fun testWithCustomMetadata() = runTest {
        val input = MediaMetadata.Builder()
            .setTitle("CustomTitle")
            .setSubtitle("CustomSubtitle")
            .setDescription("CustomDescription")
            .build()

        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA) {
                mediaMetadata(mediaMetadata = input)
            }
        )

        val metadata = asset.mediaMetadata
        val expected = input.buildUpon()
            .setArtworkUri(ImageScalingService().getScaledImageUrl(DummyMediaCompositionProvider.DUMMY_IMAGE_URL).toUri())
            .build()
        assertEquals(expected, metadata)
    }

    @Test
    fun testWithPartialCustomMetadata() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA) {
                mediaMetadata {
                    setTitle("CustomTitle")
                }
            }
        )
        val metadata = asset.mediaMetadata
        val expected = MediaMetadata.Builder()
            .setTitle("CustomTitle")
            .setSubtitle("Lead")
            .setDescription("Description")
            .setArtworkUri(ImageScalingService().getScaledImageUrl(DummyMediaCompositionProvider.DUMMY_IMAGE_URL).toUri())
            .build()
        assertEquals(expected, metadata)
    }

    @Test
    fun testCustomMetadataProvider() = runTest {
        assetLoader = SRGAssetLoader(ApplicationProvider.getApplicationContext()) {
            mediaCompositionService(mediaCompositionService)
            mediaMetaData { _, _, _ ->
                setTitle("My custom title")
                setSubtitle("My custom subtitle")
            }
        }
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_METADATA))
        assertEquals("My custom title", asset.mediaMetadata.title)
        assertEquals("My custom subtitle", asset.mediaMetadata.subtitle)
    }

    @Test(expected = BlockReasonException::class)
    fun testBlockReason() = runTest {
        assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_BLOCK_REASON)
        )
    }

    @Test
    fun testBlockedSegmentFillAssetBlockedIntervals() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_SEGMENT_BLOCK_REASON)
        )
        val expectedBlockTimeRanges = listOf(SegmentAdapter.getBlockedTimeRange(DummyMediaCompositionProvider.BLOCKED_SEGMENT))
        assertEquals(expectedBlockTimeRanges, asset.pillarboxMetadata.blockedTimeRanges)
    }

    @Test
    fun testTimeIntervals() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_TIME_INTERVALS)
        )
        val expectedCredits = TimeIntervalAdapter.getCredits(
            listOf(DummyMediaCompositionProvider.TIME_INTERVAL_1, DummyMediaCompositionProvider.TIME_INTERVAL_2)
        )
        assertEquals(expectedCredits, asset.pillarboxMetadata.credits)
    }

    @Test
    fun `MediaComposition with both analytics`() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_WITH_ANALYTICS)
        )
        val trackerData = asset.trackersData
        assertTrue { trackerData.isNotEmpty() }
        assertTrue { trackerData.contains(ComScoreTracker::class.java) }
        assertTrue { trackerData.contains(CommandersActTracker::class.java) }
    }

    @Test
    fun `MediaComposition with comscore only`() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_WITH_COMSCORE)
        )
        val trackerData = asset.trackersData
        assertTrue { trackerData.isNotEmpty() }
        assertTrue { trackerData.contains(ComScoreTracker::class.java) }
        assertFalse { trackerData.contains(CommandersActTracker::class.java) }
    }

    @Test
    fun `MediaComposition with commanders act only`() = runTest {
        val asset = assetLoader.loadAsset(
            SRGMediaItem(DummyMediaCompositionProvider.URN_WITH_COMMANDERS_ACT)
        )
        val trackerData = asset.trackersData
        assertTrue { trackerData.isNotEmpty() }
        assertFalse { trackerData.contains(ComScoreTracker::class.java) }
        assertTrue { trackerData.contains(CommandersActTracker::class.java) }
    }

    @Test
    fun `asset without update flow for an episode without DVR`() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_HLS_RESOURCE))

        assertNull(asset.updateFlow)
    }

    @Test
    fun `asset with update flow for an episode with DVR`() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_EPISODE_DVR))

        assertNotNull(asset.updateFlow)
    }

    @Test
    fun `asset without update flow for a livestream with DVR`() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_LIVESTREAM_DVR))

        assertNull(asset.updateFlow)
    }

    @Test
    fun `asset with update flow for a scheduled livestream without DVR`() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_SCHEDULED_LIVESTREAM))
        val updateFlow = assertNotNull(asset.updateFlow)

        val update = updateFlow.first()

        assertEquals(asset.pillarboxMetadata, update.pillarboxMetadata)
        assertEquals(asset.mediaMetadata, update.mediaMetadata)
        assertEquals(
            listOf(SegmentAdapter.getBlockedTimeRange(DummyMediaCompositionProvider.BLOCKED_SEGMENT)),
            update.pillarboxMetadata.blockedTimeRanges,
        )
        assertEquals("Scheduled livestream", update.mediaMetadata.title)
    }

    @Test
    fun `update flow emits every 30 seconds`() = runTest {
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_SCHEDULED_LIVESTREAM))
        val updateFlow = assertNotNull(asset.updateFlow)
        val startTime = currentTime

        updateFlow.take(2).collect()

        assertEquals(60_000L, currentTime - startTime)
    }

    @Test
    fun `update flow skips a failed refresh`() = runTest {
        var fetchCount = 0
        val failingFirstRefreshService = object : MediaCompositionService {
            override suspend fun fetchMediaComposition(uri: Uri): Result<MediaCompositionResponse> {
                fetchCount++
                // The first call loads the asset, the second one is the first refresh
                return if (fetchCount == 2) {
                    Result.failure(IOException("Network error"))
                } else {
                    mediaCompositionService.fetchMediaComposition(uri)
                }
            }
        }
        val assetLoader = SRGAssetLoader(ApplicationProvider.getApplicationContext()) {
            mediaCompositionService(failingFirstRefreshService)
        }
        val asset = assetLoader.loadAsset(SRGMediaItem(DummyMediaCompositionProvider.URN_SCHEDULED_LIVESTREAM))
        val updateFlow = assertNotNull(asset.updateFlow)
        val startTime = currentTime

        val update = updateFlow.first()

        assertEquals(60_000L, currentTime - startTime)
        assertEquals(3, fetchCount)
        assertEquals(asset.pillarboxMetadata, update.pillarboxMetadata)
    }

    internal class DummyMediaCompositionProvider : MediaCompositionService {

        override suspend fun fetchMediaComposition(uri: Uri): Result<MediaCompositionResponse> {
            return fetchMediaCompositionInternal(uri).map { mediaComposition ->
                MediaCompositionResponse(mediaComposition = mediaComposition, headers = RESPONSE_HEADERS)
            }
        }

        @Suppress("CyclomaticComplexMethod")
        private fun fetchMediaCompositionInternal(uri: Uri): Result<MediaComposition> {
            return when (val urn = uri.lastPathSegment) {
                URN_NO_RESOURCES -> Result.success(createMediaComposition(urn, null))
                URN_EMPTY_RESOURCES -> Result.success(createMediaComposition(urn, emptyList()))
                URN_HLS_RESOURCE -> Result.success(createMediaComposition(urn, listOf(createResource(Resource.Type.HLS))))
                URN_INCOMPATIBLE_RESOURCE -> Result.success(createMediaComposition(urn, listOf(createResource(Resource.Type.UNKNOWN))))

                URN_METADATA -> {
                    val chapter = Chapter(
                        urn = urn,
                        title = "Title",
                        lead = "Lead",
                        description = "Description",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = listOf(SEGMENT_1, SEGMENT_2),
                        mediaType = MediaType.VIDEO,
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(chapter)))
                }

                URN_BLOCK_REASON -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Blocked media",
                        blockReason = BlockReason.UNKNOWN,
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = listOf(SEGMENT_1, SEGMENT_2),
                        mediaType = MediaType.VIDEO,
                        type = Type.EPISODE,
                    )

                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter)))
                }

                URN_SEGMENT_BLOCK_REASON -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Blocked segment media",
                        blockReason = null,
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = listOf(SEGMENT_1, BLOCKED_SEGMENT),
                        mediaType = MediaType.VIDEO,
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter, CHAPTER_1, CHAPTER_2)))
                }

                URN_TIME_INTERVALS -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Time intervals",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = null,
                        mediaType = MediaType.VIDEO,
                        timeIntervalList = listOf(TIME_INTERVAL_1, TIME_INTERVAL_2),
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter)))
                }

                URN_WITH_ANALYTICS -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Audio with analytics",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = null,
                        mediaType = MediaType.AUDIO,
                        // None empty labels
                        comScoreAnalyticsLabels = mutableMapOf("key1" to "data"),
                        analyticsLabels = mutableMapOf("key1" to "data"),
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter)))
                }

                URN_WITH_COMSCORE -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Content with Comscore analytics",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = null,
                        mediaType = MediaType.VIDEO,
                        // None empty labels
                        comScoreAnalyticsLabels = mutableMapOf("key1" to "data"),
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter)))
                }

                URN_WITH_COMMANDERS_ACT -> {
                    val mainChapter = Chapter(
                        urn = urn,
                        title = "Content with CommandersAct analytics",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        listSegment = null,
                        mediaType = MediaType.AUDIO,
                        analyticsLabels = mutableMapOf("key1" to "data"),
                        type = Type.EPISODE,
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(mainChapter)))
                }

                URN_SCHEDULED_LIVESTREAM -> {
                    val chapter = Chapter(
                        urn = urn,
                        title = "Scheduled livestream",
                        listResource = listOf(createResource(Resource.Type.HLS)),
                        imageUrl = DUMMY_IMAGE_URL,
                        mediaType = MediaType.VIDEO,
                        type = Type.SCHEDULED_LIVESTREAM,
                        listSegment = listOf(BLOCKED_SEGMENT),
                    )
                    Result.success(MediaComposition(chapterUrn = urn, listChapter = listOf(chapter)))
                }

                URN_EPISODE_DVR -> Result.success(createMediaComposition(urn, listOf(createResource(Resource.Type.HLS, dvr = true))))

                URN_LIVESTREAM_DVR -> Result.success(
                    createMediaComposition(urn, listOf(createResource(Resource.Type.HLS, dvr = true)), type = Type.LIVESTREAM)
                )

                else -> Result.failure(IllegalArgumentException("No resource found"))
            }
        }

        companion object {
            const val URN_NO_RESOURCES = "urn:rts:video:no_resources"
            const val URN_EMPTY_RESOURCES = "urn:rts:video:empty"
            const val URN_HLS_RESOURCE = "urn:rts:video:resource_hls"
            const val URN_METADATA = "urn:rts:video:resource_metadata"
            const val URN_INCOMPATIBLE_RESOURCE = "urn:rts:video:resource_incompatible"
            const val URN_BLOCK_REASON = "urn:rts:video:block_reason"
            const val URN_SEGMENT_BLOCK_REASON = "urn:rts:video:segment_block_reason"
            const val URN_TIME_INTERVALS = "urn:rts:video:time_intervals"
            const val DUMMY_IMAGE_URL = "https://image.png"
            const val URN_WITH_ANALYTICS = "urn:rts:video:analytics"
            const val URN_WITH_COMSCORE = "urn:rts:video:comscore"
            const val URN_WITH_COMMANDERS_ACT = "urn:rts:audio:commandersact"
            const val URN_SCHEDULED_LIVESTREAM = "urn:rts:video:scheduled_livestream"
            const val URN_EPISODE_DVR = "urn:rts:video:episode_dvr"
            const val URN_LIVESTREAM_DVR = "urn:rts:video:livestream_dvr"
            val SEGMENT_1 = Segment(
                urn = "s1",
                title = "title",
                markIn = 0,
                markOut = 1
            )
            val SEGMENT_2 = Segment(
                urn = "s2",
                title = "title",
                markIn = 2,
                markOut = 3
            )
            val BLOCKED_SEGMENT = Segment(
                urn = "blocked",
                title = "Blocked segment",
                markIn = 4,
                markOut = 5,
                blockReason = BlockReason.UNKNOWN,
            )

            val TIME_INTERVAL_1 = TimeInterval(
                markIn = 10L,
                markOut = 20L,
                type = TimeIntervalType.OPENING_CREDITS,
            )
            val TIME_INTERVAL_2 = TimeInterval(
                markIn = 40L,
                markOut = 100L,
                type = TimeIntervalType.CLOSING_CREDITS,
            )

            val CHAPTER_1 = Chapter(
                urn = "urn:chapter1",
                title = "Blocked segment media",
                blockReason = null,
                listResource = listOf(createResource(Resource.Type.HLS)),
                imageUrl = DUMMY_IMAGE_URL,
                fullLengthUrn = "urn:full_length",
                fullLengthMarkIn = 0,
                fullLengthMarkOut = 10,
                mediaType = MediaType.VIDEO,
                type = Type.EPISODE,
            )

            val CHAPTER_2 = Chapter(
                urn = "urn:chapter2",
                title = "Blocked segment media",
                blockReason = null,
                listResource = listOf(createResource(Resource.Type.HLS)),
                imageUrl = DUMMY_IMAGE_URL,
                fullLengthUrn = "urn:full_length",
                fullLengthMarkIn = 20,
                fullLengthMarkOut = 30,
                mediaType = MediaType.VIDEO,
                type = Type.EPISODE,
            )

            val RESPONSE_HEADERS = mapOf(
                "access-control-allow-headers" to listOf("Authorization", "Content-Type", "Accept-Language", "X-Platform", "X-Profile-Id"),
                "access-control-allow-methods" to listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"),
                "akamai-grn" to listOf("0.8cd5ce17.1789113303.52617d6"),
                "cache-control" to listOf("max-age=60"),
                "connection" to listOf("keep-alive"),
                "content-type" to listOf("application/json;charset=UTF-8"),
                "date" to listOf("Fri, 11 Sep 2026 07:55:03 GMT"),
                "vary" to listOf("Accept-Encoding"),
                "x-content-type-options" to listOf("nosniff"),
                "x-debug-advanced-override-executed" to listOf("true"),
                "x-debug-ak-client-ip" to listOf("62.202.35.210"),
                "x-debug-ak-client-real-ip" to listOf("62.202.35.210"),
                "x-debug-edp-category-available" to listOf("rp", "pv"),
                "x-location-info" to listOf("CH"),
                "x-proxy-detection-info" to listOf("rp", "pv"),
                "x-tracing-id" to listOf("6aa3b3d7-30fb693928bc20d5555f4552"),
            )

            fun createMediaComposition(urn: String, listResource: List<Resource>?, type: Type = Type.EPISODE): MediaComposition {
                return MediaComposition(
                    urn,
                    listOf(
                        Chapter(
                            urn = urn,
                            title = urn,
                            listResource = listResource,
                            imageUrl = DUMMY_IMAGE_URL,
                            mediaType = MediaType.VIDEO,
                            type = type,
                        )
                    )
                )
            }

            fun createResource(type: Resource.Type, dvr: Boolean = false): Resource {
                return Resource(url = "", type = type, dvr = dvr)
            }
        }
    }
}
