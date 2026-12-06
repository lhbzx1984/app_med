package com.medreminder.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 添加或修改一条药品
@Composable
fun MedicineDialog(initial: Medicine?, onSave: (Medicine) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var dose by remember { mutableStateOf(initial?.dose ?: "") }
    var times by remember { mutableStateOf(initial?.timesPerDay ?: 3) }
    var timing by remember { mutableStateOf(initial?.timing ?: "饭后") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加药品" else "修改药品") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AppTextField(name, "药品名称", { name = it })
                Column(Modifier.padding(top = 12.dp)) {
                    AppTextField(dose, "每次用量（如 0.5g、1片）", { dose = it })
                }
                Text("每日次数", fontSize = 14.sp, color = TextGray, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { n -> ChoiceChip("${n}次", times == n) { times = n } }
                }
                Text("服用时间", fontSize = 14.sp, color = TextGray, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("饭前", "饭后", "随餐").forEach { t -> ChoiceChip(t, timing == t) { timing = t } }
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("睡前", "空腹").forEach { t -> ChoiceChip(t, timing == t) { timing = t } }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(Medicine(name.trim(), dose.trim(), times, timing)) },
                enabled = name.isNotBlank()
            ) { Text("保存", color = if (name.isNotBlank()) Teal else TextGray) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = TextGray) } }
    )
}
