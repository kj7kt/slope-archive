package com.mediawave.viewer.playback

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.PlaybackMode
import com.mediawave.viewer.data.RoomPlaybackConfig
import com.mediawave.viewer.data.ScheduledPlaybackEvent
import com.mediawave.viewer.data.TimelineMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

object PlaybackForegroundBridge {
    private val foregroundFlag = AtomicBoolean(false)
    private val _events = MutableSharedFlow<ScheduledPlaybackEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    fun setForeground(isForeground: Boolean) {
        foregroundFlag.set(isForeground)
    }

    fun isForeground(): Boolean = foregroundFlag.get()

    fun emitForegroundEvent(event: ScheduledPlaybackEvent) {
        _events.tryEmit(event)
    }
}

object PlaybackScheduler {

    private const val PREFS_NAME = "mediawave_prefs"
    private const val KEY_PLAYBACK_CONFIGS_JSON = "persisted_playback_configs_json"
    private const val KEY_PLAYBACK_QUEUE_JSON = "persisted_playback_queue_json"
    private const val KEY_USER_NAME = "persisted_user_name"

    const val ACTION_DELIVER_EVENT = "io.github.kj7kt.slopearchive.playback.ACTION_DELIVER_EVENT"
    const val ACTION_TEST_EVENT = "io.github.kj7kt.slopearchive.playback.ACTION_TEST_EVENT"
    const val EXTRA_EVENT_JSON = "extra_event_json"

    private const val NEXT_ALARM_REQUEST_CODE = 77001
    private const val TEST_ALARM_REQUEST_CODE = 77002

