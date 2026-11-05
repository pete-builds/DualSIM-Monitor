package com.petebuilds.dualsimmonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores the indicator after a reboot or an app update. specialUse services may start from here. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> DataSimService.start(context)
        }
    }
}
