package bg.hanzi.learn.audio

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single shared ExoPlayer for all pronunciation clips.
 *
 * One player instance is kept for the whole process: spinning up an
 * ExoPlayer per clip costs ~10 MB of heap and noticeable latency, which
 * matters on an 8 GB device where the app may be competing with a browser.
 * Media3 is released when the app process dies.
 */
@Singleton
class AudioPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val _playing = MutableStateFlow<String?>(null)
    val playing: StateFlow<String?> = _playing.asStateFlow()

    @OptIn(UnstableApi::class)
    private val player: ExoPlayer by lazy {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ false,
            )
            // DefaultDataSource.Factory resolves asset:// URIs from the APK.
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                    DefaultDataSource.Factory(context),
                ),
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED ||
                            playbackState == Player.STATE_IDLE
                        ) {
                            _playing.value = null
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Log.w(TAG, "Failed to play ${_playing.value}", error)
                        _playing.value = null
                    }
                })
            }
    }

    /** Plays a pronunciation clip by filename or asset path under `audio/`. */
    @OptIn(UnstableApi::class)
    fun play(assetPath: String) {
        val resolved = resolveAssetPath(assetPath)
        if (resolved.isEmpty()) return
        if (_playing.value == resolved && player.isPlaying) {
            player.pause()
            _playing.value = null
            return
        }
        try {
            // DefaultDataSource resolves asset:// URIs from the APK.
            player.setMediaItem(MediaItem.fromUri("asset:///$resolved"))
            player.prepare()
            player.play()
            _playing.value = resolved
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start playback for $resolved", e)
            _playing.value = null
        }
    }

    fun stop() {
        player.stop()
        _playing.value = null
    }

    companion object {
        private const val TAG = "AudioPlayer"
        private const val AUDIO_DIR = "audio/"

        /**
         * Resolves a clip filename (e.g. `"ba_01afc04c9ad6.ogg"`) or
         * asset-relative path (`"audio/ba_01afc04c9ad6.ogg"`) to the APK
         * asset path under `audio/`.
         */
        fun resolveAssetPath(path: String): String {
            val trimmed = path.trim().trimStart('/')
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith(AUDIO_DIR)) trimmed else "$AUDIO_DIR$trimmed"
        }
    }
}
