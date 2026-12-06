package com.medreminder.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class Store(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("med_store", Context.MODE_PRIVATE)

    val profile: Profile?
        get() {
            val name = sp.getString("p_name", null) ?: return null
            return Profile(
                name = name,
                age = sp.getInt("p_age", 0),
                gender = sp.getString("p_gender", "") ?: "",
                phone = sp.getString("p_phone", "") ?: ""
            )
        }

    fun saveProfile(p: Profile) {
        sp.edit()
            .putString("p_name", p.name)
            .putInt("p_age", p.age)
            .putString("p_gender", p.gender)
            .putString("p_phone", p.phone)
            .apply()
    }

    var medicines: List<Medicine>
        get() {
            val raw = sp.getString("medicines", null) ?: return emptyList()
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Medicine(
                        name = o.optString("name"),
                        dose = o.optString("dose"),
                        timesPerDay = o.optInt("times", 3),
                        timing = o.optString("timing", "饭后")
                    )
                }
            } catch (e: JSONException) {
                emptyList()
            }
        }
        set(value) {
            val arr = JSONArray()
            value.forEach {
                arr.put(
                    JSONObject()
                        .put("name", it.name)
                        .put("dose", it.dose)
                        .put("times", it.timesPerDay)
                        .put("timing", it.timing)
                )
            }
            sp.edit().putString("medicines", arr.toString()).apply()
        }

    fun mealMinutes(meal: Meal): Int = sp.getInt("meal_${meal.id}", meal.defaultMinutes)

    fun setMealMinutes(meal: Meal, minutes: Int) {
        sp.edit().putInt("meal_${meal.id}", minutes).apply()
    }

    fun reminderEnabled(meal: Meal): Boolean = sp.getBoolean("remind_${meal.id}", true)

    fun setReminderEnabled(meal: Meal, enabled: Boolean) {
        sp.edit().putBoolean("remind_${meal.id}", enabled).apply()
    }

    var setupDone: Boolean
        get() = sp.getBoolean("setup_done", false)
        set(value) {
            sp.edit().putBoolean("setup_done", value).apply()
        }
}
