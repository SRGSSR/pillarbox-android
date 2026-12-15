/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import ch.srg.dataProvider.integrationlayer.data.ImageUrl
import ch.srg.dataProvider.integrationlayer.data.remote.Channel
import ch.srg.dataProvider.integrationlayer.data.remote.Media
import ch.srg.dataProvider.integrationlayer.data.remote.MediaType
import ch.srg.dataProvider.integrationlayer.data.remote.Show
import ch.srg.dataProvider.integrationlayer.data.remote.Topic
import ch.srg.dataProvider.integrationlayer.data.remote.Transmission
import ch.srg.dataProvider.integrationlayer.data.remote.Type
import ch.srg.dataProvider.integrationlayer.data.remote.Vendor
import ch.srgssr.pillarbox.demo.shared.R
import ch.srgssr.pillarbox.demo.shared.ui.integrationLayer.data.Content
import ch.srgssr.pillarbox.demo.shared.ui.rememberIsTouchExplorationEnabled
import ch.srgssr.pillarbox.demo.ui.theme.PillarboxTheme
import ch.srgssr.pillarbox.demo.ui.theme.paddings
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import kotlin.time.Duration.Companion.seconds

/**
 * Content view.
 *
 * @param content The content to display.
 * @param modifier The [Modifier] to apply to the component.
 * @param languageTag The IETF BCP47 language tag of the content.
 * @param onClick The action to perform when clicking the component.
 */
@Composable
fun ContentView(
    content: Content,
    modifier: Modifier = Modifier,
    languageTag: String? = null,
    onClick: () -> Unit
) {
    when (content) {
        is Content.Topic -> DemoListItemView(
            title = content.title,
            modifier = modifier.fillMaxWidth(),
            languageTag = languageTag,
            onClick = onClick
        )

        is Content.Show -> DemoListItemView(
            title = content.title,
            modifier = modifier.fillMaxWidth(),
            languageTag = languageTag,
            onClick = onClick
        )

        is Content.Media -> MediaView(
            content = content,
            modifier = modifier.fillMaxWidth(),
            languageTag = languageTag,
            onClick = onClick
        )

        is Content.Channel -> DemoListItemView(
            title = content.title,
            modifier = modifier.fillMaxWidth(),
            subtitle = content.description,
            languageTag = languageTag,
            onClick = onClick
        )
    }
}

@Composable
private fun MediaView(
    content: Content.Media,
    modifier: Modifier = Modifier,
    languageTag: String? = null,
    onClick: () -> Unit
) {
    val isTouchExplorationEnabled = rememberIsTouchExplorationEnabled()
    val mediaTypeIcon = when (content.mediaType) {
        MediaType.AUDIO -> if (isTouchExplorationEnabled) stringResource(R.string.audio_content) else "🎧"
        MediaType.VIDEO -> if (isTouchExplorationEnabled) stringResource(R.string.video_content) else "🎬"
    }
    val date = formatMediaDate(content.publicationDate)
    val duration = stringResource(R.string.duration, content.duration)
    val subtitle = listOfNotNull(mediaTypeIcon, content.showTitle, date, duration).joinToString(separator = " | ")
    val localeList = languageTag?.let { LocaleList(Locale(it)) }

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(
                horizontal = MaterialTheme.paddings.baseline,
                vertical = MaterialTheme.paddings.small,
            ),
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(localeList = localeList)) {
                    append(content.title)
                }
            },
            color = if (content.isAvailable) Color.Unspecified else MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(localeList = localeList)) {
                    append(subtitle)
                }
            },
            modifier = Modifier.padding(top = MaterialTheme.paddings.micro),
            color = MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * Formats [date] like the iOS demo: "Today", "Yesterday", "Tomorrow" or a long date, in the Swiss time zone.
 */
@Composable
private fun formatMediaDate(date: Date): String {
    val timeZone = TimeZone.getTimeZone("Europe/Zurich")
    val mediaDay = Calendar.getInstance(timeZone).apply { time = date }
    val today = Calendar.getInstance(timeZone)
    val dayOffset = if (mediaDay.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
        mediaDay.get(Calendar.DAY_OF_YEAR) - today.get(Calendar.DAY_OF_YEAR)
    } else {
        null
    }

    return when (dayOffset) {
        0 -> stringResource(R.string.today)
        -1 -> stringResource(R.string.yesterday)
        1 -> stringResource(R.string.tomorrow)
        else -> DateFormat.getDateInstance(DateFormat.LONG).apply { this.timeZone = timeZone }.format(date)
    }
}

@Composable
@Preview(showBackground = true)
private fun ShowPreview() {
    val show = Show(
        id = "id",
        vendor = Vendor.RTR,
        urn = "urn:show:id",
        title = "Show Title",
        description = "Show description",
        transmission = Transmission.TV,
        imageUrl = ImageUrl("https://show.image.png")
    )

    PillarboxTheme {
        ContentView(
            content = Content.Show(show),
            onClick = {}
        )
    }
}

@Composable
@Preview(showBackground = true)
private fun TopicPreview() {
    val topic = Topic(
        id = "id",
        vendor = Vendor.RTR,
        urn = "urn:show:id",
        title = "Topic title",
        transmission = Transmission.TV,
        imageUrl = ImageUrl("https://topic.image.png")
    )

    PillarboxTheme {
        ContentView(
            content = Content.Topic(topic),
            onClick = {}
        )
    }
}

@Composable
@Preview(showBackground = true)
private fun MediaPreview() {
    val media = Media(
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
        imageUrl = ImageUrl("https://media.image.png")
    )

    PillarboxTheme {
        ContentView(
            content = Content.Media(media),
            onClick = {}
        )
    }
}

@Composable
@Preview(showBackground = true)
private fun ChannelPreview() {
    val channel = Channel(
        id = "id",
        vendor = Vendor.RTR,
        urn = "urn:media:id",
        title = "Channel title",
        description = "Channel description",
        imageUrl = ImageUrl("https://channel.image.png"),
        transmission = Transmission.RADIO
    )

    PillarboxTheme {
        ContentView(
            content = Content.Channel(channel),
            onClick = {}
        )
    }
}
