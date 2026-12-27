package com.echo.ktv.playback

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.echo.ktv.api.KugouApi
import com.echo.ktv.api.MvItem
import com.echo.ktv.api.MvStreamResult
import com.echo.ktv.api.SongItem
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

sealed class PlayableItem {
    data class Mv(val mvItem: MvItem, val videoStreamUrl: String, val fallbackSongHash: String = "", val original: SongItem? = null) : PlayableItem()
    data class Song(val songItem: SongItem) : PlayableItem()

    val title: String
        get() = when (this) {
            is Mv -> mvItem.title
            is Song -> songItem.title
        }

    val artist: String
        get() = when (this) {
            is Mv -> mvItem.artist
            is Song -> songItem.artist
        }
}

internal interface SourceResolver {
    fun video(album: String, hash: String, title: String, callback: (Result<MvStreamResult>) -> Unit)
    fun audio(song: SongItem, callback: (Result<String>) -> Unit)
}

internal object Catalog : SourceResolver {
    override fun video(album: String, hash: String, title: String, callback: (Result<MvStreamResult>) -> Unit) =
        KugouApi.resolveOfficialMv(album,hash,title,callback)
    override fun audio(song: SongItem, callback: (Result<String>) -> Unit) =
        KugouApi.getSongAudioUrl(song,callback)
}

internal fun PlayableItem.asSong(): SongItem = when (this) {
    is PlayableItem.Song -> songItem
    is PlayableItem.Mv -> original ?: SongItem(title,artist,mvItem.mvHash,"mv",mvItem.duration,mvItem.mvHash)
}

internal fun SongItem.sameRecording(other: SongItem): Boolean =
    (hash.isNotBlank() && hash.equals(other.hash,true)) ||
    (title.trim().equals(other.title.trim(),true) && artist.trim().equals(other.artist.trim(),true))

internal fun cacheKey(song: SongItem, video: Boolean): String {
    val identity = listOf(song.hash,song.title,song.artist,if (video) song.mvHash else "audio").joinToString("|")
    return java.util.UUID.nameUUIDFromBytes(identity.toByteArray()).toString()
}

internal fun cachedMedia(filesDir: File, song: SongItem): File? {
    val dir = File(filesDir,"ktv_cache")
    val names = mutableListOf<String>()
    song.cachedFile?.let { names.add(it) }
    if (!song.audioOnly) names.add(cacheKey(song,true)+".mp4")
    names.add(cacheKey(song,false)+".mp3")
    // Earlier releases wrote the resolved MV hash or the original audio hash.
    if (!song.audioOnly) {
        if (song.mvHash.isNotBlank()) names.add(song.mvHash.lowercase()+".mp4")
        if (song.hash.isNotBlank()) names.add(song.hash.lowercase()+".mp4")
    }
    if (song.hash.isNotBlank()) names.add(song.hash.lowercase()+".mp3")
    return names.asSequence().filter { it == File(it).name && (!song.audioOnly || it.endsWith(".mp3")) }
        .map { File(dir,it) }.firstOrNull { it.isFile && it.length() > 0 && it.canRead() }
}

object KtvPlayerManager {
    internal var resolver: SourceResolver = Catalog
    @Volatile private var player: ExoPlayer? = null
    private var appContext: Context? = null
    private var sharedPreferences: SharedPreferences? = null
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // Active playback URLs for seamless 原唱 / 伴奏 switching
    private var activeOriginalUrl: String = ""
    private var activeAccFileUrl: String = ""
    private var activeHash: String = ""

    // Playlist Queue
    private val _playlist = MutableStateFlow<List<PlayableItem>>(emptyList())
    val playlist: StateFlow<List<PlayableItem>> = _playlist

    // Current Playing Item
    private val _currentPlaying = MutableStateFlow<PlayableItem?>(null)
    val currentPlaying: StateFlow<PlayableItem?> = _currentPlaying

    // Vocal elimination state
    private val _isVocalEliminated = MutableStateFlow(false)
    val isVocalEliminated: StateFlow<Boolean> = _isVocalEliminated

