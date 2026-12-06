package com.medreminder.app

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 离线识别图片中的文字。中文识别模型已随 APK 打包，识别时不联网。 */
suspend fun recognizeText(context: Context, uri: Uri): String {
    val image = InputImage.fromFilePath(context, uri)
    val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    try {
        return suspendCancellableCoroutine<String> { cont ->
            recognizer.process(image)
                .addOnSuccessListener { cont.resume(it.text) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
    } finally {
        recognizer.close()
    }
}

private val DRUG_SUFFIXES = listOf(
    "胶囊", "颗粒", "口服液", "糖浆", "合剂", "混悬液", "冲剂",
    "软膏", "乳膏", "滴剂", "喷雾剂", "片", "丸", "散"
)
private val LEADING_NO = Regex("^\\s*(?:[(（]?\\d{1,2}[.、)）:：]|[①-⑩])\\s*")
private val NAME_TOKEN = Regex("^[\\u4e00-\\u9fa5A-Za-z·\\-（）()]+")

private val TIMES_A = Regex("(?:每日|每天|[1一]日|日)\\s*([1-4一二两三四])\\s*次")
private val TIMES_B = Regex("([1-4一二两三四])\\s*次\\s*[/每]\\s*[日天]")
private val TIMES_EN = Regex("(?<![A-Za-z])(qd|bid|tid|qid)(?![A-Za-z])", RegexOption.IGNORE_CASE)

private val DOSE_PER = Regex(
    "(?:每次|一次|单次)\\s*([0-9]+(?:\\.[0-9]+)?|[一二两三四五六七八九十半]+)\\s*" +
        "(mg|ml|ug|μg|g|毫克|毫升|克|片|粒|袋|支|丸|包|滴|勺)",
    RegexOption.IGNORE_CASE
)
private val DOSE_STRENGTH = Regex(
    "[0-9]+(?:\\.[0-9]+)?\\s*(?:mg|ml|ug|μg|g|毫克|毫升|克)",
    RegexOption.IGNORE_CASE
)

private val CN_NUM = mapOf('一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4)

private fun toInt(s: String): Int = s.toIntOrNull() ?: CN_NUM[s.first()] ?: 3

/** 一行文字开头若是"某某片/胶囊/颗粒…"，就当作药名行，返回药名。 */
private fun drugName(line: String): String? {
    val body = line.replace(LEADING_NO, "")
    val token = NAME_TOKEN.find(body)?.value ?: return null
    val end = DRUG_SUFFIXES.maxOf { s ->
        val i = token.lastIndexOf(s)
        if (i < 0) -1 else i + s.length
    }
    if (end < 2) return null
    val name = token.substring(0, end)
    return if (name in DRUG_SUFFIXES) null else name
}

private fun frequency(text: String): Int {
    TIMES_A.find(text)?.let { return toInt(it.groupValues[1]).coerceIn(1, 3) }
    TIMES_B.find(text)?.let { return toInt(it.groupValues[1]).coerceIn(1, 3) }
    TIMES_EN.find(text)?.let {
        return when (it.value.lowercase()) {
            "qd" -> 1
            "bid" -> 2
            else -> 3
        }
    }
    return if (text.contains("早晚")) 2 else 3
}

private fun timing(text: String): String = when {
    text.contains("饭前") || text.contains("餐前") -> "饭前"
    text.contains("睡前") -> "睡前"
    text.contains("饭中") || text.contains("餐中") || text.contains("随餐") -> "饭中"
    else -> "饭后"
}

private fun dose(firstLine: String, block: String): String {
    DOSE_PER.find(block)?.let { return "每次" + it.groupValues[1] + it.groupValues[2] }
    return DOSE_STRENGTH.find(firstLine)?.value?.replace(" ", "") ?: ""
}

/** 把识别出的处方文字拆成药品列表。识别不准的地方由用户在界面上手动修改。 */
fun parsePrescription(text: String): List<Medicine> {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val starts = lines.indices.filter { drugName(lines[it]) != null }
    val result = mutableListOf<Medicine>()
    starts.forEachIndexed { i, start ->
        val name = drugName(lines[start]) ?: return@forEachIndexed
        val next = if (i + 1 < starts.size) starts[i + 1] else lines.size
        val end = minOf(next, start + 4)
        val block = lines.subList(start, end).joinToString(" ")
        result.add(
            Medicine(
                name = name,
                dose = dose(lines[start], block),
                timesPerDay = frequency(block),
                timing = timing(block)
            )
        )
    }
    return result.distinctBy { it.name }
}
