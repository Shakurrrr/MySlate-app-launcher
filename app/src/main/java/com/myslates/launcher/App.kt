package com.myslates.launcher

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        val dpm = getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(this, LauncherDeviceAdminReceiver::class.java)

        try {
            // Whitelist for LockTask (removes “app pinned” hint once DO)
            dpm.setLockTaskPackages(admin, arrayOf(packageName))

            // Persist as default HOME across reboots
            val filter = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.addPersistentPreferredActivity(
                admin, filter,
                ComponentName(this, MainActivity::class.java)
            )
        } catch (_: Throwable) {
            // Not device owner yet — safe to ignore
        }
    }
}
