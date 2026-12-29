/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import ch.srg.dataProvider.integrationlayer.data.ImageUrl
import ch.srg.dataProvider.integrationlayer.data.remote.Media
import ch.srg.dataProvider.integrationlayer.data.remote.MediaType
import ch.srg.dataProvider.integrationlayer.data.remote.Show
import ch.srg.dataProvider.integrationlayer.data.remote.Topic
import ch.srg.dataProvider.integrationlayer.data.remote.Transmission
import ch.srg.dataProvider.integrationlayer.data.remote.Type
import ch.srg.dataProvider.integrationlayer.data.remote.Vendor
import ch.srgssr.pillarbox.demo.R
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.data.Content
import ch.srgssr.pillarbox.demo.ui.components.ContentView
import ch.srgssr.pillarbox.demo.ui.components.DemoListHeaderView
import ch.srgssr.pillarbox.demo.ui.theme.PillarboxTheme
import ch.srgssr.pillarbox.demo.ui.theme.paddings
import kotlinx.coroutines.flow.flowOf
import java.text.Normalizer
import java.util.Date
import kotlin.time.Duration.Companion.seconds

/**
 * Display a paged list of [Content], like the iOS demo: show lists are grouped by first letter, and the list can be pulled to refresh.
 *
 * @param title The title of the list.
 * @param items The list of items to display.
 * @param modifier The [Modifier] to apply to the root of the list.
 * @param languageTag The IETF BCP47 language tag of the title.
 * @param contentClick The action to perform when clicking on an item.
 * @param trailingContent The content displayed at the end of an item, for example a download button.
 *
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsSubSection(
    title: String,
    items: LazyPagingItems<Content>,
    modifier: Modifier = Modifier,
    languageTag: String? = null,
    contentClick: (Content) -> Unit,
    trailingContent: @Composable (Content) -> Unit = {},
) {
    val loadState = items.loadState.refresh

    if (loadState is LoadState.Error) {
        ErrorView(
            error = loadState.error,
            modifier = modifier,
            onRetry = items::retry,
        )
        return
    }

    if (loadState is LoadState.Loading && items.itemCount == 0) {
        LoadingView(modifier = modifier)
        return
    }

    PullToRefreshBox(
        isRefreshing = loadState is LoadState.Loading,
        onRefresh = items::refresh,
        modifier = modifier,
    ) {
        if (items.itemCount == 0) {
            EmptyView(modifier = Modifier.fillMaxSize())
        } else {
            ContentItems(
                title = title,
                items = items,
                languageTag = languageTag,
                contentClick = contentClick,
                trailingContent = trailingContent,
            )
        }
    }
}

@Composable
private fun ContentItems(
    title: String,
    items: LazyPagingItems<Content>,
    languageTag: String?,
    contentClick: (Content) -> Unit,
    trailingContent: @Composable (Content) -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                collectionInfo = CollectionInfo(rowCount = items.itemCount, columnCount = 1)
            },
        contentPadding = PaddingValues(
            start = MaterialTheme.paddings.baseline,
            end = MaterialTheme.paddings.baseline,
            bottom = MaterialTheme.paddings.baseline
        ),
    ) {
        item(contentType = "title") {
            DemoListHeaderView(
                title = title,
                modifier = Modifier.padding(start = MaterialTheme.paddings.baseline),
                languageTag = languageTag,
            )
        }

        items(
            count = items.itemCount,
            key = items.itemKey(),
            contentType = { "item" },
        ) { index ->
            items[index]?.let { item ->
                val letter = item.sectionLetter()
                val isFirstInGroup = index == 0 || items.peek(index - 1)?.sectionLetter() != letter
                val isLastInGroup = index == items.itemCount - 1 || items.peek(index + 1)?.sectionLetter() != letter
                val shape = groupShape(isFirstInGroup = isFirstInGroup, isLastInGroup = isLastInGroup)

                if (letter != null && isFirstInGroup) {
                    DemoListHeaderView(
                        title = letter,
                        modifier = Modifier
                            .padding(start = MaterialTheme.paddings.baseline)
                            .semantics { heading() },
                    )
                }

                Row(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = shape
                        )
                        .clip(shape)
                        .semantics {
                            collectionItemInfo = CollectionItemInfo(
                                rowIndex = index,
                                rowSpan = 1,
                                columnIndex = 1,
                                columnSpan = 1,
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ContentView(
                        content = item,
                        modifier = Modifier.weight(1f),
                        languageTag = languageTag,
                        onClick = { contentClick(item) }
                    )

                    trailingContent(item)
                }

                if (!isLastInGroup) {
                    HorizontalDivider()
                }
            }
        }

        if (items.loadState.append is LoadState.Loading) {
            item(contentType = "LoadingView") {
                LoadingView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = MaterialTheme.paddings.baseline)
                )
            }
        }
    }
}

@Composable
private fun groupShape(isFirstInGroup: Boolean, isLastInGroup: Boolean): Shape {
    val radius = MaterialTheme.paddings.baseline

    return when {
        isFirstInGroup && isLastInGroup -> MaterialTheme.shapes.medium
        isFirstInGroup -> RoundedCornerShape(topStart = radius, topEnd = radius)
        isLastInGroup -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
        else -> RectangleShape
    }
}

/**
 * The letter under which a show is listed: its first letter without accents, or "#" if it does not start with a letter from A to Z. `null`
 * for any other content, which is not grouped.
 */
