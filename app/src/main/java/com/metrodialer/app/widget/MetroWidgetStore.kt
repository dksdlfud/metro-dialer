package com.metrodialer.app.widget

import android.content.Context
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.util.PhoneFormatUtil

data class PinnedContactWidgetConfig(
    val name: String,
    val phoneNumber: String,
    val photoUri: String?
)

data class LiveTileWidgetSummary(
    val missedCount: Int,
    val hasBackContent: Boolean,
    val backLine1: String,
    val backLine2: String,
    val backLine3: String
)

/**
 * Persistence + pure-Kotlin Live Tile summary builder for WP8 Home Screen Widgets.
 */
object MetroWidgetStore {

    private const val PREFS_NAME = "metro_widget_prefs"
    private const val KEY_PREFIX = "speed_widget_"
    private const val KEY_PENDING_NAME = "pending_pin_name"
    private const val KEY_PENDING_PHONE = "pending_pin_phone"
    private const val KEY_PENDING_PHOTO = "pending_pin_photo"

    fun saveSpeedDialWidget(context: Context, appWidgetId: Int, config: PinnedContactWidgetConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("${KEY_PREFIX}${appWidgetId}_name", config.name)
            .putString("${KEY_PREFIX}${appWidgetId}_phone", config.phoneNumber)
            .putString("${KEY_PREFIX}${appWidgetId}_photo", config.photoUri ?: "")
            .apply()
    }

