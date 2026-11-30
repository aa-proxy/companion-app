package com.github.deadknight.aaproxycompanion.security

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import java.util.concurrent.Executors

/**
 * Place CompanionUpdateGuard.check(this) in the main Activity's onResume().
 * Never calls the version endpoint from the main thread. Dialog cannot be dismissed.
 * Existing APKs cannot be retroactively given this UI; the server still denies them.
 */
object CompanionUpdateGuard {
    private val executor = Executors.newSingleThreadExecutor()
    private var dialog: AlertDialog? = null
    private var lastCheckedAt = 0L

    fun check(activity: Activity) {
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(this) {
            if (now - lastCheckedAt < 5L * 60 * 1000 && lastCheckedAt != 0L) return
            lastCheckedAt = now
        }
        executor.execute {
            val update = try {
                CompanionSecureApi.requiredUpdate(activity.applicationContext)
            } catch (_: Exception) {
                // Network failure is NOT permission to use old APIs: server remains fail-closed.
                null
            }
            if (update != null) activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (dialog?.isShowing == true) return@runOnUiThread
                dialog = AlertDialog.Builder(activity)
                    .setTitle("Companion update required")
                    .setMessage("A newer security-compatible Companion version (${update.first}) is required to continue.")
                    .setCancelable(false)
                    .setPositiveButton("Update", null)
                    .create().apply {
                        setCanceledOnTouchOutside(false)
                        show()
                        getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.second))
                            activity.startActivity(intent)
                        }
                    }
            }
        }
    }
}
