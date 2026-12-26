package com.myslates.launcher

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.UserManager
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Manages device-owner kiosk baseline and persistent local lock state. */
object DeviceLockManager {
    private const val TAG = "DeviceLockManager"
    private const val PREFS_NAME = "lock_state"
    private const val KEY_IS_LOCKED = "is_locked"
    private const val KEY_LOCKED_SINCE = "locked_since"

    fun adminComponent(ctx: Context): ComponentName =
        ComponentName(ctx.applicationContext, LauncherDeviceAdminReceiver::class.java)

    fun isDeviceOwner(ctx: Context): Boolean {
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java) ?: return false
        return try {
            dpm.isDeviceOwnerApp(ctx.packageName)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to check device owner status", t)
            false
        }
    }

    fun applyBaseline(ctx: Context) {
        if (!isDeviceOwner(ctx)) {
            Log.d(TAG, "Not device owner; skipping baseline policies")
            return
        }

        val dpm = ctx.getSystemService(DevicePolicyManager::class.java) ?: return
        val admin = adminComponent(ctx)

        try {
            dpm.setLockTaskPackages(admin, arrayOf(ctx.packageName))
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to set lock task packages", t)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to set lock task features", t)
            }
        }

        val restrictions = listOf(
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_FACTORY_RESET,
            UserManager.DISALLOW_ADD_USER
        )
        restrictions.forEach { restriction ->
            try {
                dpm.addUserRestriction(admin, restriction)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to add user restriction: $restriction", t)
            }
        }
    }

    fun lock(ctx: Context) {
        val p = prefs(ctx)
        val since = if (p.getBoolean(KEY_IS_LOCKED, false)) {
            p.getLong(KEY_LOCKED_SINCE, System.currentTimeMillis())
        } else {
            System.currentTimeMillis()
        }
        p.edit()
            .putBoolean(KEY_IS_LOCKED, true)
            .putLong(KEY_LOCKED_SINCE, since)
            .commit()
    }

    fun unlock(ctx: Context) {
        prefs(ctx).edit()
            .putBoolean(KEY_IS_LOCKED, false)
            .remove(KEY_LOCKED_SINCE)
            .commit()
    }

    fun isLocked(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_IS_LOCKED, false)

    fun lockedSince(ctx: Context): Long = prefs(ctx).getLong(KEY_LOCKED_SINCE, 0L)

    private fun prefs(ctx: Context): SharedPreferences {
        val appCtx = ctx.applicationContext
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appCtx,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
}
