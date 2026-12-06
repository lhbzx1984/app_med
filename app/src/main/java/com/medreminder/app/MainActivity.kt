package com.medreminder.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MedTheme { AppRoot() } }
    }
}

enum class Screen { REGISTER, PRESCRIPTION, MEALS, REMINDERS }

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    var done by remember { mutableStateOf(store.setupDone) }
    var screen by remember {
        mutableStateOf(
            when {
                store.setupDone -> Screen.REMINDERS
                store.profile != null -> Screen.PRESCRIPTION
                else -> Screen.REGISTER
            }
        )
    }

    // 已完成设置的用户从提醒页进入修改，返回时回到提醒页；提醒页上再返回则退出应用
    val previous: Screen? = when (screen) {
        Screen.REGISTER -> if (done) Screen.REMINDERS else null
        Screen.PRESCRIPTION -> if (done) Screen.REMINDERS else Screen.REGISTER
        Screen.MEALS -> if (done) Screen.REMINDERS else Screen.PRESCRIPTION
        Screen.REMINDERS -> if (done) null else Screen.MEALS
    }
    BackHandler(enabled = previous != null) { previous?.let { screen = it } }

    when (screen) {
        Screen.REGISTER -> RegisterScreen(
            store = store,
            onBack = previous?.let { { screen = it } },
            onNext = { screen = Screen.PRESCRIPTION }
        )
        Screen.PRESCRIPTION -> PrescriptionScreen(
            store = store,
            onBack = { screen = previous ?: Screen.REGISTER },
            onNext = { screen = if (done) Screen.REMINDERS else Screen.MEALS }
        )
        Screen.MEALS -> MealsScreen(
            store = store,
            onBack = { screen = previous ?: Screen.PRESCRIPTION },
            onNext = { screen = Screen.REMINDERS }
        )
        Screen.REMINDERS -> RemindersScreen(
            store = store,
            done = done,
            onBack = { screen = Screen.MEALS },
            onFinish = { done = true },
            onEditMedicines = { screen = Screen.PRESCRIPTION },
            onEditMeals = { screen = Screen.MEALS }
        )
    }
}