    fun loadSpeedDialWidget(context: Context, appWidgetId: Int): PinnedContactWidgetConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val phone = prefs.getString("${KEY_PREFIX}${appWidgetId}_phone", null)?.takeIf { it.isNotBlank() }
            ?: return null
        val name = prefs.getString("${KEY_PREFIX}${appWidgetId}_name", null)?.takeIf { it.isNotBlank() } ?: phone
        val photo = prefs.getString("${KEY_PREFIX}${appWidgetId}_photo", null)?.takeIf { it.isNotBlank() }
        return PinnedContactWidgetConfig(name = name, phoneNumber = phone, photoUri = photo)
    }

    fun removeSpeedDialWidget(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("${KEY_PREFIX}${appWidgetId}_name")
            .remove("${KEY_PREFIX}${appWidgetId}_phone")
            .remove("${KEY_PREFIX}${appWidgetId}_photo")
            .apply()
    }

    /** Saves a one-shot pending contact config right before calling AppWidgetManager.requestPinAppWidget. */
    fun setPendingPinContact(context: Context, config: PinnedContactWidgetConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PENDING_NAME, config.name)
            .putString(KEY_PENDING_PHONE, config.phoneNumber)
            .putString(KEY_PENDING_PHOTO, config.photoUri ?: "")
            .apply()
    }

    fun consumePendingPinContact(context: Context): PinnedContactWidgetConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val phone = prefs.getString(KEY_PENDING_PHONE, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_PENDING_NAME, null)?.takeIf { it.isNotBlank() } ?: phone
        val photo = prefs.getString(KEY_PENDING_PHOTO, null)?.takeIf { it.isNotBlank() }
        prefs.edit()
            .remove(KEY_PENDING_NAME)
            .remove(KEY_PENDING_PHONE)
            .remove(KEY_PENDING_PHOTO)
            .apply()
        return PinnedContactWidgetConfig(name = name, phoneNumber = phone, photoUri = photo)
    }

    /** Pure-Kotlin builder for the WP8 Phone Live Tile (missed count + recent call back face). */
    fun buildPhoneTileSummary(logs: List<CallLogItem>, nowMillis: Long = System.currentTimeMillis()): LiveTileWidgetSummary {
        val missedTotal = logs
            .filter { it.type == CallLogType.MISSED }
            .sumOf { it.count.coerceAtLeast(1) }
            .coerceAtMost(99)

        val latestMissed = logs.firstOrNull { it.type == CallLogType.MISSED }
        val latestAny = logs.firstOrNull()
        val focus = latestMissed ?: latestAny
            ?: return LiveTileWidgetSummary(
                missedCount = 0,
                hasBackContent = false,
                backLine1 = "최근 통화 없음",
                backLine2 = "눌러서 키패드 열기",
                backLine3 = ""
            )

        val line1 = when {
            missedTotal > 0 -> "부재중 ${missedTotal}건"
            focus.type == CallLogType.INCOMING -> "최근 수신"
            focus.type == CallLogType.OUTGOING -> "최근 발신"
            else -> "거절된 통화"
        }
        val line2 = focus.name ?: focus.phoneNumber
        val line3 = PhoneFormatUtil.formatRelativeTime(focus.timestampMillis, nowMillis)
        return LiveTileWidgetSummary(
            missedCount = missedTotal,
            hasBackContent = true,
            backLine1 = line1,
            backLine2 = line2,
            backLine3 = line3
        )
    }

    /** Pure-Kotlin builder for a contact-specific WP8 Speed Dial Live Tile. */
    fun buildContactTileSummary(
        contactName: String,
        contactPhone: String,
        logs: List<CallLogItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveTileWidgetSummary {
        val targetDigits = PhoneFormatUtil.digitsOnly(contactPhone)
        val matching = logs.filter { log ->
            val logDigits = PhoneFormatUtil.digitsOnly(log.phoneNumber)
            (targetDigits.isNotEmpty() && logDigits == targetDigits) ||
                (log.name != null && log.name == contactName)
        }
        val missedTotal = matching
            .filter { it.type == CallLogType.MISSED }
            .sumOf { it.count.coerceAtLeast(1) }
            .coerceAtMost(99)

        val latest = matching.firstOrNull()
            ?: return LiveTileWidgetSummary(
                missedCount = 0,
                hasBackContent = true,
                backLine1 = "원터치 발신",
                backLine2 = PhoneFormatUtil.formatKoreanPhoneNumber(contactPhone),
                backLine3 = "눌러서 바로 통화"
            )

        val line1 = when (latest.type) {
            CallLogType.MISSED -> "부재중 ${missedTotal.coerceAtLeast(1)}건"
            CallLogType.INCOMING -> "최근 수신"
            CallLogType.OUTGOING -> "최근 발신"
            CallLogType.REJECTED -> "거절된 통화"
        }
        val line2 = PhoneFormatUtil.formatRelativeTime(latest.timestampMillis, nowMillis)
        val line3 = if (latest.durationSeconds > 0L) {
            "통화 ${PhoneFormatUtil.formatCallDuration(latest.durationSeconds)}"
        } else {
            PhoneFormatUtil.formatKoreanPhoneNumber(contactPhone)
        }
        return LiveTileWidgetSummary(
            missedCount = missedTotal,
            hasBackContent = true,
            backLine1 = line1,
            backLine2 = line2,
            backLine3 = line3
        )
    }

    /** Pure-Kotlin summary builder for the WP8 People Hub 3x3 Live Tile Widget back face. */
    fun buildPeopleTileSummary(contacts: List<ContactItem>): LiveTileWidgetSummary {
        if (contacts.isEmpty()) {
            return LiveTileWidgetSummary(
                missedCount = 0,
                hasBackContent = true,
                backLine1 = "피플 허브",
                backLine2 = "저장된 연락처 없음",
                backLine3 = "눌러서 연락처 추가"
            )
        }
        val favCount = contacts.count { it.isFavorite }
        val featuredNames = (contacts.filter { it.isFavorite } + contacts.filter { !it.isFavorite })
            .take(3)
            .joinToString(", ") { it.name }
        return LiveTileWidgetSummary(
            missedCount = favCount.coerceAtMost(99),
            hasBackContent = true,
            backLine1 = "연락처 ${contacts.size}명",
            backLine2 = if (favCount > 0) "즐겨찾기 ${favCount}명" else "WP8 피플 허브",
            backLine3 = featuredNames
        )
    }
}
