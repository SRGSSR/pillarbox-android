/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.demo.ui.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.IntentCompat
import ch.srgssr.pillarbox.analytics.SRGAnalytics
import ch.srgssr.pillarbox.demo.DemoPageView
import ch.srgssr.pillarbox.demo.shared.data.DemoItem
import ch.srgssr.pillarbox.demo.shared.data.Playlist
import ch.srgssr.pillarbox.demo.trackPagView
import ch.srgssr.pillarbox.demo.ui.player.state.FullscreenButtonState
import ch.srgssr.pillarbox.demo.ui.player.state.rememberFullscreenButtonState
import ch.srgssr.pillarbox.demo.ui.theme.PillarboxTheme
import ch.srgssr.pillarbox.player.PillarboxPlayer
import ch.srgssr.pillarbox.ui.state.PipManager
import ch.srgssr.pillarbox.ui.state.rememberPipManager

/**
 * Simple player activity that can handle picture in picture.
 *
 * This implementation doesn't support background playback, it doesn't stop when the `Activity` starts picture in picture.
 * To have pure background playback with good integration from other devices like Auto, Wear, etc... we need *MediaSessionService*
 *
 * For this demo, only the picture in picture button can enable picture in picture.
 * But feel free to call [enterPictureInPictureMode] whenever you decide, for example, when [onUserLeaveHint]
 */
class SimplePlayerActivity : ComponentActivity() {

    private val playerViewModel by viewModels<SimplePlayerViewModel>()
    private val layoutStyle by lazy { intent.getIntExtra(ARG_LAYOUT, LAYOUT_PLAYLIST) }
    private val displayChapters by lazy { intent.getBooleanExtra(ARG_DISPLAY_CHAPTERS, false) }

    private fun readIntent(intent: Intent) {
        val playlist = IntentCompat.getSerializableExtra(intent, ARG_PLAYLIST, Playlist::class.java)
        playlist?.let { playerViewModel.playUri(it.items) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()

        super.onCreate(savedInstanceState)

        readIntent(intent)

        setContent {
            PillarboxTheme {
                val pipManager = rememberPipManager(player = playerViewModel.player, autoEnterEnabled = true)
                val fullscreenButtonState = rememberFullscreenButtonState()

                Scaffold(containerColor = Color.Black) { innerPadding ->
                    // There are no system bars in Picture-in-Picture, but the insets are only updated after the first layout in the
                    // Picture-in-Picture window, which would shrink the video during the transition.
                    // In fullscreen, the system bars are drawn over the video. They are shown again when Picture-in-Picture is requested,
                    // so following the insets would shrink the video, and its source rect, during the transition.
                    val ignoreInsets = pipManager.isInPictureInPicture || fullscreenButtonState.isInFullscreen
                    val contentPadding = if (ignoreInsets) PaddingValues() else innerPadding

                    Box(modifier = Modifier.padding(contentPadding)) {
                        MainContent(playerViewModel.player, pipManager, fullscreenButtonState)
                    }
                }
            }
        }
    }

    @Composable
    private fun MainContent(player: PillarboxPlayer, pipManager: PipManager, fullscreenButtonState: FullscreenButtonState) {
        DemoPlayerView(
            player = player,
            pipManager = pipManager,
            displayPlaylist = layoutStyle == LAYOUT_PLAYLIST,
            displayChapters = displayChapters,
            fullscreenButtonState = fullscreenButtonState,
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        SRGAnalytics.trackPagView(DemoPageView("simple player", levels = listOf("app", "pillarbox")))
    }

    override fun onStart() {
        super.onStart()
        playerViewModel.resumePlayback()
    }

    override fun onStop() {
        super.onStop()
        playerViewModel.stopPlayback()
    }

    companion object {
        private const val ARG_PLAYLIST = "ARG_PLAYLIST"
        private const val ARG_LAYOUT = "ARG_LAYOUT"
        private const val ARG_DISPLAY_CHAPTERS = "ARG_DISPLAY_CHAPTERS"
        private const val LAYOUT_SIMPLE = 1
        private const val LAYOUT_PLAYLIST = 0

        /**
         * Start activity [SimplePlayerActivity] with [playlist]
         *
         * @param context The [Context] used to start the activity.
         * @param playlist The [Playlist] to play.
         * @param displayChapters Whether to display the chapters of the current media below the player.
         */
        fun startActivity(context: Context, playlist: Playlist, displayChapters: Boolean = false) {
            val layoutStyle: Int = if (playlist.items.isEmpty() || playlist.items.size > 1) LAYOUT_PLAYLIST else LAYOUT_SIMPLE
            val intent = Intent(context, SimplePlayerActivity::class.java)
            intent.putExtra(ARG_PLAYLIST, playlist)
            intent.putExtra(ARG_LAYOUT, layoutStyle)
            intent.putExtra(ARG_DISPLAY_CHAPTERS, displayChapters)
            context.startActivity(intent)
        }

        /**
         * Start activity [SimplePlayerActivity] with DemoItem.
         *
         * @param context The [Context] used to start the activity.
         * @param item The [DemoItem] to play.
         * @param displayChapters Whether to display the chapters of the current media below the player.
         */
        fun startActivity(context: Context, item: DemoItem, displayChapters: Boolean = false) {
            startActivity(context, Playlist("UniqueItem", listOf(item), "en-CH"), displayChapters)
        }
    }
}