    // Music playback volume (0.0 to 1.0)
    private val _musicVolume = MutableStateFlow(1.0f)
    val musicVolume: StateFlow<Float> = _musicVolume

    // DSP Tunable Audio Settings Flow
    private val _dspSettings = MutableStateFlow(DspSettings.DEFAULT)
    val dspSettings: StateFlow<DspSettings> = _dspSettings

    // Playback state
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    // History, Favorites and Local Cached songs
    private val _history = MutableStateFlow<List<SongItem>>(emptyList())
    val history: StateFlow<List<SongItem>> = _history

    private val _favorites = MutableStateFlow<List<SongItem>>(emptyList())
    val favorites: StateFlow<List<SongItem>> = _favorites

    private val _localSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val localSongs: StateFlow<List<SongItem>> = _localSongs

    private val scope = CoroutineScope(Dispatchers.Main)


    fun initialize(context: Context) {
        if (player != null) return

        appContext = context.applicationContext
        sharedPreferences = context.getSharedPreferences("ktv_prefs", Context.MODE_PRIVATE)
        loadHistoryAndFavorites()

        val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi")
            .setAllowCrossProtocolRedirects(true)

        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context.applicationContext, httpDataSourceFactory)
        val extractorsFactory = androidx.media3.extractor.DefaultExtractorsFactory().apply {
            setConstantBitrateSeekingEnabled(true)
        }
        val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context.applicationContext, extractorsFactory)
            .setDataSourceFactory(dataSourceFactory)

        player = ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_OFF }
    }

    fun getPlayer(): ExoPlayer? = player

    // All transitions run on the main thread. Invalidate a source before stopping
    // the player: stop/clear can themselves emit state changes.
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var sourceId = 0L
    private var dspId = 0L
    private var listener: Player.Listener? = null
    private var timeout: Runnable? = null
    private var selection: SongItem? = null
    private var playRequested = true
    private var recorded = false
    private var cacheJob: kotlinx.coroutines.Job? = null
    private var cacheCall: okhttp3.Call? = null
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private fun toast(message: String) {
        appContext?.let { Toast.makeText(it, message, Toast.LENGTH_SHORT).show() }
    }
    private fun cancelTimeout() {
        timeout?.let { main.removeCallbacks(it) }
        timeout = null
    }
    private fun watchdog(id: Long, fail: () -> Unit) {
        cancelTimeout()
        timeout = Runnable { if (sourceId == id) fail() }.also { main.postDelayed(it, 30000L) }
    }
    private fun resetSource(): Long {
        ++sourceId
        ++dspId
        cancelTimeout()
        cacheJob?.cancel()
        cacheCall?.cancel()
        cacheCall = null
        cacheJob = null
        player?.let { p ->
            listener?.let { p.removeListener(it) }
            listener = null
            p.stop()
            p.clearMediaItems()
        }
        _isPlaying.value = false
        activeAccFileUrl = ""
        activeOriginalUrl = ""
        activeHash = ""
        return sourceId
    }
    private fun enqueue(item: PlayableItem) {
        if (player == null) return
        _playlist.value = _playlist.value + item
        if (selection == null) playNext() else toast("已加入点播队列：${item.title}")
    }
    fun addMvToQueue(mv: MvItem) = enqueue(PlayableItem.Mv(mv, ""))
    fun addSongToQueue(song: SongItem) = enqueue(PlayableItem.Song(song))
    fun removeAt(index: Int) {
        val list = _playlist.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _playlist.value = list
        }
    }

    fun moveToTop(index: Int) {
        val list = _playlist.value.toMutableList()
        if (index in 1 until list.size) {
            val item = list.removeAt(index)
            list.add(0, item)
            _playlist.value = list
            appContext?.let {
                Toast.makeText(it, "🔝 已将《${item.title}》置顶为下一首播放", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun playNow(index: Int) {
        val list = _playlist.value.toMutableList()
        if (index in list.indices) {
            val item = list.removeAt(index)
            _playlist.value = list
            appContext?.let {
                Toast.makeText(it, "▶ 正在立即播放《${item.title}》", Toast.LENGTH_SHORT).show()
            }
            playItem(item)
        }
    }

    fun playNext() {
        val queue = _playlist.value
        if (queue.isEmpty()) {
            resetSource()
            selection = null
            _loading.value = false
            _currentPlaying.value = null
            return
        }
        _playlist.value = queue.drop(1)
        playItem(queue.first())
    }

    private fun playItem(item: PlayableItem) {
        val song = item.asSong()
        playRequested = true
        selection = song
        recorded = false
        _loading.value = true
        _currentPlaying.value = item
        val local = appContext?.let { cachedMedia(it.filesDir, song) }
        if (local != null) {
            val id = resetSource()
            val video = local.extension.equals("mp4", true)
            startPlayback(id, song, android.net.Uri.fromFile(local).toString(), video, true)
        } else resolveOnline(song)
    }

    private fun resolveOnline(song: SongItem) {
        if (song.audioOnly) return resolveAudio(song)
        val id = resetSource()
        _loading.value = true
        watchdog(id) { resolveAudio(song) }
        val album = song.albumAudioId.takeUnless { it == "mv" }.orEmpty()
        resolver.video(album, song.mvHash, song.title) { result ->
            if (sourceId != id) return@video
            val mv = result.getOrNull()
            if (mv == null || mv.url.isBlank()) resolveAudio(song)
            else startPlayback(id, song.copy(mvHash = mv.hash), mv.url, true, false)
        }
    }

    private fun resolveAudio(song: SongItem) {
        val id = resetSource()
        _loading.value = true
        _currentPlaying.value = PlayableItem.Song(song)
        watchdog(id) { failed(song) }
        resolver.audio(song) { result ->
            if (sourceId != id) return@audio
            val url = result.getOrNull()
            if (url.isNullOrBlank()) failed(song)
            else startPlayback(id, song, url, false, false)
        }
    }

    private fun failed(song: SongItem) {
        toast("《${song.title}》无法播放，已跳过")
        playNext()
    }

    private fun startPlayback(id: Long, song: SongItem, url: String, video: Boolean, local: Boolean) {
        val p = player ?: return
        if (id != sourceId) return
        val key = cacheKey(song, video)
        activeHash = key
        activeOriginalUrl = url
        _currentPlaying.value = if (video) PlayableItem.Mv(
            MvItem(song.title,song.artist,song.mvHash.ifBlank { song.hash },song.duration,""),url,song.hash,song
        ) else PlayableItem.Song(song)
        fun recover() {
            if (id != sourceId) return
            when {
                local -> {
                    toast("本地文件无法播放，尝试在线查找")
                    resolveOnline(song.copy(cachedFile = null))
                }
                video -> resolveAudio(song)
                else -> failed(song)
            }
        }
        var started = false
        val events = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (sourceId != id) return
                when (state) {
                    Player.STATE_READY -> { cancelTimeout(); _loading.value = false }
                    Player.STATE_BUFFERING -> watchdog(id, ::recover)
                    Player.STATE_ENDED -> if (p.mediaItemCount > 0) playNext()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (sourceId != id) return
                _isPlaying.value = isPlaying
                if (!isPlaying || started) return
                started = true
                _loading.value = false
                cancelTimeout()
                if (!recorded) { recorded = true; addToHistory(song) }
                if (!local) downloadAndCache(id, key, url, song, video)
                regenerateAccompaniment()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (id != sourceId) return
                if (_isVocalEliminated.value && activeAccFileUrl.isNotEmpty()) {
                    _isVocalEliminated.value = false
                    activeAccFileUrl = ""
                    toast("伴奏不可用，恢复原唱")
                    applyVocalEliminationSwitch(false)
                } else recover()
            }
        }
        listener = events
        p.addListener(events)
        watchdog(id, ::recover)
        try {
            p.setMediaItem(MediaItem.fromUri(url))
            p.volume = _musicVolume.value
            p.prepare()
            p.playWhenReady = playRequested
        } catch (_: RuntimeException) { recover() }
    }

    private fun downloadAndCache(id: Long, key: String, url: String, song: SongItem, video: Boolean) {
        val context = appContext ?: return
        if (!url.startsWith("https://") && !url.startsWith("http://")) return
        val request = runCatching { Request.Builder().url(url).build() }.getOrNull() ?: return
        val call = client.newCall(request)
        cacheCall = call
        cacheJob = scope.launch(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir,"ktv_cache").apply { mkdirs() }
                val file = File(dir, key + if (video) ".mp4" else ".mp3")
                if (!file.isFile || file.length() == 0L) {
                    val temp = File.createTempFile("cache-", ".part", dir)
                    try {
                        call.execute().use { response ->
                            val body = response.body ?: return@launch
                            if (!response.isSuccessful) return@launch
                            temp.outputStream().use { out -> body.byteStream().copyTo(out) }
                            if (temp.length() == 0L || (body.contentLength() >= 0 && body.contentLength() != temp.length())) return@launch
                        }
                        if (call.isCanceled() || !temp.renameTo(file)) return@launch
                    } finally { temp.delete() }
                }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    if (id == sourceId) addToLocalSongs(song.copy(cachedFile = file.name))
                }
            } catch (_: java.io.IOException) { /* Playback does not depend on caching. */ }
        }
    }

    fun updateDspSettings(newSettings: DspSettings) {
        _dspSettings.value = newSettings
        sharedPreferences?.edit()?.putString("dsp_settings", gson.toJson(newSettings))?.apply()
        regenerateAccompaniment()
    }

    fun resetDspSettingsToDefault() {
        updateDspSettings(DspSettings.DEFAULT)
        appContext?.let {
            Toast.makeText(it, "🔄 已恢复最佳默认消音参数", Toast.LENGTH_SHORT).show()
        }
    }

    fun regenerateAccompaniment() {
        val context = appContext ?: return
        val hash = activeHash
        val url = activeOriginalUrl
        if (hash.isEmpty() || url.isEmpty()) return

        val id = sourceId
        val job = ++dspId
        activeAccFileUrl = ""
        KtvVocalEliminationGenerator.generateAccompaniment(context, url, hash, _dspSettings.value) { result ->
            if (id != sourceId || job != dspId) return@generateAccompaniment
            result.onSuccess {
                activeAccFileUrl = android.net.Uri.fromFile(it).toString()
                if (_isVocalEliminated.value) applyVocalEliminationSwitch(true)
            }.onFailure {
                if (_isVocalEliminated.value) {
                    _isVocalEliminated.value = false
                    applyVocalEliminationSwitch(false)
                    toast("伴奏生成失败，使用原唱")
                }
            }
        }
    }

    fun setVocalElimination(enabled: Boolean) {
        scope.launch(Dispatchers.Main.immediate) {
            _isVocalEliminated.value = enabled
            applyVocalEliminationSwitch(enabled)
        }
    }

    private fun applyVocalEliminationSwitch(enabled: Boolean) {
        val p = player ?: return
        val currentPos = p.currentPosition
        val wasPlaying = p.isPlaying
        val context = appContext

        if (enabled) {
            if (activeAccFileUrl.isNotEmpty()) {
                val current = _currentPlaying.value
                if (current is PlayableItem.Mv && activeOriginalUrl.isNotEmpty()) {
                    // MV: Combine MV Video stream + Accompaniment Audio stream with MergingMediaSource
                    val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                        .setUserAgent("Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi")
                        .setAllowCrossProtocolRedirects(true)
                    val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context!!, httpDataSourceFactory)

                    val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(MediaItem.fromUri(activeOriginalUrl))
                    val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(MediaItem.fromUri(activeAccFileUrl))

                    val mergedSource = MergingMediaSource(videoSource, audioSource)
                    p.setMediaSource(mergedSource)
                } else {
                    // Audio Song: Switch to Accompaniment WAV audio file
                    p.setMediaItem(MediaItem.fromUri(activeAccFileUrl))
                }
                p.prepare()
                p.seekTo(currentPos)
                if (wasPlaying) p.play()
                context?.let {
                    Toast.makeText(it, "🎤 已切至【伴奏模式】", Toast.LENGTH_SHORT).show()
                }
            } else {
                context?.let {
                    Toast.makeText(it, "⏳ 正在合成伴奏中，稍后将自动切换...", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            // Revert to 原唱
            if (activeOriginalUrl.isNotEmpty()) {
                p.setMediaItem(MediaItem.fromUri(activeOriginalUrl))
                p.prepare()
                p.seekTo(currentPos)
                if (wasPlaying) p.play()
                context?.let {
                    Toast.makeText(it, "🎤 已切至【原唱模式】", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun setPlaybackEnabled(enabled: Boolean) {
        playRequested = enabled
        player?.playWhenReady = enabled
    }

    fun togglePlayPause() {
        setPlaybackEnabled(if (_loading.value) !playRequested else !_isPlaying.value)
    }

    fun setVolume(vol: Float) {
        scope.launch(Dispatchers.Main.immediate) {
            val coerced = vol.coerceIn(0.0f, 1.0f)
            _musicVolume.value = coerced
            player?.volume = coerced
        }
    }

    fun skipCurrent() = playNext()

    fun release() {
        resetSource()
        selection = null
        _currentPlaying.value = null
        _playlist.value = emptyList()
        _loading.value = false
        _isVocalEliminated.value = false
        player?.release()
        player = null
        appContext = null
        sharedPreferences = null
    }

    // History and Favorites Persistence Helpers
    private fun loadHistoryAndFavorites() {
        sharedPreferences?.let { prefs ->
            val historyJson = prefs.getString("history", null)
            if (historyJson != null) {
                val listType = object : TypeToken<List<SongItem>>() {}.type
                _history.value = gson.fromJson(historyJson, listType)
            }
            val favoritesJson = prefs.getString("favorites", null)
            if (favoritesJson != null) {
                val listType = object : TypeToken<List<SongItem>>() {}.type
                _favorites.value = gson.fromJson(favoritesJson, listType)
            }
            val localJson = prefs.getString("local_songs", null)
            if (localJson != null) {
                val listType = object : TypeToken<List<SongItem>>() {}.type
                _localSongs.value = gson.fromJson(localJson, listType)
            }
            val dspJson = prefs.getString("dsp_settings", null)
            if (dspJson != null) {
                try {
                    _dspSettings.value = gson.fromJson(dspJson, DspSettings::class.java)
                } catch (e: Exception) {
                    _dspSettings.value = DspSettings.DEFAULT
                }
            }
        }
    }

    private fun addToHistory(song: SongItem) {
        val list = _history.value.toMutableList()
        list.removeAll { it.sameRecording(song) }
        list.add(0, song)
        if (list.size > 50) {
            list.removeAt(list.size - 1)
        }
        _history.value = list
        saveList("history", list)
    }

    fun isSongFavorited(song: SongItem) = _favorites.value.any { it.sameRecording(song) }
    fun isCurrentFavorited() = _currentPlaying.value?.let { isSongFavorited(it.asSong()) } ?: false
    fun toggleCurrentFavorite() {
        _currentPlaying.value?.let { toggleFavorite(it.asSong()) }
    }
    fun toggleFavorite(song: SongItem) {
        val list = _favorites.value.toMutableList()
        val existing = list.firstOrNull { it.sameRecording(song) }
        if (existing != null) {
            list.remove(existing)
            appContext?.let {
                Toast.makeText(it, "已取消收藏: ${song.title}", Toast.LENGTH_SHORT).show()
            }
        } else {
            list.add(0, song)
            appContext?.let {
                Toast.makeText(it, "❤️ 已添加到收藏: ${song.title}", Toast.LENGTH_SHORT).show()
            }
        }
        _favorites.value = list
        saveList("favorites", list)
    }

    private fun addToLocalSongs(song: SongItem) {
        val list = _localSongs.value.toMutableList()
        if (!list.contains(song)) {
            list.removeAll { it.sameRecording(song) && it.audioOnly == song.audioOnly }
            list.add(song)
            _localSongs.value = list
            saveList("local_songs", list)
        }
    }

    private fun saveList(key: String, list: List<SongItem>) {
        sharedPreferences?.edit()?.putString(key, gson.toJson(list))?.apply()
    }
}
