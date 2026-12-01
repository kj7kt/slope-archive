package com.mediawave.viewer.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.RoomSnapshotCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PlaybackAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        when (action) {
            PlaybackScheduler.ACTION_TEST_EVENT -> {
                if (!BuildConfig.ENABLE_DIRECT_DRIVE) return
                val event = PlaybackScheduler.jsonToEvent(
                    intent.getStringExtra(PlaybackScheduler.EXTRA_EVENT_JSON)
                ) ?: return
                deliverEvent(context, event)
            }

            PlaybackScheduler.ACTION_DELIVER_EVENT -> {
                val dueEvents = PlaybackScheduler.popDueEventsAndScheduleNext(context)
                if (dueEvents.isNotEmpty()) {
                    for (event in dueEvents) {
                        deliverEvent(context, event)
                    }
                } else {
                    val fallback = PlaybackScheduler.jsonToEvent(
                        intent.getStringExtra(PlaybackScheduler.EXTRA_EVENT_JSON)
                    )
                    if (fallback != null) {
                        deliverEvent(context, fallback)
                    }
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val configs = PlaybackScheduler.loadConfigs(context)
                        if (configs.values.any { it.enabled }) {
                            val snapshot = RoomSnapshotCache.loadRooms(context)
                            if (snapshot.rooms.isNotEmpty()) {
                                val rooms = snapshot.rooms.map { it.room }
                                val messages = snapshot.rooms.flatMap { it.messages }
                                val userName = PlaybackScheduler.loadUserName(context)
                                PlaybackScheduler.rescheduleAll(
                                    context = context,
                                    configs = configs,
                                    allMessages = messages,
                                    rooms = rooms,
                                    userName = userName
                                )
                            } else {
                                PlaybackScheduler.scheduleNextFromQueue(context)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun deliverEvent(context: Context, event: com.mediawave.viewer.data.ScheduledPlaybackEvent) {
        if (PlaybackForegroundBridge.isForeground()) {
            PlaybackForegroundBridge.emitForegroundEvent(event)
        } else {
            PlaybackNotificationHelper.showNotification(context, event)
        }
    }
}
