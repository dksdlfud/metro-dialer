package com.metrodialer.app.telecom

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.BlockedNumberContract
import com.metrodialer.app.data.BlockedNumberItem
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * OS-level spam/unwanted number blocking via Android BlockedNumberContract (API 24+).
 * Works 100% offline using the Default Phone App (ROLE_DIALER) privilege.
 */
object BlockNumberManager {

    fun isSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        return try {
            BlockedNumberContract.canCurrentUserBlockNumbers(context) && CallManager.isDefaultDialer(context)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun loadBlockedNumbers(context: Context): List<BlockedNumberItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return@withContext emptyList()
        if (!isSupported(context)) return@withContext emptyList()

        val result = mutableListOf<BlockedNumberItem>()
        try {
            val projection = arrayOf(
                BlockedNumberContract.BlockedNumbers.COLUMN_ID,
                BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER
            )
            context.contentResolver.query(
                BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                projection,
                null,
                null,
                "${BlockedNumberContract.BlockedNumbers.COLUMN_ID} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ID)
                val numIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val number = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (id.isNullOrBlank() || number.isBlank()) continue
                    result.add(
                        BlockedNumberItem(
                            id = id,
                            number = number,
                            formattedNumber = PhoneFormatUtil.formatKoreanPhoneNumber(number)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        result
    }

    suspend fun blockNumber(context: Context, rawNumber: String): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return@withContext false
        if (!isSupported(context)) return@withContext false
        val clean = PhoneFormatUtil.stripToDialable(rawNumber)
        if (clean.isEmpty()) return@withContext false

        try {
            if (BlockedNumberContract.isBlocked(context, clean)) return@withContext true
            val values = ContentValues().apply {
                put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, clean)
            }
            context.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values) != null
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun unblockNumber(context: Context, number: String): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return@withContext false
        if (!isSupported(context)) return@withContext false
        try {
            BlockedNumberContract.unblock(context, number) > 0
        } catch (_: Throwable) {
            false
        }
    }
}
