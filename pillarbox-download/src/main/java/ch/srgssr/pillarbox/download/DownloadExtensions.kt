/*
 * Copyright (c) SRG SSR. All rights reserved.
 * License information is available from the LICENSE file.
 */
package ch.srgssr.pillarbox.download

import androidx.media3.exoplayer.offline.Download
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * The title of the downloaded media, as stored by [PillarboxDownloadManager.download], or `null` if unknown.
 */
val Download.title: String?
    get() = DownloadData.decode(request.data)?.title

/**
 * The application specific data passed to [PillarboxDownloadManager.download], or `null` if none.
 */
val Download.customData: ByteArray?
    get() = DownloadData.decode(request.data)?.customData

/**
 * Whether the download has been paused with [PillarboxDownloadManager.pause].
 */
val Download.isPaused: Boolean
    get() = state == Download.STATE_STOPPED && stopReason == PillarboxDownloadManager.STOP_REASON_PAUSED

/**
 * The data stored by [PillarboxDownloadManager] in [DownloadRequest.data][androidx.media3.exoplayer.offline.DownloadRequest.data]. It starts
 * with a version, so that its format can evolve.
 *
 * @property title The title of the media.
 * @property customData The application specific data.
 * @property trackersData The trackers data encoded by
 * [AssetLoader.encodeOfflineTrackersData][ch.srgssr.pillarbox.player.asset.AssetLoader.encodeOfflineTrackersData].
 * @property metadata The [PillarboxMetadata][ch.srgssr.pillarbox.player.asset.PillarboxMetadata] encoded by [OfflinePillarboxMetadata.encode].
 */
internal class DownloadData(
    val title: String?,
    val customData: ByteArray?,
    val trackersData: ByteArray? = null,
    val metadata: ByteArray? = null,
) {
    fun encode(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeByte(VERSION)
            output.writeBoolean(title != null)
            title?.let(output::writeUTF)
            output.writeByteArray(customData)
            output.writeByteArray(trackersData)
            output.writeByteArray(metadata)
        }
        return bytes.toByteArray()
    }

    companion object {
        private const val VERSION_1 = 1
        private const val VERSION_2 = 2
        private const val VERSION = 3
        private const val NO_DATA = -1

        /**
         * Decodes the data encoded with [encode], or returns `null` if it is empty or invalid.
         */
        fun decode(data: ByteArray): DownloadData? {
            if (data.isEmpty()) return null
            return try {
                DataInputStream(ByteArrayInputStream(data)).use(::read)
            } catch (_: IOException) {
                null
            }
        }

        private fun read(input: DataInputStream): DownloadData? {
            val version = input.readByte().toInt()
            if (version !in VERSION_1..VERSION) return null
            val title = if (input.readBoolean()) input.readUTF() else null
            val customData = input.readByteArray()
            // Version 1 didn't store trackers data.
            val trackersData = if (version < VERSION_2) null else input.readByteArray()
            // Versions 1 and 2 didn't store metadata.
            val metadata = if (version < VERSION) null else input.readByteArray()
            return DownloadData(title, customData, trackersData, metadata)
        }

        private fun DataOutputStream.writeByteArray(bytes: ByteArray?) {
            writeInt(bytes?.size ?: NO_DATA)
            bytes?.let(::write)
        }

        private fun DataInputStream.readByteArray(): ByteArray? {
            val size = readInt()
            return if (size < 0) null else ByteArray(size).also(::readFully)
        }
    }
}
