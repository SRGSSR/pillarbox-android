/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.core.business.source

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource.Factory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import ch.srgssr.pillarbox.core.business.akamai.AkamaiTokenDataSource
import ch.srgssr.pillarbox.core.business.akamai.AkamaiTokenProvider
import ch.srgssr.pillarbox.core.business.exception.DataParsingException
import ch.srgssr.pillarbox.core.business.exception.ResourceNotFoundException
import ch.srgssr.pillarbox.core.business.extension.commandersActSource
import ch.srgssr.pillarbox.core.business.extension.getBlockReasonExceptionOrNull
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Chapter
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Drm
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaComposition
import ch.srgssr.pillarbox.core.business.integrationlayer.data.MediaCompositionResponse
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Resource
import ch.srgssr.pillarbox.core.business.integrationlayer.data.Type
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlUrl.Companion.toIlUrl
import ch.srgssr.pillarbox.core.business.integrationlayer.service.MediaCompositionService
import ch.srgssr.pillarbox.core.business.tracker.SRGEventLoggerTracker
import ch.srgssr.pillarbox.core.business.tracker.commandersact.CommandersActTracker
import ch.srgssr.pillarbox.core.business.tracker.comscore.ComScoreTracker
import ch.srgssr.pillarbox.player.PillarboxDsl
import ch.srgssr.pillarbox.player.asset.Asset
import ch.srgssr.pillarbox.player.asset.AssetLoader
import ch.srgssr.pillarbox.player.asset.PillarboxMetadata
import ch.srgssr.pillarbox.player.asset.UpdatableMediaItem
import ch.srgssr.pillarbox.player.network.HttpResultException
import ch.srgssr.pillarbox.player.tracker.FactoryData
import ch.srgssr.pillarbox.player.tracker.MediaItemTracker
import ch.srgssr.pillarbox.player.tracker.MediaItemTrackerData
import ch.srgssr.pillarbox.player.tracker.MutableMediaItemTrackerData
import ch.srgssr.pillarbox.player.utils.DebugLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

/**
 * Creates an [SRGAssetLoader] instance using a DSL-style configuration.
 *
 * **Basic usage**
 *
 * ```kotlin
 * val srgAssetLoader = SRGAssetLoader(context)
 * ```
 *
 * **Custom configuration**
 *
 * ```kotlin
 * val srgAssetLoader = SRGAssetLoader(context) {
 *      mediaCompositionService(CustomMediaCompositionService())
 * }
 * ```
 *
 * @param context The Android [Context] required for the asset loader.
 * @param block A lambda that receives an [SRGAssetLoaderConfig] instance, allowing you to customize the loader's settings.
 *
 * @return A [SRGAssetLoader] instance.
 */
@PillarboxDsl
fun SRGAssetLoader(context: Context, block: SRGAssetLoaderConfig.() -> Unit = {}): SRGAssetLoader {
    return SRGAssetLoaderConfig(context).apply(block).create()
}

/**
 *  Represents the MIME type for SRG SSR content.
 */
const val MimeTypeSrg = "${MimeTypes.BASE_TYPE_APPLICATION}/srg-ssr"

/**
 * An [AssetLoader] responsible for loading SRG assets.
 *
 * For scheduled livestreams, and for episodes whose resource is still a DVR ([Resource.dvr]), the [Asset.updateFlow] reloads the media
 * composition every 30 seconds while the item is playing, so that changes of the blocked segments, chapters, credits and metadata are applied
 * to the item being played. The stream URL is not updated.
 *
 * To create an instance of this class, use the [SRGAssetLoader] builder function:
 *
 * **Basic usage**
 *
 * ```kotlin
 * val srgAssetLoader = SRGAssetLoader(context)
 * ```
 *
 * **Custom configuration**
 *
 * ```kotlin
 * val srgAssetLoader = SRGAssetLoader(context) {
 *      mediaCompositionService(CustomMediaCompositionService())
 * }
 * ```
 */
