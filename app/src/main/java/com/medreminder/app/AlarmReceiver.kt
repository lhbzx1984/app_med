package com.medreminder.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val meal = Meal.fromId(intent.getIntExtra(EXTRA_MEAL, -1)) ?: return
        val store = Store(context)
        if (!store.setupDone || !store.reminderEnabled(meal)) return

        val meds = store.medicines.filter { it.takenAt(meal) }
        val title = "该吃药了（${meal.label}）"
        if (meds.isEmpty()) {
            Notifier.show(context, meal.id, title, "${meal.label}时间到了，请按时服药")
        } else {
            val brief = meds.joinToString("、") { it.name }
            val detail = meds.joinToString("\n") { it.display() }
            Notifier.show(context, meal.id, title, brief, detail)
        }
        // 安排明天同一时间；留 30 秒余量，避免闹钟略早触发时重复排到当前这一分钟
        AlarmScheduler.schedule(context, meal, 30_000L)
    }

    companion object {
        const val EXTRA_MEAL = "meal"
    }
}
