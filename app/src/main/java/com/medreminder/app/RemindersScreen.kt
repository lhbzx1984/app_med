package com.medreminder.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@Composable
fun RemindersScreen(
    store: Store,
    done: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onEditMedicines: () -> Unit,
    onEditMeals: () -> Unit
) {
    val context = LocalContext.current
    val medicines = remember { store.medicines }
    var enabled by remember {
        mutableStateOf(Meal.values().associateWith { store.reminderEnabled(it) })
    }
    var notifyOk by remember { mutableStateOf(Notifier.canNotify(context)) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifyOk = Notifier.canNotify(context)
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun finish() {
        Notifier.ensureChannel(context)
        store.setupDone = true
        AlarmScheduler.rescheduleAll(context)
        onFinish()
    }

    ScreenFrame(
        title = if (done) "提醒设置" else "开启提醒",
        subtitle = if (done) "可随时调整提醒开关，修改后请保存。" else "确认三餐提醒时间，到点会收到通知。",
        step = if (done) null else 4,
        onBack = if (done) null else onBack,
        bottom = {
            PrimaryButton(if (done) "保存设置" else "完成设置") { finish() }
        }
    ) {
        Meal.values().forEach { meal ->
            SoftCard(Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(meal.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            formatMinutes(store.mealMinutes(meal)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Teal
                        )
                    }
                    Switch(
                        checked = enabled[meal] == true,
                        onCheckedChange = { on ->
                            enabled = enabled + (meal to on)
                            store.setReminderEnabled(meal, on)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Teal,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = LineGray
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (enabled[meal] == true) {
                    val names = medicines.filter { it.takenAt(meal) }.map { it.name }
                    Text(
                        if (names.isEmpty()) "暂无需服用的药品" else "本次：${names.joinToString("、")}",
                        color = TextGray,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                } else {
                    Text("已关闭提醒", color = TextGray, fontSize = 13.sp)
                }
            }
        }

        if (!notifyOk) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WarnBg)
                    .padding(14.dp)
            ) {
                Text("通知未开启", color = WarnText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "手机未允许本应用发送通知，到点将收不到提醒。",
                    color = WarnText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Text(
                    "去开启",
                    color = WarnText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                        .padding(top = 8.dp, bottom = 2.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        if (done) {
            SoftCard {
                Text("调整内容", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("修改药品", Modifier.weight(1f)) { onEditMedicines() }
                    SecondaryButton("修改三餐时间", Modifier.weight(1f)) { onEditMeals() }
                }
            }
        } else {
            Text(
                "提醒会每天重复，即使应用未打开也会准时发出。",
                color = TextGray,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
