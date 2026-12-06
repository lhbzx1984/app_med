package com.medreminder.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun RegisterScreen(store: Store, onBack: (() -> Unit)?, onNext: () -> Unit) {
    val saved = remember { store.profile }
    var name by remember { mutableStateOf(saved?.name ?: "") }
    var age by remember { mutableStateOf(saved?.age?.toString() ?: "") }
    var gender by remember { mutableStateOf(saved?.gender ?: "") }
    var phone by remember { mutableStateOf(saved?.phone ?: "") }

    val ageNum = age.toIntOrNull()
    val valid = name.isNotBlank() && ageNum != null && ageNum in 1..120 &&
        gender.isNotEmpty() && (phone.isEmpty() || phone.length == 11)

    ScreenFrame(
        title = "欢迎使用按时吃药",
        subtitle = "先填写基本信息，下一步上传处方，系统会自动识别药品。",
        step = 1,
        onBack = onBack,
        bottom = {
            PrimaryButton("注册并进入", enabled = valid) {
                store.saveProfile(Profile(name.trim(), ageNum ?: 0, gender, phone))
                onNext()
            }
        }
    ) {
        AppTextField(name, "姓名", { name = it.take(20) })
        Spacer(Modifier.height(16.dp))
        AppTextField(age, "年龄", { age = it.filter(Char::isDigit).take(3) }, KeyboardType.Number)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceChip("男", gender == "男") { gender = "男" }
            ChoiceChip("女", gender == "女") { gender = "女" }
        }
        Spacer(Modifier.height(16.dp))
        AppTextField(
            phone,
            "手机号（选填，11 位）",
            { phone = it.filter(Char::isDigit).take(11) },
            KeyboardType.Phone
        )
    }
}
