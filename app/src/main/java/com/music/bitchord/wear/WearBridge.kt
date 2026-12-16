package com.music.bitchord.wear

import android.content.Context
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import com.music.bitchord.playback.cast.NoSpeaker
import com.music.bitchord.playback.cast.RemoteSpeaker
import com.music.bitchord.widget.MediaWidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Echo has no watch app: the Wear OS module and the Data Layer bridge were
 * removed to slim the app. This keeps the surface the service and player
 * already talk to, permanently reporting no watch, so the watch output row
 * stays hidden and playback always stays on the phone.
 */
object WearBridge {

    internal class QueueRow(val index: Int, val title: String, val artist: String, val artworkUrl: String?)

    private val _watchSession = MutableStateFlow(false)
    val watchSession: StateFlow<Boolean> = _watchSession.asStateFlow()

    private val _watchOutput = MutableStateFlow(WatchOutputState())
    val watchOutput: StateFlow<WatchOutputState> = _watchOutput.asStateFlow()

    internal fun publish(context: Context, snapshot: MediaWidgetSnapshot, player: Player, playing: Boolean?) = Unit

    internal fun republish(context: Context, player: Player) = Unit

    fun attachStreams(factory: DataSource.Factory?) = Unit

    fun refreshWatchOutput(context: Context) = Unit

    fun selectWatchOutput() = Unit

    fun leaveWatchOutput() = Unit

    fun setWatchVolume(fraction: Float) = Unit

    fun createSpeaker(
        context: Context,
        scope: CoroutineScope,
        localPlayer: () -> ExoPlayer?,
        onChanged: () -> Unit,
    ): RemoteSpeaker = NoSpeaker

    fun releaseSpeaker() = Unit
}
