package com.metrodialer.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.metrodialer.app.MainActivity
import com.metrodialer.app.R
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Central engine for rendering & pinning razor-sharp 0dp Windows Phone 8.1 Home Screen Live Tiles:
 * - WP8 Phone Live Tile (handset + missed count <-> recent call flip)
 * - WP8 Speed Dial Live Tile (sharp square photo/handset <-> contact call flip + 1-tap direct call)
 * - WP8 People Hub Live Tile (3x3 sharp 0dp contact mosaic <-> contacts & favorites summary flip)
 */
object MetroWidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllWidgetsAsync(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            refreshAllWidgetsSync(appCtx)
        }
    }

    suspend fun refreshAllWidgetsSync(context: Context) {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val phoneIds = manager.getAppWidgetIds(ComponentName(appCtx, MetroPhoneTileWidgetProvider::class.java))
        val speedIds = manager.getAppWidgetIds(ComponentName(appCtx, MetroSpeedDialTileWidgetProvider::class.java))
        val peopleIds = manager.getAppWidgetIds(ComponentName(appCtx, MetroPeopleTileWidgetProvider::class.java))
        if (phoneIds.isEmpty() && speedIds.isEmpty() && peopleIds.isEmpty()) return

        val repo = DialerRepository(appCtx)
        val accentArgb = repo.loadAccent().color.toArgb()
        val logs = if (phoneIds.isNotEmpty() || speedIds.isNotEmpty()) {
            try {
                repo.loadCallLogs(groupConsecutive = true).callLogs
            } catch (_: Throwable) {
                emptyList()
            }
        } else {
            emptyList()
        }

        if (phoneIds.isNotEmpty()) {
            val summary = MetroWidgetStore.buildPhoneTileSummary(logs)
            for (id in phoneIds) {
                val views = buildPhoneTileRemoteViews(appCtx, accentArgb, summary)
                manager.updateAppWidget(id, views)
            }
        }

        if (speedIds.isNotEmpty()) {
            for (id in speedIds) {
                var cfg = MetroWidgetStore.loadSpeedDialWidget(appCtx, id)
                if (cfg == null) {
                    val pending = MetroWidgetStore.consumePendingPinContact(appCtx)
                    if (pending != null) {
                        MetroWidgetStore.saveSpeedDialWidget(appCtx, id, pending)
                        cfg = pending
                    }
                }
                val views = buildSpeedDialRemoteViews(appCtx, id, accentArgb, cfg, logs)
                manager.updateAppWidget(id, views)
            }
        }

        if (peopleIds.isNotEmpty()) {
            val contacts = try {
                repo.loadContacts().contacts
            } catch (_: Throwable) {
                emptyList()
            }
            val summary = MetroWidgetStore.buildPeopleTileSummary(contacts)
            val mosaicBmp = renderPeopleMosaicBitmap(appCtx, contacts, accentArgb)
            for (id in peopleIds) {
                val views = buildPeopleTileRemoteViews(appCtx, accentArgb, summary, mosaicBmp)
                manager.updateAppWidget(id, views)
            }
        }
    }

    fun updateSingleSpeedDialWidgetAsync(context: Context, appWidgetId: Int) {
        val appCtx = context.applicationContext
        scope.launch {
            val manager = AppWidgetManager.getInstance(appCtx) ?: return@launch
            val repo = DialerRepository(appCtx)
            val accentArgb = repo.loadAccent().color.toArgb()
            val logs = try {
                repo.loadCallLogs(groupConsecutive = true).callLogs
            } catch (_: Throwable) {
                emptyList()
            }
            val cfg = MetroWidgetStore.loadSpeedDialWidget(appCtx, appWidgetId)
            val views = buildSpeedDialRemoteViews(appCtx, appWidgetId, accentArgb, cfg, logs)
            manager.updateAppWidget(appWidgetId, views)
        }
    }

    fun buildPhoneTileRemoteViews(
        context: Context,
        accentArgb: Int,
        summary: LiveTileWidgetSummary
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_wp8_phone_tile)
        views.setInt(R.id.widget_phone_root, "setBackgroundColor", accentArgb)

        if (summary.missedCount > 0) {
            views.setViewVisibility(R.id.widget_phone_missed_count, View.VISIBLE)
            views.setTextViewText(R.id.widget_phone_missed_count, summary.missedCount.toString())
        } else {
            views.setViewVisibility(R.id.widget_phone_missed_count, View.GONE)
        }

        views.setTextViewText(R.id.widget_phone_back_line1, summary.backLine1)
        views.setTextViewText(R.id.widget_phone_back_line2, summary.backLine2)
        views.setTextViewText(R.id.widget_phone_back_line3, summary.backLine3)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_phone_root, pi)
        return views
    }

    fun buildPeopleTileRemoteViews(
        context: Context,
        accentArgb: Int,
        summary: LiveTileWidgetSummary,
        mosaicBitmap: Bitmap
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_wp8_people_tile)
        views.setInt(R.id.widget_people_back, "setBackgroundColor", accentArgb)
        views.setImageViewBitmap(R.id.widget_people_mosaic, mosaicBitmap)
        views.setTextViewText(R.id.widget_people_back_line1, summary.backLine1)
        views.setTextViewText(R.id.widget_people_back_line2, summary.backLine2)
        views.setTextViewText(R.id.widget_people_back_line3, summary.backLine3)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_INITIAL_TAB, MainActivity.TAB_CONTACTS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            1002,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_people_root, pi)
        return views
    }

    fun buildSpeedDialRemoteViews(
        context: Context,
        appWidgetId: Int,
        accentArgb: Int,
        config: PinnedContactWidgetConfig?,
        logs: List<CallLogItem>
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_wp8_speed_dial_tile)
        views.setInt(R.id.widget_speed_root, "setBackgroundColor", accentArgb)
        views.setInt(R.id.widget_speed_photo_missed, "setBackgroundColor", accentArgb)

        if (config == null) {
            views.setViewVisibility(R.id.widget_speed_photo, View.GONE)
            views.setViewVisibility(R.id.widget_speed_photo_scrim, View.GONE)
            views.setViewVisibility(R.id.widget_speed_photo_missed, View.GONE)
            views.setViewVisibility(R.id.widget_speed_iconic_center, View.VISIBLE)
            views.setViewVisibility(R.id.widget_speed_iconic_missed, View.GONE)
            views.setTextViewText(R.id.widget_speed_name, "단축번호 지정")
            views.setTextViewText(R.id.widget_speed_number, "눌러서 연락처 선택")
            views.setTextViewText(R.id.widget_speed_back_line1, "WP8 단축번호")
            views.setTextViewText(R.id.widget_speed_back_line2, "눌러서 연락처 지정")
            views.setTextViewText(R.id.widget_speed_back_line3, "")
            views.setTextViewText(R.id.widget_speed_back_title, "단축번호")

            val cfgIntent = Intent(context, SpeedDialWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val pi = PendingIntent.getActivity(
                context,
                20000 + appWidgetId,
                cfgIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_speed_root, pi)
            return views
        }

        val summary = MetroWidgetStore.buildContactTileSummary(config.name, config.phoneNumber, logs)
        val photoBitmap = decodeContactPhotoForWidget(context, config.photoUri, targetSize = 240)

        if (photoBitmap != null) {
            views.setImageViewBitmap(R.id.widget_speed_photo, photoBitmap)
            views.setViewVisibility(R.id.widget_speed_photo, View.VISIBLE)
            views.setViewVisibility(R.id.widget_speed_photo_scrim, View.VISIBLE)
            views.setViewVisibility(R.id.widget_speed_iconic_center, View.GONE)
            if (summary.missedCount > 0) {
                views.setViewVisibility(R.id.widget_speed_photo_missed, View.VISIBLE)
                views.setTextViewText(R.id.widget_speed_photo_missed, summary.missedCount.toString())
            } else {
                views.setViewVisibility(R.id.widget_speed_photo_missed, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_speed_photo, View.GONE)
            views.setViewVisibility(R.id.widget_speed_photo_scrim, View.GONE)
            views.setViewVisibility(R.id.widget_speed_photo_missed, View.GONE)
            views.setViewVisibility(R.id.widget_speed_iconic_center, View.VISIBLE)
            if (summary.missedCount > 0) {
                views.setViewVisibility(R.id.widget_speed_iconic_missed, View.VISIBLE)
                views.setTextViewText(R.id.widget_speed_iconic_missed, summary.missedCount.toString())
            } else {
                views.setViewVisibility(R.id.widget_speed_iconic_missed, View.GONE)
            }
        }

        views.setTextViewText(R.id.widget_speed_name, config.name)
        views.setTextViewText(R.id.widget_speed_number, PhoneFormatUtil.formatKoreanPhoneNumber(config.phoneNumber))
        views.setTextViewText(R.id.widget_speed_back_line1, summary.backLine1)
        views.setTextViewText(R.id.widget_speed_back_line2, summary.backLine2)
        views.setTextViewText(R.id.widget_speed_back_line3, summary.backLine3)
        views.setTextViewText(R.id.widget_speed_back_title, config.name)

        // One-tap direct real call via translucent trampoline activity (BAL-safe on Android 10-15)
        val callIntent = Intent(context, WidgetDirectCallActivity::class.java).apply {
            action = "com.metrodialer.app.WIDGET_CALL_$appWidgetId"
            putExtra(WidgetDirectCallActivity.EXTRA_NUMBER, config.phoneNumber)
            putExtra(WidgetDirectCallActivity.EXTRA_NAME, config.name)
            putExtra(WidgetDirectCallActivity.EXTRA_PHOTO_URI, config.photoUri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            30000 + appWidgetId,
            callIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_speed_root, pi)
        return views
    }

    /** One-tap Pin-to-Home-Screen for the WP8 Phone Live Tile (Android 8.0+ / API 26+). */
    fun requestPinPhoneTile(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        return try {
            val provider = ComponentName(context, MetroPhoneTileWidgetProvider::class.java)
            manager.requestPinAppWidget(provider, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    /** One-tap Pin-to-Home-Screen for the WP8 People Hub 3x3 Live Tile (Android 8.0+ / API 26+). */
    fun requestPinPeopleTile(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        return try {
            val provider = ComponentName(context, MetroPeopleTileWidgetProvider::class.java)
            manager.requestPinAppWidget(provider, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    /** One-tap Pin-to-Home-Screen for a specific contact's WP8 Speed Dial Live Tile (Android 8.0+). */
    fun requestPinSpeedDialTile(context: Context, config: PinnedContactWidgetConfig): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        return try {
            MetroWidgetStore.setPendingPinContact(context, config)
            val provider = ComponentName(context, MetroSpeedDialTileWidgetProvider::class.java)
            manager.requestPinAppWidget(provider, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    fun isPinSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Renders a razor-sharp 0dp 3x3 Windows Phone 8.1 People Hub Live Tile mosaic bitmap
     * (324x324 px, 9 square 104x104 cells separated by crisp 6px pure black WP8 gaps).
     */
    private fun renderPeopleMosaicBitmap(
        context: Context,
        contacts: List<ContactItem>,
        accentArgb: Int
    ): Bitmap {
        val size = 324
        val gap = 6
        val cell = (size - gap * 2) / 3 // 104 px per sharp mini-tile
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.BLACK)

        val ordered = (contacts.filter { it.isFavorite } + contacts.filter { !it.isFavorite }).take(9)
        val shadeMultipliers = floatArrayOf(1.00f, 0.82f, 1.15f, 0.72f, 0.94f, 1.08f, 0.86f, 0.76f, 1.00f)

        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            textSize = 44f
        }
        val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        for (i in 0 until 9) {
            val row = i / 3
            val col = i % 3
            val left = col * (cell + gap)
            val top = row * (cell + gap)
            val dst = Rect(left, top, left + cell, top + cell)

            val contact = ordered.getOrNull(i)
            val photo = contact?.let { decodeContactPhotoForWidget(context, it.photoUri, targetSize = cell) }
            if (photo != null) {
                canvas.drawBitmap(photo, null, dst, bitmapPaint)
            } else {
                tilePaint.color = shadeColor(accentArgb, shadeMultipliers[i])
                canvas.drawRect(dst, tilePaint)
                val initial = contact?.name?.trim()?.take(1)?.uppercase()
                if (!initial.isNullOrEmpty()) {
                    val fm = textPaint.fontMetrics
                    val baseline = top + cell / 2f - (fm.ascent + fm.descent) / 2f
                    canvas.drawText(initial, left + cell / 2f, baseline, textPaint)
                }
            }
        }
        return bmp
    }

    private fun shadeColor(argb: Int, factor: Float): Int {
        val r = (Color.red(argb) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(argb) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(argb) * factor).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    private fun decodeContactPhotoForWidget(
        context: Context,
        photoUri: String?,
        targetSize: Int
    ): Bitmap? {
        if (photoUri.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(photoUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return null
            var sample = 1
            while (maxDim / sample > targetSize * 2) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            // Center-crop strictly square (sharp 0dp edges)
            val side = minOf(raw.width, raw.height)
            if (raw.width == raw.height) raw
            else Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        } catch (_: Throwable) {
            null
        }
    }
}
