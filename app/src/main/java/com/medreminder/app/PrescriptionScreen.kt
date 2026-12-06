package com.medreminder.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun newPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "images").apply { mkdirs() }
    val file = File(dir, "rx_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun PrescriptionScreen(store: Store, onBack: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val medicines = remember { mutableStateListOf<Medicine>().apply { addAll(store.medicines) } }
    var thumb by remember { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf(-1) }
    var editing by remember { mutableStateOf<Medicine?>(null) }
    var rawText by remember { mutableStateOf("") }
    var showRaw by remember { mutableStateOf(false) }

    fun recognize(uri: Uri) {
        scope.launch {
            busy = true
            error = null
            rawText = ""
            try {
                val text = recognizeText(context, uri)
                rawText = text
                thumb = loadThumb(context, uri)
                val parsed = parsePrescription(text)
                if (parsed.isEmpty()) {
                    error = "没有识别出药品，请换一张更清晰的处方照片，或手动添加。"
                } else {
                    medicines.clear()
                    medicines.addAll(parsed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "识别失败，请重试或手动添加药品。"
            } finally {
                busy = false
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        if (ok && uri != null) recognize(uri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) recognize(uri)
    }

    ScreenFrame(
        title = "上传处方",
        subtitle = "拍照或从相册选择处方照片，自动识别药品信息，识别后可手动核对修改。",
        step = 2,
        onBack = onBack,
        bottom = {
            PrimaryButton("确认并继续", enabled = medicines.isNotEmpty() && !busy) {
                store.medicines = medicines.toList()
                onNext()
            }
        }
    ) {
        SoftCard {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = "处方预览",
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.height(12.dp))
            } else {
                Column(
                    Modifier.fillMaxWidth().height(140.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("处方照片", color = TextGray, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("铺平、光线充足、整张处方入镜", color = TextGray, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("拍照识别", Modifier.weight(1f)) {
                    val uri = newPhotoUri(context)
                    pendingUri = uri
                    camera.launch(uri)
                }
                SecondaryButton("从相册选择", Modifier.weight(1f)) { gallery.launch("image/*") }
            }
            if (busy) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Teal)
                    Spacer(Modifier.size(10.dp))
                    Text("正在识别处方…", color = Teal, fontSize = 14.sp)
                }
            }
            error?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(msg, color = Danger, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WarnBg)
                .padding(14.dp)
        ) {
            Text("请核对识别结果", color = WarnText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "识别结果仅供参考，请按医生处方核对药品名称、用量与服用时间。",
                color = WarnText,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        if (rawText.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                if (showRaw) "收起识别原文 ▴" else "查看识别原文 ▾",
                color = Teal,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showRaw = !showRaw }
                    .padding(vertical = 6.dp)
            )
            if (showRaw) {
                Spacer(Modifier.height(6.dp))
                SoftCard { Text(rawText, color = TextGray, fontSize = 13.sp, lineHeight = 19.sp) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("药品清单", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextDark)
            Spacer(Modifier.weight(1f))
            Text(
                "＋ 手动添加",
                color = Teal,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { editing = null; editIndex = -1; showDialog = true }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        if (medicines.isEmpty()) {
            SoftCard {
                Text(
                    "尚未添加药品。可上传处方自动识别，也可以点右上角手动添加。",
                    color = TextGray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        } else {
            medicines.forEachIndexed { index, m ->
                SoftCard(Modifier.padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${m.dose.ifBlank { "用量未填" }} · 每日 ${m.timesPerDay} 次 · ${m.timing}",
                                color = TextGray,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            "修改",
                            color = Teal,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { editing = m; editIndex = index; showDialog = true }
                                .padding(8.dp)
                        )
                        Text(
                            "删除",
                            color = Danger,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { medicines.removeAt(index) }
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        MedicineDialog(
            initial = editing,
            onSave = { saved ->
                if (editIndex in medicines.indices) medicines[editIndex] = saved else medicines.add(saved)
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }
}