@Suppress("LongParameterList")
class SRGAssetLoader internal constructor(
    akamaiTokenProvider: AkamaiTokenProvider,
    dataSourceFactory: Factory,
    private val mediaCompositionService: MediaCompositionService,
    private val commanderActTrackerFactory: MediaItemTracker.Factory<CommandersActTracker.Data>,
    private val comscoreTrackerFactory: MediaItemTracker.Factory<ComScoreTracker.Data>,
    private val customTrackerData: (MutableMediaItemTrackerData.(Resource, Chapter, MediaComposition) -> Unit)?,
    private val customMediaMetadata: (suspend MediaMetadata.Builder.(MediaMetadata, Chapter, MediaComposition) -> Unit)?,
    private val spriteSheetLoader: SpriteSheetLoader,
    private val spriteSheetLoaderCoroutineContext: CoroutineContext,
) : AssetLoader(
    mediaSourceFactory = DefaultMediaSourceFactory(AkamaiTokenDataSource.Factory(akamaiTokenProvider, dataSourceFactory))
) {

    private val defaultMediaMetadata: suspend MediaMetadata.Builder.(MediaMetadata, Chapter, MediaComposition) -> Unit =
        { resource, chapter, mediaComposition ->
            DefaultMediaMetaDataProvider.invoke(this, resource, chapter, mediaComposition)
            customMediaMetadata?.invoke(this, resource, chapter, mediaComposition)
        }

    override fun canLoadAsset(mediaItem: MediaItem): Boolean {
        val localConfiguration = mediaItem.localConfiguration ?: return false
        return localConfiguration.mimeType == MimeTypeSrg && runCatching {
            localConfiguration.uri.toIlUrl()
        }.isSuccess
    }

    override suspend fun loadAsset(mediaItem: MediaItem): Asset {
        val content = loadContent(mediaItem)
        val updateFlow: Flow<UpdatableMediaItem>? =
            if (content.shouldUpdatePeriodically) {
                createUpdateFlow(mediaItem)
            } else {
                null
            }

        return Asset(
            mediaSource = content.mediaSource,
            trackersData = content.trackerData.toMediaItemTrackerData(),
            mediaMetadata = createMediaMetadata(mediaItem, content),
            responseHeaders = content.responseHeaders,
            pillarboxMetadata = content.pillarboxMetadata,
            updateFlow = updateFlow,
        )
    }

    /**
     * Creates a cold [Flow] that reloads the media composition of [mediaItem] every 30 seconds, and emits the resulting [UpdatableMediaItem].
     * A failed reload is logged and skipped, so the flow keeps going until its collector is cancelled.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun createUpdateFlow(mediaItem: MediaItem): Flow<UpdatableMediaItem> {
        return flow {
            while (true) {
                delay(30.seconds)
                val update = try {
                    val content = loadContent(mediaItem)
                    UpdatableMediaItem(
                        pillarboxMetadata = content.pillarboxMetadata,
                        mediaMetadata = createMediaMetadata(mediaItem, content),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    DebugLogger.error("SRGAssetLoader", "Error while refreshing Media Composition", e)
                    null
                }
                update?.let { emit(it) }
            }
        }
    }

    private suspend fun createMediaMetadata(mediaItem: MediaItem, content: LoadedContent): MediaMetadata {
        return mediaItem.mediaMetadata.buildUpon().apply {
            defaultMediaMetadata.invoke(this, mediaItem.mediaMetadata, content.chapter, content.mediaComposition)
        }.build()
    }

    private suspend fun loadContent(mediaItem: MediaItem): LoadedContent {
        val localConfiguration = checkNotNull(mediaItem.localConfiguration)
        val resultWithHeaders = fetchMediaComposition(localConfiguration.uri)
        val result = resultWithHeaders.mediaComposition

        val chapter = result.mainChapter
        chapter.getBlockReasonExceptionOrNull()?.let {
            throw it
        }
        val resource = chapter.listResource?.firstOrNull() ?: throw ResourceNotFoundException() // backend should always return the best resource
        var uri = resource.url.toUri()
        if (resource.tokenType == Resource.TokenType.AKAMAI) {
            uri = AkamaiTokenDataSource.appendTokenQueryToUri(uri)
        }
        val trackerData = MutableMediaItemTrackerData()
        trackerData[SRGEventLoggerTracker::class.java] = FactoryData(SRGEventLoggerTracker.Factory(), Unit)
        getComScoreData(result, chapter, resource)?.let {
            trackerData[ComScoreTracker::class.java] = FactoryData(comscoreTrackerFactory, it)
        }
        getCommandersActData(mediaItem, result, chapter, resource)?.let {
            trackerData[CommandersActTracker::class.java] = FactoryData(commanderActTrackerFactory, it)
        }
        customTrackerData?.invoke(trackerData, resource, chapter, result)

        val loadingMediaItem = MediaItem.Builder()
            .setDrmConfiguration(fillDrmConfiguration(resource))
            .setUri(uri)
            .build()
        val contentMediaSource = mediaSourceFactory.createMediaSource(loadingMediaItem)
        val mediaSource = chapter.spriteSheet?.let {
            MergingMediaSource(
                contentMediaSource,
                SpriteSheetMediaSource(it, loadingMediaItem, spriteSheetLoader, spriteSheetLoaderCoroutineContext)
            )
        } ?: contentMediaSource
        val ilHost = localConfiguration.uri.toIlUrl().host

        return LoadedContent(
            mediaComposition = result,
            chapter = chapter,
            resource = resource,
            responseHeaders = resultWithHeaders.headers,
            mediaSource = mediaSource,
            trackerData = trackerData,
            pillarboxMetadata = PillarboxMetadata(
                blockedTimeRanges = SegmentAdapter.getBlockedTimeRanges(chapter.listSegment),
                chapters = ChapterAdapter.getChapters(result, ilHost),
                credits = TimeIntervalAdapter.getCredits(chapter.timeIntervalList)
            ),
        )
    }

    private suspend fun fetchMediaComposition(uri: Uri): MediaCompositionResponse {
        return mediaCompositionService.fetchMediaComposition(uri).getOrElse {
            throw when (it) {
                is HttpResultException -> it
                is SerializationException -> DataParsingException(it)
                else -> IOException(it.message)
            }
        }
    }

    private class LoadedContent(
        val mediaComposition: MediaComposition,
        val chapter: Chapter,
        val resource: Resource,
        val responseHeaders: Map<String, List<String>>,
        val mediaSource: MediaSource,
        val trackerData: MutableMediaItemTrackerData,
        val pillarboxMetadata: PillarboxMetadata,
    ) {
        /**
         * Whether the media composition should be reloaded periodically while the content is playing.
         */
        val shouldUpdatePeriodically: Boolean
            get() = when (chapter.type) {
                Type.SCHEDULED_LIVESTREAM -> true
                // A scheduled livestream ends as an episode. Its resource may remain a DVR for a short while, in which case
                // we apply the same rule as the scheduled livestream.
                Type.EPISODE -> resource.dvr
                else -> false
            }
    }

    /**
     * Encodes the ComScore and CommandersAct data, so that the playback of the downloaded media is tracked.
     *
     * The data added with [SRGAssetLoaderConfig.trackerData] is not stored, as it can't be encoded.
     */
    override fun encodeOfflineTrackersData(trackersData: MediaItemTrackerData): ByteArray {
        return OfflineTrackersData.from(
            comScoreData = trackersData[ComScoreTracker::class.java]?.data as? ComScoreTracker.Data,
            commandersActData = trackersData[CommandersActTracker::class.java]?.data as? CommandersActTracker.Data,
        ).encode()
    }

    override fun decodeOfflineTrackersData(data: ByteArray): MediaItemTrackerData? {
        val offlineTrackersData = OfflineTrackersData.decode(data) ?: return null
        val trackerData = MutableMediaItemTrackerData()
        trackerData[SRGEventLoggerTracker::class.java] = FactoryData(SRGEventLoggerTracker.Factory(), Unit)
        offlineTrackersData.comScoreData?.let {
            trackerData[ComScoreTracker::class.java] = FactoryData(comscoreTrackerFactory, it)
        }
        offlineTrackersData.commandersActData?.let {
            trackerData[CommandersActTracker::class.java] = FactoryData(commanderActTrackerFactory, it)
        }
        return trackerData.toMediaItemTrackerData()
    }

    private fun fillDrmConfiguration(resource: Resource): MediaItem.DrmConfiguration? {
        val drm = resource.drmList?.find { it.type == Drm.Type.WIDEVINE }
        return drm?.let {
            MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                .setLicenseUri(it.licenseUrl)
                .setMultiSession(true)
                .build()
        }
    }

    /**
     * ComScore (MediaPulse) doesn't want to track audio. Integration layer doesn't fill analytics labels for audio content,
     * but only in [chapter] and [resource]. MediaComposition will still have analytics content.
     */
    private fun getComScoreData(
        mediaComposition: MediaComposition,
        chapter: Chapter,
        resource: Resource
    ): ComScoreTracker.Data? {
        val comScoreData = mutableMapOf<String, String>().apply {
            chapter.comScoreAnalyticsLabels?.let {
                mediaComposition.comScoreAnalyticsLabels?.let { mediaComposition -> putAll(mediaComposition) }
                putAll(it)
            }
            resource.comScoreAnalyticsLabels?.let { putAll(it) }
        }
        return if (comScoreData.isNotEmpty()) {
            ComScoreTracker.Data(comScoreData)
        } else {
            null
        }
    }

    /**
     * CommandersAct doesn't want to track audio. Integration layer doesn't fill analytics labels for audio content,
     * but only in [chapter] and [resource]. MediaComposition will still have analytics content.
     */
    private fun getCommandersActData(
        mediaItem: MediaItem,
        mediaComposition: MediaComposition,
        chapter: Chapter,
        resource: Resource
    ): CommandersActTracker.Data? {
        val commandersActData = mutableMapOf<String, String>().apply {
            mediaComposition.analyticsLabels?.let { mediaComposition -> putAll(mediaComposition) }
            chapter.analyticsLabels?.let { putAll(it) }
            resource.analyticsLabels?.let { putAll(it) }
        }
        return if (commandersActData.isNotEmpty()) {
            CommandersActTracker.Data(assets = commandersActData, source = mediaItem.commandersActSource)
        } else {
            null
        }
    }
}