    fun loadConfigs(context: Context): Map<String, RoomPlaybackConfig> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PLAYBACK_CONFIGS_JSON, null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = LinkedHashMap<String, RoomPlaybackConfig>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val roomId = o.optString("roomId").takeIf { it.isNotBlank() } ?: continue
                val modeName = o.optString("mode", PlaybackMode.TIME_MACHINE.name)
                val mode = PlaybackMode.entries.firstOrNull { it.name == modeName }
                    ?: PlaybackMode.TIME_MACHINE
                map[roomId] = RoomPlaybackConfig(
                    roomId = roomId,
                    enabled = o.optBoolean("enabled", false),
                    mode = mode,
                    hideFutureMessages = o.optBoolean("hideFutureMessages", true),
                    startArchiveDateIso = o.optString("startArchiveDateIso", ""),
                    startedRealDateIso = o.optString("startedRealDateIso", ""),
                    targetYear = o.optInt("targetYear", 2023),
                    lastSeenVirtualKey = o.optLong("lastSeenVirtualKey", 0L)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveConfigs(context: Context, configs: Map<String, RoomPlaybackConfig>) {
        val arr = JSONArray()
        for (cfg in configs.values) {
            arr.put(
                JSONObject().apply {
                    put("roomId", cfg.roomId)
                    put("enabled", cfg.enabled)
                    put("mode", cfg.mode.name)
                    put("hideFutureMessages", cfg.hideFutureMessages)
                    put("startArchiveDateIso", cfg.startArchiveDateIso)
                    put("startedRealDateIso", cfg.startedRealDateIso)
                    put("targetYear", cfg.targetYear)
                    put("lastSeenVirtualKey", cfg.lastSeenVirtualKey)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYBACK_CONFIGS_JSON, arr.toString())
            .apply()
    }

    fun loadUserName(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_NAME, "") ?: ""
    }

    fun rescheduleAll(
        context: Context,
        configs: Map<String, RoomPlaybackConfig>,
        allMessages: List<TimelineMessage>,
        rooms: List<ChatRoom>,
        userName: String
    ) {
        val roomsById = rooms.associateBy { it.id }
        val upcoming = PlaybackEngine.computeUpcomingEvents(
            configs = configs,
            allMessages = allMessages,
            roomsById = roomsById,
            userName = userName,
            resolveDriveText = { rawUri ->
                val fid = GoogleDriveFolderImporter.extractDriveTextFileId(rawUri)
                if (fid != null) GoogleDriveFolderImporter.getCachedDriveTextInMemory(fid) else null
            }
        ).take(120)

        saveQueue(context, upcoming)
        scheduleNextFromQueue(context)
    }

    fun scheduleNextFromQueue(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val queue = loadQueue(context).filter { it.triggerAtMillis > nowMillis - 10_000L }
        val next = queue.firstOrNull { it.triggerAtMillis > nowMillis }
            ?: queue.firstOrNull()

        if (next == null) {
            cancelScheduledAlarm(context, NEXT_ALARM_REQUEST_CODE, ACTION_DELIVER_EVENT)
            return
        }

        val triggerAt = next.triggerAtMillis.coerceAtLeast(nowMillis + 1_000L)
        scheduleAlarmIntent(
            context = context,
            requestCode = NEXT_ALARM_REQUEST_CODE,
            action = ACTION_DELIVER_EVENT,
            event = next,
            triggerAtMillis = triggerAt
        )
    }

    fun popDueEventsAndScheduleNext(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledPlaybackEvent> {
        val queue = loadQueue(context)
        val dueWindowEnd = nowMillis + 45_000L
        val due = queue.filter { it.triggerAtMillis <= dueWindowEnd }
        val remaining = queue.filter { it.triggerAtMillis > dueWindowEnd }
        saveQueue(context, remaining)

        val next = remaining.firstOrNull()
        if (next != null) {
            scheduleAlarmIntent(
                context = context,
                requestCode = NEXT_ALARM_REQUEST_CODE,
                action = ACTION_DELIVER_EVENT,
                event = next,
                triggerAtMillis = next.triggerAtMillis.coerceAtLeast(nowMillis + 1_500L)
            )
        } else {
            cancelScheduledAlarm(context, NEXT_ALARM_REQUEST_CODE, ACTION_DELIVER_EVENT)
        }
        return due
    }

    fun scheduleTestEvent(
        context: Context,
        event: ScheduledPlaybackEvent,
        delaySeconds: Int
    ) {
        val triggerAt = System.currentTimeMillis() + delaySeconds.coerceAtLeast(1) * 1000L
        val scheduled = event.copy(triggerAtMillis = triggerAt, isTestEvent = true)
        scheduleAlarmIntent(
            context = context,
            requestCode = TEST_ALARM_REQUEST_CODE,
            action = ACTION_TEST_EVENT,
            event = scheduled,
            triggerAtMillis = triggerAt
        )
    }

    private fun scheduleAlarmIntent(
        context: Context,
        requestCode: Int,
        action: String,
        event: ScheduledPlaybackEvent,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PlaybackAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_EVENT_JSON, eventToJson(event).toString())
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }.onFailure {
            runCatching {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun cancelScheduledAlarm(context: Context, requestCode: Int, action: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PlaybackAlarmReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun saveQueue(context: Context, events: List<ScheduledPlaybackEvent>) {
        val arr = JSONArray()
        for (e in events) {
            arr.put(eventToJson(e))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYBACK_QUEUE_JSON, arr.toString())
            .apply()
    }

    private fun loadQueue(context: Context): List<ScheduledPlaybackEvent> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PLAYBACK_QUEUE_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { jsonToEvent(it)?.let(::add) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun eventToJson(e: ScheduledPlaybackEvent): JSONObject = JSONObject().apply {
        put("eventId", e.eventId)
        put("roomId", e.roomId)
        put("roomTitle", e.roomTitle)
        put("messageId", e.messageId)
        put("trackId", e.trackId ?: JSONObject.NULL)
        put("isVoice", e.isVoice)
        put("previewText", e.previewText)
        put("avatarAsset", e.avatarAsset ?: JSONObject.NULL)
        put("triggerAtMillis", e.triggerAtMillis)
        put("originalTimeLabel", e.originalTimeLabel)
        put("isTestEvent", e.isTestEvent)
    }

    fun jsonToEvent(rawJson: String?): ScheduledPlaybackEvent? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching { jsonToEvent(JSONObject(rawJson)) }.getOrNull()
    }

    private fun jsonToEvent(o: JSONObject): ScheduledPlaybackEvent? {
        val roomId = o.optString("roomId").takeIf { it.isNotBlank() } ?: return null
        return ScheduledPlaybackEvent(
            eventId = o.optString("eventId", "${roomId}_${System.currentTimeMillis()}"),
            roomId = roomId,
            roomTitle = o.optString("roomTitle", roomId),
            messageId = o.optString("messageId", ""),
            trackId = o.optString("trackId", "").takeIf { it.isNotBlank() && it != "null" },
            isVoice = o.optBoolean("isVoice", false),
            previewText = o.optString("previewText", ""),
            avatarAsset = o.optString("avatarAsset", "").takeIf { it.isNotBlank() && it != "null" },
            triggerAtMillis = o.optLong("triggerAtMillis", 0L),
            originalTimeLabel = o.optString("originalTimeLabel", ""),
            isTestEvent = o.optBoolean("isTestEvent", false)
        )
    }
}
