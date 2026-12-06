package com.medreminder.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// 开机、应用更新、时区变化后重新登记闹钟
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.rescheduleAll(context)
    }
}
