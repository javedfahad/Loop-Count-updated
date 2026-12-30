package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.LoopCountApp
import com.example.util.RecordingsClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Handles in-place playback, repeat cycle, and speed cycle actions directly from
 * Tuny Music home screen widgets without launching the full Activity.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? LoopCountApp ?: return
        val playerManager = app.playerManager

        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                val state = playerManager.state.value
                if (state.currentTrack != null) {
                    playerManager.togglePlayPause()
                    WidgetUpdater.updateFromState(context, playerManager.state.value)
                } else {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val tracks = RecordingsClassifier.filterLibraryTracks(
                                app.repository.loadDeviceAudioTracks(),
                                com.example.util.RecordingOverridePreferences.loadSongUris(context)
                            )
                            withContext(Dispatchers.Main) {
                                if (tracks.isNotEmpty()) {
                                    playerManager.playTrack(tracks.first(), tracks)
                                }
                                WidgetUpdater.updateFromState(context, playerManager.state.value)
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            ACTION_NEXT -> {
                playerManager.next()
                WidgetUpdater.updateFromState(context, playerManager.state.value)
            }

            ACTION_PREV -> {
                playerManager.previous()
                WidgetUpdater.updateFromState(context, playerManager.state.value)
            }

            ACTION_CYCLE_REPEAT -> {
                val state = playerManager.state.value
                val nextRepeat = WidgetPresentationHelper.nextRepeatCount(state.repeatCountTotal)
                playerManager.setRepeatCount(
                    count = nextRepeat,
                    stopAfterFinish = if (nextRepeat == Int.MAX_VALUE) false else state.stopAfterFinish
                )
                WidgetUpdater.updateFromState(context, playerManager.state.value)
            }

            ACTION_CYCLE_SPEED -> {
                val state = playerManager.state.value
                val nextSpeed = WidgetPresentationHelper.nextSpeed(state.playbackSpeed)
                playerManager.setPlaybackSpeed(nextSpeed)
                WidgetUpdater.updateFromState(context, playerManager.state.value)
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.widget.ACTION_NEXT"
        const val ACTION_PREV = "com.example.widget.ACTION_PREV"
        const val ACTION_CYCLE_REPEAT = "com.example.widget.ACTION_CYCLE_REPEAT"
        const val ACTION_CYCLE_SPEED = "com.example.widget.ACTION_CYCLE_SPEED"
    }
}
