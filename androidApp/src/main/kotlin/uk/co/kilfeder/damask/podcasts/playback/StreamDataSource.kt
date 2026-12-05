package uk.co.kilfeder.damask.podcasts.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import kotlinx.coroutines.runBlocking
import uk.co.kilfeder.damask.podcasts.presentation.playback.AudioStream
import uk.co.kilfeder.damask.podcasts.presentation.playback.AudioStreams
import uk.co.kilfeder.damask.podcasts.presentation.playback.StreamRefused
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownServiceException

/**
 * Media3's way onto the network, through the app's own ([AudioStreams]): the same client and
 * rules as downloads, so redirects, the HTTPS upgrade (on every hop, not just the first), retries
 * and the user agent are decided once. Media3 reads on its loader threads, which may block.
 */
@OptIn(UnstableApi::class)
internal class StreamDataSource(private val streams: AudioStreams) : BaseDataSource(true) {
    private var stream: AudioStream? = null
    private var spec: DataSpec? = null
    private var remaining = C.LENGTH_UNSET.toLong()

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        transferInitializing(dataSpec)
        val length = dataSpec.length.takeIf { it != C.LENGTH_UNSET.toLong() }
        val opened = blocking(dataSpec, HttpDataSource.HttpDataSourceException.TYPE_OPEN) {
            streams.open(dataSpec.uri.toString(), dataSpec.position, length)
        }
        stream = opened
        remaining = length ?: opened.length ?: C.LENGTH_UNSET.toLong()
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val open = stream ?: return C.RESULT_END_OF_INPUT
        val count = if (remaining > 0) minOf(length.toLong(), remaining).toInt() else length
        val read = blocking(spec!!, HttpDataSource.HttpDataSourceException.TYPE_READ) {
            open.read(buffer, offset, count)
        }
        if (read < 0) return C.RESULT_END_OF_INPUT
        if (remaining > 0) remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = stream?.url?.let(Uri::parse) ?: spec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = stream?.headers.orEmpty()

    override fun close() {
        val open = stream ?: return
        stream = null
        open.close()
        transferEnded()
    }

    /** Runs [block] on this (loader) thread, as Media3's exceptions: an error status, or the network. */
    private fun <T> blocking(dataSpec: DataSpec, type: Int, block: suspend () -> T): T = try {
        runBlocking { block() }
    } catch (refused: StreamRefused) {
        val status = refused.status ?: throw HttpDataSource.HttpDataSourceException(
            IOException(refused.message, refused), dataSpec, PlaybackException.ERROR_CODE_IO_UNSPECIFIED, type,
        )
        throw HttpDataSource.InvalidResponseCodeException(
            status, refused.message, IOException(refused), emptyMap(), dataSpec, ByteArray(0),
        )
    } catch (interrupted: InterruptedException) {
        // Media3 interrupts a load it's cancelling.
        Thread.currentThread().interrupt()
        throw InterruptedIOException().apply { initCause(interrupted) }
    } catch (failure: IOException) {
        throw HttpDataSource.HttpDataSourceException(failure, dataSpec, errorCode(failure), type)
    }

    /** Android refusing plain HTTP (when HTTPS couldn't be had either) says so, as Media3 would. */
    private fun errorCode(failure: IOException): Int =
        if (generateSequence<Throwable>(failure) { it.cause }.any { it is UnknownServiceException }) {
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED
        } else {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        }

    class Factory(private val streams: AudioStreams) : DataSource.Factory {
        override fun createDataSource(): DataSource = StreamDataSource(streams)
    }
}
