/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.lists

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Radio
import androidx.compose.ui.graphics.vector.ImageVector
import ch.srg.dataProvider.integrationlayer.request.parameters.Bu
import ch.srgssr.pillarbox.core.business.integrationlayer.service.IlHost
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.ContentList

/**
 * The servers available in the Lists tab. Lists are always loaded from the integration layer environment matching the server, while
 * media are played from [host].
 *
 * @property label The name displayed to the user.
 * @property host The [IlHost] used to play media.
 */
internal enum class ListsServer(val label: String, val host: IlHost) {
    PRODUCTION("Production", IlHost.PROD),
    STAGE("Stage", IlHost.STAGE),
    TEST("Test", IlHost.TEST),
    PLAY_PLUS_PRODUCTION("Play+ Production", IlHost.PLAY_PLUS_PRODUCTION),
    PLAY_PLUS_INTEGRATION("Play+ Integration", IlHost.PLAY_PLUS_INTEGRATION),
    PLAY_PLUS_DEVELOPMENT("Play+ Development", IlHost.PLAY_PLUS_DEVELOPMENT),
}

/**
 * The business units available in the Lists tab.
 */
internal val listsBus = listOf(Bu.RSI, Bu.RTR, Bu.RTS, Bu.SRF)

/**
 * A section of the Lists home.
 *
 * @property title The title of the section.
 * @property icon The icon of the section.
 * @property entries The entries of the section.
 */
internal data class ListsHomeSection(
    val title: String,
    val icon: ImageVector,
    val entries: List<ListsHomeEntry>,
)

/**
 * An entry of the Lists home.
 *
 * @property title The title of the entry.
 * @property contentList The [ContentList] opened by the entry.
 */
internal data class ListsHomeEntry(
    val title: String,
    val contentList: ContentList,
)

private enum class RadioChannel(val bu: Bu, val id: String, val title: String) {
    RSI_RETE_UNO(Bu.RSI, "rete-uno", "Rete Uno"),
    RSI_RETE_DUE(Bu.RSI, "rete-due", "Rete Due"),
    RSI_RETE_TRE(Bu.RSI, "rete-tre", "Rete Tre"),
    RTR(Bu.RTR, "12fb886e-b7aa-4e55-beb2-45dbc619f3c4", "Radio RTR"),
    RTS_LA_PREMIERE(Bu.RTS, "a9e7621504c6959e35c3ecbe7f6bed0446cdf8da", "RTS Première"),
    RTS_ESPACE_2(Bu.RTS, "a83f29dee7a5d0d3f9fccdb9c92161b1afb512db", "RTS Espace 2"),
    RTS_COULEUR_3(Bu.RTS, "8ceb28d9b3f1dd876d1df1780f908578cbefc3d7", "RTS Couleur 3"),
    RTS_OPTION_MUSIQUE(Bu.RTS, "f8517e5319a515e013551eea15aa114fa5cfbc3a", "RTS Option Musique"),
    RTS_PODCASTS_ORIGINAUX(Bu.RTS, "123456789101112131415161718192021222324x", "Podcasts"),
    SRF_1(Bu.SRF, "69e8ac16-4327-4af4-b873-fd5cd6e895a7", "Radio SRF 1"),
    SRF_2_KULTUR(Bu.SRF, "c8537421-c9c5-4461-9c9c-c15816458b46", "Radio SRF 2 Kultur"),
    SRF_3(Bu.SRF, "dd0fa1ba-4ff6-4e1a-ab74-d7e49057d96f", "Radio SRF 3"),
    SRF_4_NEWS(Bu.SRF, "ee1fb348-2b6a-4958-9aac-ec6c87e190da", "Radio SRF 4 News"),
    SRF_MUSIKWELLE(Bu.SRF, "a9c5c070-8899-46c7-ac27-f04f1be902fd", "Radio SRF Musikwelle"),
    SRF_VIRUS(Bu.SRF, "66815fe2-9008-4853-80a5-f9caaffdf3a9", "Radio SRF Virus"),
}

/**
 * Returns the sections of the Lists home for [bu], like the iOS demo.
 */
internal fun listsHomeSections(bu: Bu): List<ListsHomeSection> {
    val channels = RadioChannel.entries.filter { it.bu == bu }
    val livestreams = buildList {
        add(ListsHomeEntry("TV Livestreams", ContentList.TVLivestreams(bu)))
        add(ListsHomeEntry("Radio Livestreams", ContentList.RadioLiveStreams(bu)))
        if (bu != Bu.RTR) {
            add(ListsHomeEntry("Live Center", ContentList.TVLiveCenter(bu)))
        }
        add(ListsHomeEntry("Live Web", ContentList.TVLiveWeb(bu)))
    }

    return listOf(
        ListsHomeSection(
            title = "On-demand Video",
            icon = Icons.Default.PlayCircleOutline,
            entries = listOf(
                ListsHomeEntry("TV Topics", ContentList.TVTopics(bu)),
                ListsHomeEntry("TV Latest Videos", ContentList.TVLatestMedias(bu)),
                ListsHomeEntry("TV Shows", ContentList.TVShows(bu)),
            ),
        ),
        ListsHomeSection(
            title = "Livestreams",
            icon = Icons.Default.LiveTv,
            entries = livestreams,
        ),
        ListsHomeSection(
            title = "Latest Audios",
            icon = Icons.Default.Headphones,
            entries = channels.map { ListsHomeEntry(it.title, ContentList.RadioLatestMediasForChannel(bu, it.id, it.title)) },
        ),
        ListsHomeSection(
            title = "Radio Shows",
            icon = Icons.Default.Radio,
            entries = channels.map { ListsHomeEntry(it.title, ContentList.RadioShowsForChannel(bu, it.id, it.title)) },
        ),
    )
}

/**
 * The title of this [ContentList], as shown at the top of its screen.
 */
internal val ContentList.listTitle: String
    get() = when (this) {
        is ContentList.TVTopics -> "TV Topics"
        is ContentList.TVShows -> "TV Shows"
        is ContentList.TVLatestMedias -> "TV Latest Videos"
        is ContentList.TVLivestreams -> "TV Livestreams"
        is ContentList.TVLiveCenter -> "Live Center"
        is ContentList.TVLiveWeb -> "Live Web"
        is ContentList.RadioLiveStreams -> "Radio Livestreams"
        is ContentList.RadioShows -> "Radio Shows"
        is ContentList.RadioLatestMedias -> "Latest Audios"
        else -> destinationTitle
    }
