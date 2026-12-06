package com.medreminder.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {

    // 返回晚于 notBefore 的下一个 minutes（当天分钟数）对应的时刻
    fun nextTrigger(minutes: Int, notBefore: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = notBefore
        c.set(Calendar.HOUR_OF_DAY, minutes / 60)
        c.set(Calendar.MINUTE, minutes % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= notBefore) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    // 使用 setAlarmClock：精确、可在 Doze 下触发，且不需要精确闹钟特殊权限
    fun schedule(context: Context, meal: Meal, leadMillis: Long = 0L) {
        val store = Store(context)
        val triggerAt = nextTrigger(store.mealMinutes(meal), System.currentTimeMillis() + leadMillis)
        val am = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context,
            meal.id,
            Intent(context, AlarmReceiver::class.java).putExtra(AlarmReceiver.EXTRA_MEAL, meal.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val show = PendingIntent.getActivity(
            context,
            200 + meal.id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), operation)
    }

    fun cancel(context: Context, meal: Meal) {
        val am = context.getSystemService(AlarmManager::class.java)
        val existing = PendingIntent.getBroadcast(
            context,
            meal.id,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            am.cancel(existing)
            existing.cancel()
        }
    }

    fun rescheduleAll(context: Context) {
        val store = Store(context)
        Meal.values().forEach { meal ->
            if (store.setupDone && store.reminderEnabled(meal)) {
                schedule(context, meal)
            } else {
                cancel(context, meal)
            }
        }
    }
}
