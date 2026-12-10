/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.player

import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.FakeTimeline
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import ch.srgssr.pillarbox.player.test.utils.TestPillarboxRunHelper
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@RunWith(AndroidJUnit4::class)
class PlayerCallbackFlowTest {
    private lateinit var player: PillarboxExoPlayer

    @BeforeTest
    fun setUp() {
        player = PillarboxExoPlayer().apply {
            prepare()
            play()
        }
    }

    @AfterTest
    fun tearDown() {
        player.release()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `is current media item live as flow, no media item`() = runTest {
        player.isCurrentMediaItemLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, vod`() = runTest {
        player.setMediaItem(MediaItem.fromUri(VOD))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, live dvr`() = runTest {
        player.setMediaItem(MediaItem.fromUri(LIVE_DVR))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, remove media item`() = runTest {
        player.setMediaItem(MediaItem.fromUri(LIVE_DVR))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.clearMediaItems()

        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, transition vod to live dvr`() = runTest {
        player.setMediaItems(listOf(MediaItem.fromUri(VOD), MediaItem.fromUri(LIVE_DVR)))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.seekToNextMediaItem()

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, transition live dvr to vod`() = runTest {
        player.setMediaItems(listOf(MediaItem.fromUri(LIVE_DVR), MediaItem.fromUri(VOD)))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.seekToNextMediaItem()

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item live as flow, ended live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = true, isDynamic = false))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemLiveAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item dynamic as flow, no media item`() = runTest {
        player.isCurrentMediaItemDynamicAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item dynamic as flow, vod`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = false, isDynamic = false))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemDynamicAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item dynamic as flow, ongoing live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = true, isDynamic = true))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemDynamicAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item dynamic as flow, ended live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = true, isDynamic = false))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemDynamicAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item dynamic as flow, dynamic non live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = false, isDynamic = true))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemDynamicAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item ongoing live as flow, no media item`() = runTest {
        player.isCurrentMediaItemOngoingLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item ongoing live as flow, vod`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = false, isDynamic = false))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemOngoingLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item ongoing live as flow, ongoing live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = true, isDynamic = true))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemOngoingLiveAsFlow().test {
            assertTrue(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item ongoing live as flow, ended live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = true, isDynamic = false))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemOngoingLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `is current media item ongoing live as flow, dynamic non live`() = runTest {
        player.setMediaSource(createFakeMediaSource(isLive = false, isDynamic = true))

        TestPlayerRunHelper.runUntilTimelineChanged(player)

        player.isCurrentMediaItemOngoingLiveAsFlow().test {
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `get current default position as flow, no media item`() = runTest {
        player.getCurrentDefaultPositionAsFlow().test {
            assertEquals(C.TIME_UNSET, awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `get current default position as flow, vod`() = runTest {
        player.setMediaItem(MediaItem.fromUri(VOD))

        TestPillarboxRunHelper.runUntilEvents(player, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)

        player.getCurrentDefaultPositionAsFlow().test {
            assertEquals(0L, awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `get current default position as flow, live dvr`() = runTest {
        player.setMediaItem(MediaItem.fromUri(LIVE_DVR))

        TestPillarboxRunHelper.runUntilEvents(player, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)

        player.getCurrentDefaultPositionAsFlow().test {
            val duration = player.duration.milliseconds.inWholeHours
            val currentDefaultPositionInHours = awaitItem().milliseconds.inWholeHours

            assertTrue(currentDefaultPositionInHours in duration - 1..duration + 1)
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `get current default position as flow, remove media item`() = runTest {
        player.setMediaItem(MediaItem.fromUri(LIVE_DVR))

        TestPillarboxRunHelper.runUntilEvents(player, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)

        player.clearMediaItems()

        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_ENDED)

        player.getCurrentDefaultPositionAsFlow().test {
            assertEquals(C.TIME_UNSET, awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    fun `get volume as flow`() = runTest {
        player.setMediaItem(MediaItem.fromUri(VOD))

        player.getVolumeAsFlow().test {
            player.volume = 0.5f
            player.volume = 0f

            assertEquals(1f, awaitItem())
            assertEquals(0.5f, awaitItem())
            assertEquals(0f, awaitItem())
            ensureAllEventsConsumed()
        }
    }

    @Test
    @Ignore("Enable when we use AndroidX Media3 1.6.0")
    fun `is device muted as flow`() = runTest {
        player.setMediaItem(MediaItem.fromUri(VOD))

        player.isDeviceMutedAsFlow().test {
            player.setDeviceMuted(true, 0)
            player.setDeviceMuted(false, 0)

            assertFalse(awaitItem())
            assertTrue(awaitItem())
            assertFalse(awaitItem())
            ensureAllEventsConsumed()
        }
    }

    private fun createFakeMediaSource(isLive: Boolean, isDynamic: Boolean): FakeMediaSource {
        val window = FakeTimeline.TimelineWindowDefinition.Builder()
            .setLive(isLive)
            .setDynamic(isDynamic)
            .build()
        return FakeMediaSource(FakeTimeline(window))
    }

    private companion object {
        private const val VOD = "https://rts-vod-amd.akamaized.net/ww/14970442/4dcba1d3-8cc8-3667-a7d2-b3b92c4243d9/master.m3u8"

        private const val LIVE_DVR = "https://tagesschau.akamaized.net/hls/live/2020115/tagesschau/tagesschau_1/master.m3u8"
    }
}
