package com.medreminder.app

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MealsScreen(store: Store, onBack: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    var times by remember { mutableStateOf(Meal.values().associateWith { store.mealMinutes(it) }) }

    fun pick(meal: Meal) {
        val current = times[meal] ?: meal.defaultMinutes
        TimePickerDialog(
            context,
            { _, hour, minute -> times = times + (meal to hour * 60 + minute) },
            current / 60,
            current % 60,
            true
        ).show()
    }

    ScreenFrame(
        title = "设定三餐时间",
        subtitle = "把每天吃饭的时间填好，到点就会收到吃药提醒。",
        step = 3,
        onBack = onBack,
        bottom = {
            PrimaryButton("下一步") {
                times.forEach { (meal, minutes) -> store.setMealMinutes(meal, minutes) }
                onNext()
            }
        }
    ) {
        Meal.values().forEach { meal ->
            SoftCard(Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(meal.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Spacer(Modifier.height(4.dp))
                        Text("每天重复提醒", color = TextGray, fontSize = 13.sp)
                    }
                    Text(
                        formatMinutes(times[meal] ?: meal.defaultMinutes),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Teal
                    )
                    Text(
                        "修改",
                        color = Teal,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { pick(meal) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(TealSoft)
                .padding(14.dp)
        ) {
            Text("小提示", color = TextDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "提醒会每天重复。若某一餐不需要提醒，可在下一步单独关闭。",
                color = TextGray,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
