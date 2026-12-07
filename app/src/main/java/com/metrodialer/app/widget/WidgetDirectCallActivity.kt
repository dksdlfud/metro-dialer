package com.metrodialer.app.widget

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.metrodialer.app.MainActivity
import com.metrodialer.app.telecom.CallManager
import com.metrodialer.app.telecom.CallPlacementResult

/**
 * Zero-UI translucent trampoline activity invoked when tapping a Home Screen WP8 Speed Dial Live Tile.
 * Places a real call immediately via [CallManager] (fully compliant with Android 10-15 BAL rules).
 */
class WidgetDirectCallActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val number = intent?.getStringExtra(EXTRA_NUMBER)?.trim().orEmpty()
        val name = intent?.getStringExtra(EXTRA_NAME)
        val photoUri = intent?.getStringExtra(EXTRA_PHOTO_URI)

        if (number.isEmpty()) {
            finish()
            return
        }

        when (CallManager.placeRealCall(this, number, name, photoUri)) {
            CallPlacementResult.PLACED_AS_DEFAULT_DIALER,
            CallPlacementResult.PLACED_VIA_SYSTEM -> {
                // Call placed cleanly
            }
            CallPlacementResult.NEED_CALL_PERMISSION -> {
                Toast.makeText(this, "전화 걸기 권한을 허용해 주세요.", Toast.LENGTH_SHORT).show()
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        action = Intent.ACTION_DIAL
                        data = Uri.fromParts("tel", number, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                )
            }
            CallPlacementResult.FAILED -> {
                Toast.makeText(this, "전화를 걸 수 없습니다.", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }

    companion object {
        const val EXTRA_NUMBER = "extra_widget_number"
        const val EXTRA_NAME = "extra_widget_name"
        const val EXTRA_PHOTO_URI = "extra_widget_photo_uri"
    }
}
