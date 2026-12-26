package com.myslates.launcher

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Debug-only broadcast hooks for testing lock, unlock, and device-owner release via ADB. */
class DebugLockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DEBUG_LOCK -> {
                Log.d(TAG, "DEBUG_LOCK received")
                DeviceLockManager.lock(context)
                launchLauncher(context)
            }
            ACTION_DEBUG_UNLOCK -> {
                Log.d(TAG, "DEBUG_UNLOCK received")
                DeviceLockManager.unlock(context)
                launchLauncher(context)
            }
            ACTION_DEBUG_CLEAR_OWNER -> {
                Log.d(TAG, "DEBUG_CLEAR_OWNER received")
                if (!DeviceLockManager.isDeviceOwner(context)) {
                    Log.w(TAG, "Not device owner; nothing to clear")
                    return
                }
                try {
                    val dpm = context.getSystemService(DevicePolicyManager::class.java)
                    @Suppress("DEPRECATION")
                    dpm?.clearDeviceOwnerApp(context.packageName)
                    Log.i(TAG, "Cleared device owner for ${context.packageName}")
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to clear device owner", t)
                }
            }
        }
    }

    private fun launchLauncher(context: Context) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        context.startActivity(launchIntent)
    }

    companion object {
        private const val TAG = "DebugLockReceiver"
        const val ACTION_DEBUG_LOCK = "com.myslates.launcher.DEBUG_LOCK"
        const val ACTION_DEBUG_UNLOCK = "com.myslates.launcher.DEBUG_UNLOCK"
        const val ACTION_DEBUG_CLEAR_OWNER = "com.myslates.launcher.DEBUG_CLEAR_OWNER"
    }
}
