package com.mediawave.viewer.playback

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mediawave.viewer.MainActivity
import com.mediawave.viewer.data.ScheduledPlaybackEvent
import java.io.File

object PlaybackNotificationHelper {

    const val CHANNEL_MESSAGES = "slope_playback_messages"
    const val CHANNEL_VOICE = "slope_playback_voice"

    const val EXTRA_PLAYBACK_ROOM_ID = "extra_playback_room_id"
    const val EXTRA_PLAYBACK_MESSAGE_ID = "extra_playback_message_id"
    const val EXTRA_PLAYBACK_TRACK_ID = "extra_playback_track_id"
    const val EXTRA_PLAYBACK_IS_VOICE = "extra_playback_is_voice"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val messageChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "メッセージプレイバック",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "当時の時刻に合わせて届くアーカイブメッセージの通知"
        }

        val voiceChannel = NotificationChannel(
            CHANNEL_VOICE,
            "ボイス着信プレイバック",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "当時の時刻に合わせて届くボイスメッセージの通知（タップで通話画面を開きます）"
        }

        manager.createNotificationChannel(messageChannel)
        manager.createNotificationChannel(voiceChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showNotification(context: Context, event: ScheduledPlaybackEvent) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PLAYBACK_ROOM_ID, event.roomId)
            putExtra(EXTRA_PLAYBACK_MESSAGE_ID, event.messageId)
            putExtra(EXTRA_PLAYBACK_TRACK_ID, event.trackId)
            putExtra(EXTRA_PLAYBACK_IS_VOICE, event.isVoice)
        }

        val requestCode = (event.eventId.hashCode() and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (event.isVoice) CHANNEL_VOICE else CHANNEL_MESSAGES
        val smallIcon = if (event.isVoice) {
            android.R.drawable.stat_sys_phone_call
        } else {
            android.R.drawable.ic_dialog_email
        }
        val contentTitle = if (event.isVoice) {
            "${event.roomTitle}（ボイス着信）"
        } else {
            event.roomTitle
        }
        val contentText = event.previewText.ifBlank {
            if (event.isVoice) "ボイスメッセージが届きました" else "新しいメッセージが届きました"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setSubText(event.originalTimeLabel.ifBlank { "プレイバック" })
            .setCategory(if (event.isVoice) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        loadCircularAvatar(context, event.avatarAsset)?.let { avatar ->
            builder.setLargeIcon(avatar)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
        }
    }

    private fun loadCircularAvatar(context: Context, assetPath: String?): Bitmap? {
        if (assetPath.isNullOrBlank() || assetPath.startsWith("stitch/") || assetPath.startsWith("gdrive://")) {
            return null
        }
        val raw = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(context, assetPath)?.use { BitmapFactory.decodeStream(it, null, opts) }
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            var sample = 1
            while (maxDim / sample > 256) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            openStream(context, assetPath)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull() ?: return null

        return runCatching {
            val size = minOf(raw.width, raw.height).coerceAtMost(192)
            val xOff = (raw.width - size) / 2
            val yOff = (raw.height - size) / 2
            val square = Bitmap.createBitmap(raw, xOff.coerceAtLeast(0), yOff.coerceAtLeast(0), size, size)
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, size, size)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(square, rect, rect, paint)
            if (square !== raw) square.recycle()
            raw.recycle()
            output
        }.getOrNull()
    }

    private fun openStream(context: Context, assetPath: String) = when {
        assetPath.startsWith("content://") || assetPath.startsWith("file://") ->
            context.contentResolver.openInputStream(Uri.parse(assetPath))
        assetPath.startsWith("/") ->
            File(assetPath).takeIf { it.isFile }?.inputStream()
        else -> null
    }
}
