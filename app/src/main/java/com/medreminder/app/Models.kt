package com.medreminder.app

import java.util.Locale

enum class Meal(val id: Int, val label: String, val shortLabel: String, val defaultMinutes: Int) {
    BREAKFAST(0, "早餐", "早", 7 * 60 + 30),
    LUNCH(1, "午餐", "午", 12 * 60),
    DINNER(2, "晚餐", "晚", 18 * 60 + 30);

    companion object {
        fun fromId(id: Int): Meal? = values().firstOrNull { it.id == id }
    }
}

data class Profile(
    val name: String,
    val age: Int,
    val gender: String,
    val phone: String
)

data class Medicine(
    val name: String,
    val dose: String,
    val timesPerDay: Int,
    val timing: String
) {
    // 每日 1 次放早餐，2 次放早晚，3 次三餐都吃
    fun takenAt(meal: Meal): Boolean = when (timesPerDay) {
        1 -> meal == Meal.BREAKFAST
        2 -> meal == Meal.BREAKFAST || meal == Meal.DINNER
        else -> true
    }

    fun display(): String {
        val head = listOf(name, dose).filter { it.isNotBlank() }.joinToString(" ")
        return "$head（$timing）"
    }
}

fun formatMinutes(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
