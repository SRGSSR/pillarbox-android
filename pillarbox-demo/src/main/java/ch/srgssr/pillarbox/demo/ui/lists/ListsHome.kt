/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import androidx.paging.compose.collectAsLazyPagingItems
import ch.srg.dataProvider.integrationlayer.request.parameters.Bu
import ch.srgssr.pillarbox.demo.DemoPageView
import ch.srgssr.pillarbox.demo.composable
import ch.srgssr.pillarbox.demo.shared.data.DemoItem
import ch.srgssr.pillarbox.demo.shared.ui.NavigationRoutes
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.ContentList
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.ContentListViewModel
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.data.Content
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.data.ILRepository
import ch.srgssr.pillarbox.demo.ui.components.DemoListItemView
import ch.srgssr.pillarbox.demo.ui.components.DemoListSectionView
import ch.srgssr.pillarbox.demo.ui.downloads.DemoItemDownloadButton
import ch.srgssr.pillarbox.demo.ui.player.SimplePlayerActivity
import ch.srgssr.pillarbox.demo.ui.theme.PillarboxTheme
import ch.srgssr.pillarbox.demo.ui.theme.paddings

private val defaultListsLevels = listOf("app", "pillarbox", "lists")

/**
 * Build Navigation for integration layer list view
 *
 * @param navController The [NavController] used to open the lists.
 * @param ilRepository The repository used to load the lists.
 * @param server The [ListsServer] from which media are played.
 * @param bu The [Bu] whose lists are shown.
 */
internal fun NavGraphBuilder.listsNavGraph(
    navController: NavController,
    ilRepository: ILRepository,
    server: ListsServer,
    bu: Bu,
) {
    val toDemoItem = { contentList: ContentList, media: Content.Media ->
        DemoItem.URN(
            title = media.title,
            urn = media.urn,
            host = server.host,
            languageTag = contentList.languageTag,
        )
    }
    val contentClick = { contentList: ContentList, content: Content ->
        when (content) {
            is Content.Show -> {
                val nextContentList = ContentList.LatestMediaForShow(
                    urn = content.urn,
                    show = content.title,
                    languageTag = contentList.languageTag,
                )

                navController.navigate(nextContentList)
            }

            is Content.Topic -> {
                val nextContentList = ContentList.LatestMediaForTopic(
                    urn = content.urn,
                    topic = content.title,
                    languageTag = contentList.languageTag,
                )

                navController.navigate(nextContentList)
            }

            is Content.Media -> {
                SimplePlayerActivity.startActivity(navController.context, toDemoItem(contentList, content))
            }

            is Content.Channel -> {
                val nextContentList = when (contentList) {
                    is ContentList.RadioShows -> ContentList.RadioShowsForChannel(
                        bu = contentList.bu,
                        channelId = content.id,
                        channelTitle = content.title
                    )

                    is ContentList.RadioLatestMedias -> ContentList.RadioLatestMediasForChannel(
                        bu = contentList.bu,
                        channelId = content.id,
                        channelTitle = content.title
                    )

                    else -> error("Unsupported content list")
                }

                navController.navigate(nextContentList)
            }
        }
    }

    composable<NavigationRoutes.ContentLists>(DemoPageView("home", defaultListsLevels)) {
        ListsHome(sections = listsHomeSections(bu)) { contentList ->
            navController.navigate(contentList)
        }
    }

    addContentListRoute<ContentList.TVTopics>(trackerTitle = "tv-topics", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.TVShows>(trackerTitle = "tv-shows", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.TVLatestMedias>(trackerTitle = "tv-latest-videos", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.TVLivestreams>(trackerTitle = "tv-livestreams", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.TVLiveCenter>(trackerTitle = "live-center", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.TVLiveWeb>(trackerTitle = "live-web", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.RadioLiveStreams>(trackerTitle = "radio-livestreams", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.RadioLatestMedias>(trackerTitle = "latest-audios", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.RadioShows>(trackerTitle = "shows", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.LatestMediaForShow>(trackerTitle = "latest-media-for-show", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.LatestMediaForTopic>(trackerTitle = "latest-media-for-topic", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.RadioShowsForChannel>(trackerTitle = "shows-for-channel", ilRepository, contentClick, toDemoItem)

    addContentListRoute<ContentList.RadioLatestMediasForChannel>(trackerTitle = "latest-audios-for-channel", ilRepository, contentClick, toDemoItem)
}

private inline fun <reified T : ContentList> NavGraphBuilder.addContentListRoute(
    trackerTitle: String,
    ilRepository: ILRepository,
    crossinline onClick: (contentList: T, content: Content) -> Unit,
    crossinline toDemoItem: (contentList: T, media: Content.Media) -> DemoItem,
) {
    composable<T>(pageView = DemoPageView(trackerTitle, defaultListsLevels)) { navBackStackEntry ->
        val contentList = navBackStackEntry.toRoute<T>()
        val viewModel = viewModel<ContentListViewModel>(
            factory = ContentListViewModel.Factory(
                ilRepository = ilRepository,
                contentList = contentList,
            )
        )

        ListsSubSection(
            title = contentList.listTitle,
            items = viewModel.data.collectAsLazyPagingItems(),
            modifier = Modifier.fillMaxWidth(),
            languageTag = contentList.languageTag,
            contentClick = { onClick(contentList, it) },
            trailingContent = { content ->
                if (content is Content.Media) {
                    DemoItemDownloadButton(item = toDemoItem(contentList, content), title = content.title)
                }
            },
        )
    }
}

@Composable
private fun ListsHome(
    sections: List<ListsHomeSection>,
    onContentSelected: (ContentList) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = MaterialTheme.paddings.baseline,
            end = MaterialTheme.paddings.baseline,
            bottom = MaterialTheme.paddings.baseline
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.paddings.small)
    ) {
        items(sections) { section ->
            SectionHeader(
                title = section.title,
                icon = section.icon,
                modifier = Modifier.padding(start = MaterialTheme.paddings.baseline),
            )

            DemoListSectionView(
                modifier = Modifier.semantics {
                    collectionInfo = CollectionInfo(rowCount = section.entries.size, columnCount = 1)
                },
            ) {
                section.entries.forEachIndexed { index, entry ->
                    DemoListItemView(
                        title = entry.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                collectionItemInfo = CollectionItemInfo(
                                    rowIndex = index,
                                    rowSpan = 1,
                                    columnIndex = 1,
                                    columnSpan = 1,
                                )
                            },
                        languageTag = entry.contentList.languageTag,
                        onClick = { onContentSelected(entry.contentList) }
                    )

                    if (index < section.entries.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(
                top = MaterialTheme.paddings.baseline,
                bottom = MaterialTheme.paddings.mini,
            )
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.paddings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
@Preview(showBackground = true)
private fun ContentListPreview() {
    PillarboxTheme {
        ListsHome(sections = listsHomeSections(Bu.RTS)) {
        }
    }
}
