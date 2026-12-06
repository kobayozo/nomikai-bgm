package com.kobay.bgmbox

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.kobay.bgmbox.music.SongInfo
import com.kobay.bgmbox.music.Style
import com.kobay.bgmbox.music.Styles
import org.json.JSONObject

data class Track(val uri: Uri, val name: String)

enum class Mode { LOOPS, FILES }

/** 再生状態をアプリ全体で1つだけ持つ。UI スレッドから呼ぶこと。 */
object BgmController {
    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var trackTitles: Map<String, String> = emptyMap()

    var mode by mutableStateOf(Mode.LOOPS)
        private set
    var style by mutableStateOf<Style?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var songInfo by mutableStateOf<SongInfo?>(null)
        private set
    var volume by mutableStateOf(0.6f)
        private set
    var loading by mutableStateOf(false)
        private set

    val tracks = mutableStateListOf<Track>()
    var currentTrack by mutableStateOf(-1)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    private val prefs get() = app.getSharedPreferences("bgm", Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        volume = prefs.getFloat("volume", 0.6f)
        shuffle = prefs.getBoolean("shuffle", false)
        trackTitles = runCatching {
            val json = app.assets.open("bgm/tracks.json").bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            obj.keys().asSequence().associateWith { obj.getJSONObject(it).getString("title") }
        }.getOrDefault(emptyMap())
        prefs.getString("tracks", "")!!.lines().filter { it.isNotBlank() }.forEach { line ->
            val uri = Uri.parse(line)
            tracks += Track(uri, displayName(uri))
        }
    }

    val nowPlayingTitle: String
        get() = when (mode) {
            Mode.LOOPS -> style?.let { "${it.emoji} ${it.title}" } ?: "飲み会BGM"
            Mode.FILES -> "📁 マイ音源"
        }

    val nowPlayingText: String
        get() = when (mode) {
            Mode.LOOPS -> songInfo?.let { "♪ ${it.title}" } ?: ""
            Mode.FILES -> tracks.getOrNull(currentTrack)?.name ?: ""
        }

    fun playStyle(s: Style) {
        mode = Mode.LOOPS
        style = s
        val title = trackTitles[s.id] ?: s.title
        songInfo = SongInfo(s.id, title, "店内BGM")
        val p = ensurePlayer()
        p.shuffleModeEnabled = false
        p.repeatMode = Player.REPEAT_MODE_ONE
        p.setMediaItem(MediaItem.fromUri(Uri.parse("asset:///bgm/${s.id}.ogg")))
        p.volume = volume
        p.prepare()
        p.play()
        updatePlaying(true)
    }

    fun togglePlay() = if (playing) pause() else resume()

    fun resume() {
        when (mode) {
            Mode.LOOPS -> {
                val s = style
                if (s == null) {
                    playStyle(Styles.all.first())
                    return
                }
                val p = player
                if (p == null || p.mediaItemCount == 0) {
                    playStyle(s)
                    return
                }
                p.volume = volume
                p.play()
            }
            Mode.FILES -> {
                val p = player
                if (p == null || p.mediaItemCount == 0) {
                    if (tracks.isNotEmpty()) playTrack(0)
                    return
                }
                p.volume = volume
                p.play()
            }
        }
        updatePlaying(true)
    }

    fun pause(fadeSec: Double = 0.4) {
        fadeOutPlayer(fadeSec)
        updatePlaying(false)
    }

    fun next() {
        when (mode) {
            Mode.LOOPS -> {
                val p = player
                if (p != null && playing) p.seekTo(0) else resume()
            }
            Mode.FILES -> player?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() else it.seekTo(0, 0) }
        }
    }

    fun previous() {
        if (mode == Mode.FILES) player?.seekToPreviousMediaItem()
    }

    fun changeVolume(v: Float) {
        volume = v
        player?.volume = v
        prefs.edit().putFloat("volume", v).apply()
    }

    fun addTracks(uris: List<Uri>) {
        for (uri in uris) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (tracks.none { it.uri == uri }) {
                val t = Track(uri, displayName(uri))
                tracks += t
                player?.takeIf { mode == Mode.FILES && it.mediaItemCount > 0 }?.addMediaItem(MediaItem.fromUri(uri))
            }
        }
        saveTracks()
    }

    fun removeTrack(index: Int) {
        if (index !in tracks.indices) return
        val removed = tracks.removeAt(index)
        runCatching {
            app.contentResolver.releasePersistableUriPermission(removed.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (mode == Mode.FILES) player?.let { if (index < it.mediaItemCount) it.removeMediaItem(index) }
        if (tracks.isEmpty() && mode == Mode.FILES) {
            pause()
            currentTrack = -1
        }
        saveTracks()
    }

    fun playTrack(index: Int) {
        if (index !in tracks.indices) return
        mode = Mode.FILES
        style = null
        songInfo = null
        val p = ensurePlayer()
        p.repeatMode = Player.REPEAT_MODE_ALL
        p.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0)
        p.shuffleModeEnabled = shuffle
        p.volume = volume
        p.prepare()
        p.play()
        currentTrack = index
        updatePlaying(true)
    }

    fun toggleShuffle() {
        shuffle = !shuffle
        if (mode == Mode.FILES) player?.shuffleModeEnabled = shuffle
        prefs.edit().putBoolean("shuffle", shuffle).apply()
    }

    private fun ensurePlayer(): ExoPlayer = player ?: ExoPlayer.Builder(app).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        repeatMode = Player.REPEAT_MODE_ONE
        addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mode == Mode.FILES) {
                    currentTrack = currentMediaItemIndex
                    PlaybackService.refresh(app)
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playing != playWhenReady) updatePlaying(playWhenReady)
            }

            override fun onPlayerError(e: PlaybackException) {
                error = when (mode) {
                    Mode.LOOPS -> "${style?.title ?: "BGM"} を再生できませんでした"
                    Mode.FILES -> "${tracks.getOrNull(currentMediaItemIndex)?.name ?: "曲"} を再生できませんでした"
                }
                if (mode == Mode.FILES && mediaItemCount > 1) {
                    removeMediaItem(currentMediaItemIndex)
                    prepare()
                    play()
                }
            }
        })
        player = this
    }

    private fun fadeOutPlayer(fadeSec: Double) {
        val p = player ?: return
        val steps = (fadeSec * 20).toInt().coerceAtLeast(1)
        val start = p.volume
        for (i in 1..steps) {
            main.postDelayed({
                if (playing) return@postDelayed
                p.volume = start * (1f - i.toFloat() / steps)
                if (i == steps) {
                    p.pause()
                    p.volume = volume
                }
            }, i * 50L)
        }
    }

    private fun updatePlaying(value: Boolean) {
        playing = value
        if (value) {
            main.removeCallbacks(stopServiceRunnable)
            if (PlaybackService.running) {
                PlaybackService.refresh(app)
            } else {
                runCatching { ContextCompat.startForegroundService(app, Intent(app, PlaybackService::class.java)) }
            }
        } else {
            main.removeCallbacks(stopServiceRunnable)
            main.postDelayed(stopServiceRunnable, 25_000)
            PlaybackService.refresh(app)
        }
    }

    private val stopServiceRunnable = Runnable {
        if (!playing) app.stopService(Intent(app, PlaybackService::class.java))
    }

    private fun saveTracks() {
        prefs.edit().putString("tracks", tracks.joinToString("\n") { it.uri.toString() }).apply()
    }

    private fun displayName(uri: Uri): String {
        val name = runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return name?.substringBeforeLast('.') ?: uri.lastPathSegment ?: "不明な曲"
    }
}
