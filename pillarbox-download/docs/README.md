# Module pillarbox-download

Provides offline playback: download media with [PillarboxDownloadManager][ch.srgssr.pillarbox.download.PillarboxDownloadManager], and play
the downloaded content with Pillarbox.

It is based on Media3's [download support](https://developer.android.com/media/media3/exoplayer/downloading-media).

## Integration

To use this module, add the following dependency to your module's `build.gradle`/`build.gradle.kts` file:

```kotlin
implementation("ch.srgssr.pillarbox:pillarbox-download:<pillarbox_version>")
```

## Getting started

### Create the download service

Downloads run in a foreground service. Extend [PillarboxDownloadService][ch.srgssr.pillarbox.download.PillarboxDownloadService] and return
your application wide [PillarboxDownloadManager][ch.srgssr.pillarbox.download.PillarboxDownloadManager]:

```kotlin
class MyDownloadService : PillarboxDownloadService() {
    override val pillarboxDownloadManager: PillarboxDownloadManager by lazy {
        MyDownloads.getDownloadManager(this)
    }
}
```

Declare it in your `AndroidManifest.xml`:

```xml
<service
    android:name=".MyDownloadService"
    android:exported="false"
    android:foregroundServiceType="dataSync">
    <intent-filter>
        <action android:name="androidx.media3.exoplayer.downloadService.action.RESTART" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</service>
```

> [!TIP]
> On Android 13+, request the `POST_NOTIFICATIONS` permission to display the download progress notification.

The notification can be customized by overriding `notificationSmallIcon`, `createNotificationContentIntent()`, or
`getForegroundNotification()` to build your own, posted to the `PillarboxDownloadService.NOTIFICATION_CHANNEL_ID` channel. The channel name
is the `pillarbox_download_notification_channel_name` string resource, which you can override in your application.

### Create the download manager

Create a single [PillarboxDownloadManager][ch.srgssr.pillarbox.download.PillarboxDownloadManager] for your application, from the main
thread. Add the same [AssetLoader][ch.srgssr.pillarbox.player.asset.AssetLoader]s as your player: they are used to resolve the stream to
download.

```kotlin
val downloadManager = PillarboxDownloadManager.Builder(context, MyDownloadService::class.java)
    .addAssetLoader(SRGAssetLoader(context))
    // Optional customization
    .setDownloadDirectory(File(context.filesDir, "downloads"))
    .setMaxParallelDownloads(2)
    .setRequirements(Requirements(Requirements.NETWORK_UNMETERED))
    .setTrackSelectionParameters(
        DownloadHelper.DEFAULT_TRACK_SELECTOR_PARAMETERS.buildUpon()
            .setMaxVideoSize(1280, 720)
            .build()
    )
    // SRG SSR streams may require an Akamai token
    .setDataSourceFactory(AkamaiTokenDataSource.Factory())
    .build()
```

### Play downloaded media offline

Set the download manager as the player's `DownloadedMediaProvider`. Downloaded media are then played from the download cache, whether the
device is online or not. Other media are streamed as usual.

```kotlin
val player = PillarboxExoPlayer(context) {
    downloadedMediaProvider(downloadManager)
}
player.setMediaItem(SRGMediaItem("urn:rts:video:12345"))
```

A media item is matched with its download by its media id, or by its URI if it has no media id.

The analytics of the downloaded media are tracked during offline playback. When a media is downloaded, the `AssetLoader` that loads it
encodes its trackers data with `AssetLoader.encodeOfflineTrackersData()`, and the result is stored with the download. When the downloaded
media is played, the player's `AssetLoader` able to load the `MediaItem` decodes it with `AssetLoader.decodeOfflineTrackersData()`. The
`SRGAssetLoader` stores the ComScore and CommandersAct data this way. Custom `AssetLoader`s can override both methods to track the playback
of downloaded media too.

The chapters, credits and blocked time ranges of the media (its `PillarboxMetadata`) are also stored with the download, so that during
offline playback the blocked segments are skipped, and the chapters and credits are available, as when streaming. Only the title,
description and artwork URI of each chapter are stored, and the artwork itself is not downloaded. Downloads made with an earlier version of
Pillarbox have no stored metadata.

### Manage the downloads

```kotlin
coroutineScope.launch {
    downloadManager.download(mediaItem) // Throws DownloadNotSupportedException for DRM protected content and live streams
}

// Optionally, select the tracks of this download only, and store your own data with it
coroutineScope.launch {
    downloadManager.download(
        mediaItem = mediaItem,
        trackSelectionParameters = DownloadHelper.DEFAULT_TRACK_SELECTOR_PARAMETERS.buildUpon()
            .setPreferredAudioLanguage("fr")
            .build(),
        customData = artworkUrl.encodeToByteArray(),
    )
}

downloadManager.pause(id)
downloadManager.resume(id)
coroutineScope.launch { downloadManager.restart(id) }
downloadManager.remove(id) // Cancels the download if in progress, and deletes the downloaded data

downloadManager.downloads.collect { downloads ->
    // The downloads are sorted by start time, newest first, so pausing, resuming or completing a download doesn't change its position
    // Each Media3 Download provides its state, progress and size; Pillarbox adds its title, custom data and whether it is paused
    downloads.forEach { download ->
        println("${download.title}: ${download.state}, ${download.percentDownloaded}%, paused=${download.isPaused}")
        val artworkUrl = download.customData?.decodeToString()
    }
}
```

The downloads and their state are persisted, and survive application restarts. The title of the media and the custom data passed to `download()` are stored with a download.

## Limitations

- DRM protected content and live streams can't be downloaded.
- The `MediaMetadata` of the media (artwork, description, ...) is not stored: during offline playback, only the `MediaMetadata` of the played
  `MediaItem` is available. The chapters, credits and blocked time ranges are stored, but they are not updated after the download.
- The trackers data added with `SRGAssetLoaderConfig.trackerData()` is not stored with the download, so these trackers are not started during
  offline playback.