private fun Content.sectionLetter(): String? {
    if (this !is Content.Show) return null

    val firstLetter = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(DiacriticsRegex, "")
        .uppercase()
        .firstOrNull()

    return if (firstLetter != null && firstLetter in 'A'..'Z') firstLetter.toString() else "#"
}

private val DiacriticsRegex = "\\p{Mn}+".toRegex()

@Composable
private fun LoadingView(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun EmptyView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.no_items),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorView(
    error: Throwable,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(MaterialTheme.paddings.baseline),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = error.localizedMessage ?: error.message ?: "Error",
            modifier = Modifier.padding(top = MaterialTheme.paddings.small),
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.padding(top = MaterialTheme.paddings.small),
        ) {
            Text(text = stringResource(R.string.retry))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoadingViewPreview() {
    val items = PagingData.empty<Content>(
        sourceLoadStates = LoadStates(
            refresh = LoadState.Loading,
            prepend = LoadState.Loading,
            append = LoadState.Loading
        )
    )

    PillarboxTheme {
        ListsSubSection(
            title = "Title loading",
            items = flowOf(items).collectAsLazyPagingItems(),
            contentClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyViewPreview() {
    val items = PagingData.empty<Content>(
        sourceLoadStates = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = true),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.NotLoading(endOfPaginationReached = true)
        )
    )

    PillarboxTheme {
        ListsSubSection(
            title = "Title empty",
            items = flowOf(items).collectAsLazyPagingItems(),
            contentClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ListsSubSectionPreview() {
    val items = PagingData.from(
        listOf(
            Content.Media(
                Media(
                    id = "id",
                    vendor = Vendor.RTR,
                    urn = "urn:media:id",
                    title = "Media title",
                    description = "Media description",
                    date = Date(),
                    duration = 30.seconds.inWholeMilliseconds,
                    mediaType = MediaType.VIDEO,
                    playableAbroad = true,
                    type = Type.CLIP,
                    imageUrl = ImageUrl("https://image2.png")
                )
            ),
            Content.Show(
                Show(
                    id = "id",
                    vendor = Vendor.RTR,
                    urn = "urn:show:id",
                    title = "Show Title",
                    description = "Show description",
                    transmission = Transmission.TV,
                    imageUrl = ImageUrl("https://image1.png")
                )
            ),
            Content.Topic(
                Topic(
                    id = "id",
                    vendor = Vendor.RTR,
                    urn = "urn:show:id",
                    title = "Topic title",
                    transmission = Transmission.TV,
                    imageUrl = ImageUrl("https://imag2.png")
                )
            )
        ),
        sourceLoadStates = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = true),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.NotLoading(endOfPaginationReached = true)
        )
    )

    PillarboxTheme {
        ListsSubSection(
            title = "Title content",
            items = flowOf(items).collectAsLazyPagingItems(),
            contentClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ErrorViewPreview() {
    val error = LoadState.Error(IllegalStateException("Unable to load content"))
    val items = PagingData.empty<Content>(
        sourceLoadStates = LoadStates(
            refresh = error,
            prepend = error,
            append = error
        )
    )

    PillarboxTheme {
        ListsSubSection(
            title = "Title error",
            items = flowOf(items).collectAsLazyPagingItems(),
            contentClick = {}
        )
    }
}
