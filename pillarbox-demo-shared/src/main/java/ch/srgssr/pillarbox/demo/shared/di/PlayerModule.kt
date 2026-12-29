/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.shared.di

import android.content.Context
import ch.srg.dataProvider.integrationlayer.dependencies.modules.IlServiceModule
import ch.srg.dataProvider.integrationlayer.dependencies.modules.OkHttpModule
import ch.srgssr.dataprovider.paging.DataProviderPaging
import ch.srgssr.pillarbox.core.business.PillarboxExoPlayer
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlHost
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlLocation
import ch.srgssr.pillarbox.demo.shared.source.BlockedTimeRangeAssetLoader
import ch.srgssr.pillarbox.demo.shared.source.CustomAssetLoader
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.data.ILRepository
import ch.srgssr.pillarbox.player.PillarboxExoPlayer
import ch.srgssr.pillarbox.player.PreloadConfiguration
import ch.srgssr.pillarbox.player.offline.DownloadedMediaProvider
import okhttp3.Interceptor
import okhttp3.Response
import kotlin.time.Duration.Companion.seconds
import ch.srg.dataProvider.integrationlayer.request.IlHost as DataProviderIlHost

/**
 * Dependencies to make custom Dependency Injection
 */
object PlayerModule {
    /**
     * Provide default player that allow to play urls and urns content from the SRG
     *
     * @param context The [Context].
     * @param downloadedMediaProvider The [DownloadedMediaProvider] used to play downloaded media offline, if any.
     */
    fun provideDefaultPlayer(context: Context, downloadedMediaProvider: DownloadedMediaProvider? = null): PillarboxExoPlayer {
        return PillarboxExoPlayer(context = context) {
            +CustomAssetLoader(context)
            +BlockedTimeRangeAssetLoader(context)
            preloadConfiguration(PreloadConfiguration(10.seconds))
            downloadedMediaProvider(downloadedMediaProvider)
        }
    }

    /**
     * Create il repository
     */
    fun createIlRepository(
        context: Context,
        ilHost: IlHost = IlHost.PROD,
        forceSAM: Boolean = false,
        ilLocation: IlLocation? = null,
    ): ILRepository {
        val okHttp = OkHttpModule.createOkHttpClient(context)
            .newBuilder()
            .addInterceptor(SamInterceptor(forceSAM))
            .addInterceptor(LocationInterceptor(ilLocation))
            .build()
        val ilService = IlServiceModule.createIlService(okHttp, ilHost = ilHost.toDataProviderIlHost(forceSAM))
        return ILRepository(dataProviderPaging = DataProviderPaging(ilService), ilService = ilService)
    }

    /**
     * Lists are always loaded from the integration layer (https://il…). A Play+ host uses the integration layer environment it matches.
     */
    private fun IlHost.toDataProviderIlHost(forceSAM: Boolean): DataProviderIlHost {
        return when (this) {
            IlHost.PROD, IlHost.PLAY_PLUS_PRODUCTION -> if (forceSAM) DataProviderIlHost.PROD_SAM else DataProviderIlHost.PROD
            IlHost.STAGE, IlHost.PLAY_PLUS_INTEGRATION -> if (forceSAM) DataProviderIlHost.STAGE_SAM else DataProviderIlHost.STAGE
            IlHost.TEST, IlHost.PLAY_PLUS_DEVELOPMENT -> if (forceSAM) DataProviderIlHost.TEST_SAM else DataProviderIlHost.TEST
        }
    }

    private class SamInterceptor(private val forceSAM: Boolean) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (!forceSAM) {
                return chain.proceed(request)
            }

            val newUrl = request.url
                .newBuilder()
                .addQueryParameter("forceSAM", "true")
                .build()
            val newRequest = request.newBuilder()
                .url(newUrl)
                .build()

            return chain.proceed(newRequest)
        }
    }

    private class LocationInterceptor(private val location: IlLocation?) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (location == null) {
                return chain.proceed(request)
            }

            val newUrl = request.url
                .newBuilder()
                .addQueryParameter("forceLocation", location.toString())
                .build()
            val newRequest = request.newBuilder()
                .url(newUrl)
                .build()

            return chain.proceed(newRequest)
        }
    }
}
