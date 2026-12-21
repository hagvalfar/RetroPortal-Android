package com.portalos.retroportal.overlay

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Invisible trampoline that shows Android's screen-capture consent dialog on top of the running game,
 * then hands the result to InGameOverlayService, which performs the requested capture right away.
 * MediaProjection consent can only be asked from an Activity; the overlay lives in a Service.
 * It runs in its own task (see the manifest) so finishing it returns to the game, not to the launcher.
 */
class CaptureConsentActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PENDING = "pending_capture"
        const val PENDING_SHOT = "shot"
        const val PENDING_RECORD = "record"

        fun request(context: Context, pending: String) {
            context.startActivity(
                Intent(context, CaptureConsentActivity::class.java)
                    .putExtra(EXTRA_PENDING, pending)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }
    }

    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == RESULT_OK && res.data != null) {
            ScreenCaptureHelper.storePermission(res.resultCode, res.data)
            val i = Intent(this, InGameOverlayService::class.java)
                .setAction(InGameOverlayService.ACTION_CAPTURE_GRANTED)
                .putExtra(EXTRA_PENDING, intent.getStringExtra(EXTRA_PENDING))
            // Restarting the foreground service now adds the mediaProjection type, which
            // Android requires before the projection may be used.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            consent.launch(mgr.createScreenCaptureIntent())
        }
    }
}
