package io.github.inwins.filebrowser.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import io.github.inwins.filebrowser.util.LrcParser
import io.github.inwins.filebrowser.util.Lyrics
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioPlayer(
    context: Context,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val streamCache: SimpleCache? = runCatching {
        SimpleCache(
            File(appContext.cacheDir, "audio_stream_cache"),
            LeastRecentlyUsedCacheEvictor(256L * 1024 * 1024),
            StandaloneDatabaseProvider(appContext),
        )
    }.getOrNull()
    private val cacheDataSourceFactory: CacheDataSource.Factory? = streamCache?.let { cache ->
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(appContext))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
    private val routingDataSourceFactory = RoutingDataSourceFactory(appContext, cacheDataSourceFactory)

    val exo: ExoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(routingDataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    var queue by mutableStateOf<List<FileItem>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(-1)
        private set
    var current by mutableStateOf<FileItem?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var title by mutableStateOf("")
        private set
    var artist by mutableStateOf("")
        private set
    var album by mutableStateOf("")
        private set
    var artwork by mutableStateOf<Bitmap?>(null)
        private set
    var lyrics by mutableStateOf<Lyrics?>(null)
        private set
    var lyricsLoading by mutableStateOf(false)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var metadataJob: Job? = null
    private var lyricsJob: Job? = null
    private var ticker: Job? = null

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exo.duration.coerceAtLeast(0)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = exo.currentMediaItemIndex
                current = queue.getOrNull(currentIndex)
                current?.let {
                    loadMetadata(it)
                    loadLyrics(it)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onError(error.message ?: "Playback failed")
            }
        })
        ticker = scope.launch {
            while (isActive) {
                val active = exo.playbackState == Player.STATE_READY &&
                    (isPlaying || isBuffering)
                if (active && exo.mediaItemCount > 0) {
                    positionMs = exo.currentPosition.coerceAtLeast(0)
                    val duration = exo.duration
                    if (duration > 0) durationMs = duration
                }
                delay(if (active) 400 else 1000)
            }
        }
    }

    fun play(items: List<FileItem>, startIndex: Int) {
        val playable = items.filter {
            it.isAudio && (it.streamUrl != null || it.path.isNotBlank() || it.contentUri != null)
        }
        if (playable.isEmpty()) {
            onError("No playable audio")
            return
        }
        val item = items.getOrNull(startIndex)
        val index = if (item != null) {
            playable.indexOfFirst { it.sameItem(item) }.coerceAtLeast(0)
        } else {
            0
        }
        queue = playable
        current = playable[index]
        currentIndex = index
        val mediaItems = playable.map { entry ->
            val uri = entry.streamUrl?.let(Uri::parse)
                ?: if (entry.path.isNotBlank()) Uri.fromFile(File(entry.path))
                else Uri.parse(entry.contentUri ?: "")
            val builder = MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(entry.name.substringBeforeLast('.'))
                        .build()
                )
            entry.streamCacheKey?.let { builder.setCustomCacheKey(it) }
            builder.build()
        }
        exo.setMediaItems(mediaItems, index, 0L)
        exo.prepare()
        exo.playWhenReady = true
        loadMetadata(playable[index])
        loadLyrics(playable[index])
    }

    fun toggle() {
        if (!exo.isPlaying) {
            if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
            exo.play()
        } else {
            exo.pause()
        }
    }

    fun next() {
        if (exo.hasNextMediaItem()) exo.seekToNextMediaItem()
    }

    fun previous() {
        if (exo.hasPreviousMediaItem()) exo.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        exo.shuffleModeEnabled = shuffleEnabled
    }

    fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        exo.repeatMode = repeatMode
    }

    fun seekTo(position: Long) {
        exo.seekTo(position.coerceAtLeast(0))
        positionMs = position
    }

    fun playAt(index: Int) {
        if (index in queue.indices) {
            exo.seekTo(index, 0L)
            exo.playWhenReady = true
        }
    }

    fun stop() {
        exo.stop()
        exo.clearMediaItems()
        queue = emptyList()
        current = null
        currentIndex = -1
        isPlaying = false
        isBuffering = false
        positionMs = 0
        durationMs = 0
        title = ""
        artist = ""
        album = ""
        artwork = null
        lyrics = null
        lyricsLoading = false
        metadataJob?.cancel()
        lyricsJob?.cancel()
    }

    private fun loadLyrics(item: FileItem) {
        lyricsJob?.cancel()
        lyrics = null
        lyricsLoading = true
        val explicit = item.lyricsPath?.let { File(it) }?.takeIf { it.isFile }
        val audioFile = if (item.path.isNotBlank()) File(item.path) else null
        if (explicit == null && audioFile == null) {
            lyricsLoading = false
            return
        }
        lyricsJob = scope.launch(Dispatchers.IO) {
            val file = explicit ?: audioFile?.let { findLyricsFile(it) }
            val parsed = file?.let { runCatching { LrcParser.parse(readLyricsText(it)) }.getOrNull() }
            if (isActive) {
                lyrics = parsed
                lyricsLoading = false
            }
        }
    }

    fun attachLyrics(cacheKey: String, lyricsPath: String) {
        val index = queue.indexOfFirst { it.streamCacheKey == cacheKey }
        if (index < 0) return
        val updated = queue[index].copy(lyricsPath = lyricsPath)
        queue = queue.toMutableList().also { it[index] = updated }
        if (current?.streamCacheKey == cacheKey) loadLyrics(updated)
    }

    private fun findLyricsFile(audio: File): File? {
        val directory = audio.parentFile ?: return null
        val base = audio.nameWithoutExtension
        return directory.listFiles()?.firstOrNull { candidate ->
            !candidate.isDirectory &&
                candidate.extension.equals("lrc", ignoreCase = true) &&
                candidate.nameWithoutExtension.equals(base, ignoreCase = true)
        }
    }

    private fun readLyricsText(file: File): String {
        val bytes = file.readBytes()
        val utf8 = String(bytes, StandardCharsets.UTF_8)
        val invalid = utf8.count { it == '\uFFFD' }.toDouble() / utf8.length.coerceAtLeast(1)
        return if (invalid > 0.01) String(bytes, Charset.forName("GBK")) else utf8
    }

    private fun loadMetadata(item: FileItem) {
        metadataJob?.cancel()
        title = item.name.substringBeforeLast('.')
        artist = ""
        album = ""
        artwork = null
        if (item.streamUrl.isNullOrBlank() && item.path.isBlank()) return
        metadataJob = scope.launch(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                if (!item.streamUrl.isNullOrBlank()) {
                    retriever.setDataSource(item.streamUrl, emptyMap())
                } else {
                    retriever.setDataSource(item.path)
                }
                val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                val metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                val picture = retriever.embeddedPicture
                val bitmap = picture?.let {
                    BitmapFactory.decodeByteArray(it, 0, it.size)
                }
                if (!isActive) return@launch
                if (metaTitle?.isNotBlank() == true) title = metaTitle
                artist = metaArtist.orEmpty()
                album = metaAlbum.orEmpty()
                artwork = bitmap
            } catch (_: Exception) {
            } finally {
                retriever.release()
            }
        }
    }
}

private class RoutingDataSourceFactory(
    context: Context,
    private val cacheFactory: CacheDataSource.Factory?,
) : DataSource.Factory {
    private val upstreamFactory = DefaultDataSource.Factory(context)

    override fun createDataSource(): DataSource = RoutingDataSource(cacheFactory, upstreamFactory)
}

private class RoutingDataSource(
    private val cacheFactory: CacheDataSource.Factory?,
    private val upstreamFactory: DataSource.Factory,
) : DataSource {
    private val listeners = mutableListOf<TransferListener>()
    private var delegate: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        runCatching { delegate?.close() }
        val scheme = dataSpec.uri.scheme?.lowercase()
        val cache = cacheFactory
        val source = if ((scheme == "http" || scheme == "https") && cache != null) {
            cache.createDataSource()
        } else {
            upstreamFactory.createDataSource()
        }
        listeners.forEach(source::addTransferListener)
        delegate = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        delegate?.read(buffer, offset, length) ?: -1

    override fun getUri(): Uri? = delegate?.uri

    override fun close() {
        val current = delegate
        delegate = null
        current?.close()
    }

    override fun getResponseHeaders(): Map<String, List<String>> =
        delegate?.responseHeaders ?: emptyMap()
}
