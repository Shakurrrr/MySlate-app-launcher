package com.myslates.launcher

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.util.Log

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        DeviceLockManager.applyBaseline(this)

        if (!DeviceLockManager.isDeviceOwner(this)) return

        val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
        val admin = DeviceLockManager.adminComponent(this)

        try {
            // Persist as default HOME across reboots
            val filter = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.addPersistentPreferredActivity(
                admin, filter,
                ComponentName(this, MainActivity::class.java)
            )
        } catch (t: Throwable) {
            Log.e("App", "Failed to set persistent preferred HOME activity", t)
        }
    }
}
