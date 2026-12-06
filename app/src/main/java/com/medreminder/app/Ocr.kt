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

// 常见剂型后缀，按长度从长到短匹配，避免"片"抢先吃掉"缓释片"
private val SUFFIXES = listOf(
    "注射液", "口服液", "口服溶液", "混悬液", "滴眼液", "滴鼻液", "滴耳液",
    "喷雾剂", "气雾剂", "吸入剂", "洗剂", "灌肠液",
    "缓释胶囊", "肠溶胶囊", "软胶囊", "咀嚼片", "分散片", "缓释片", "控释片",
    "肠溶片", "泡腾片", "口崩片", "含片", "滴丸", "胶浆",
    "胶囊", "颗粒", "糖浆", "合剂", "冲剂", "滴剂", "软膏", "乳膏",
    "凝胶", "贴剂", "栓剂", "搽剂", "酊剂", "溶液",
    "片", "丸", "散", "贴", "栓", "酊"
)
private val SUFFIX_REGEX = Regex(SUFFIXES.sortedByDescending { it.length }.joinToString("|"))

// 表头、栏目名，识别到这些词就说明不是药名
private val JUNK_WORDS = listOf(
    "用法", "用量", "数量", "金额", "规格", "单价", "合计", "备注", "医师", "医生",
    "审核", "调配", "核对", "日期", "姓名", "性别", "年龄", "科室", "诊断", "费别",
    "自费", "医保", "医院", "处方", "项目", "名称", "编号", "床号", "住院号", "门诊号",
    "剂型", "疗程", "嘱托", "签名", "盖章", "有效期", "批次"
)

private fun isNameChar(c: Char): Boolean =
    c in '\u4e00'..'\u9fa5' || c.isLetterOrDigit() || c == '·' || c == '-'

// 全角转半角；只在"相邻单字"之间合并 OCR 插入的空格（如 阿 莫 西 林），
// 避免把"维生素C片 每次1片"粘成一条
private fun normalize(text: String): String {
    val sb = StringBuilder(text.length)
    for (raw in text) {
        val ch = when (raw) {
            in '\uFF01'..'\uFF5E' -> (raw.code - 0xFEE0).toChar()
            '\u3000', '\u00A0' -> ' '
            else -> raw
        }
        sb.append(ch)
    }
    return sb.toString().lines().joinToString("\n") { mergeSpacedChars(it) }
}

// 用药说明类词，出现在"药名"里说明这段不是药名
private val NO_NAME_WORDS = listOf(
    "每次", "每日", "每天", "一次", "单次", "口服", "静滴", "静注", "肌注",
    "皮下", "外用", "饭前", "饭后", "餐前", "餐后", "睡前", "空腹"
)

private fun isPureCjk(s: String): Boolean =
    s.isNotEmpty() && s.all { it in '\u4e00'..'\u9fa5' }

private fun mergeSpacedChars(line: String): String {
    val tokens = line.split(' ', '\t').filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return ""
    val out = mutableListOf<String>()
    var i = 0
    while (i < tokens.size) {
        // 连续 3 个以上的短汉字片段，认为是 OCR 把药名拆开了
        var j = i
        while (j < tokens.size && isPureCjk(tokens[j]) && tokens[j].length <= 2) j++
        if (j - i >= 3) {
            out.add(tokens.subList(i, j).joinToString(""))
            i = j
        } else {
            out.add(tokens[i])
            i++
        }
    }
    return out.joinToString(" ")
}

private val LEAD_LABEL = Regex("^(?:Rp\\.?|处方|药品名称|名称|项目名称)[:：]?\\s*", RegexOption.IGNORE_CASE)
// 行首序号：1. / 1、/ 1) / (1) / ① / "1 药名"；0.9% 这种浓度不剥离
private val LEAD_NUM = Regex(
    "^(?:[（(]\\d{1,2}[）)]|\\d{1,2}[.、)）:：](?!\\d)|[①-⑳]|\\d{1,2}\\s+(?=[\\u4e00-\\u9fa5]))\\s*"
)

private fun stripLead(line: String): String {
    var s = line.replace(LEAD_LABEL, "").trim()
    repeat(2) { s = s.replace(LEAD_NUM, "").trim() }
    return s
}

private data class Hit(val name: String, val start: Int, val end: Int)

/** 在一行里找出所有"药名+剂型后缀"，药名可以在行的任意位置。 */
private fun findHits(line: String): List<Hit> {
    val hits = mutableListOf<Hit>()
    var from = 0
    while (from < line.length) {
        val m = SUFFIX_REGEX.find(line, from) ?: break
        val suffixEnd = m.range.last + 1
        var start = m.range.first
        while (start > 0 && isNameChar(line[start - 1]) && suffixEnd - start < 26) start--
        from = suffixEnd

        var body = line.substring(start, suffixEnd)
        var nameStart = start
        // 去掉药名前的浓度/剂量，如 0.9%氯化钠注射液 里的 0.9%
        while (body.isNotEmpty() && (body[0].isDigit() || body[0] == '.' || body[0] == '%')) {
            body = body.substring(1)
            nameStart++
        }
        // 去掉剂量单位粘连的字母，如 0.5g阿莫西林 里的 g
        Regex("^[A-Za-z]{1,3}(?=[\\u4e00-\\u9fa5])").find(body)?.let {
            body = body.substring(it.value.length)
            nameStart += it.value.length
        }
        while (body.isNotEmpty() && (body.last() == ' ' || body.last() == '·' || body.last() == '-')) {
            body = body.dropLast(1)
        }
        if (body.length < 2 || body.length > 24) continue
        if (SUFFIXES.any { body == it }) continue
        if (JUNK_WORDS.any { body.contains(it) }) continue
        if (NO_NAME_WORDS.any { body.contains(it) }) continue
        hits.add(Hit(body, nameStart, nameStart + body.length))
    }
    return hits
}

// 没有剂型后缀的兜底：行首 2-12 个汉字 + 后面确实有剂量，才当药名
private val HEAD = Regex("^[\\u4e00-\\u9fa5]{2,12}")
private val STRENGTH = Regex(
    "[0-9]+(?:\\.[0-9]+)?\\s*(?:mg|ml|g|μg|ug|片|粒|袋|支|丸|包|滴|iu|万单位)",
    RegexOption.IGNORE_CASE
)

private fun looseName(line: String): String? {
    val head = HEAD.find(line)?.value ?: return null
    if (JUNK_WORDS.any { head.contains(it) }) return null
    if (NO_NAME_WORDS.any { head.contains(it) }) return null
    val rest = line.substring(head.length)
    return if (STRENGTH.containsMatchIn(rest)) head else null
}

// 把紧跟其后的非药品行并入当前药品的用法上下文
private fun collect(lines: List<String>, index: Int, maxNext: Int): String {
    val sb = StringBuilder()
    var j = index + 1
    while (j < lines.size && j <= index + maxNext && findHits(lines[j]).isEmpty()) {
        sb.append(' ').append(lines[j])
        j++
    }
    return sb.toString().trim()
}

private val DOSE_PER = Regex(
    "(?:每次|一次|单次)\\s*([0-9]+(?:\\.[0-9]+)?|[一二两三四五六七八九十半]+)\\s*" +
        "(mg|ml|g|μg|ug|毫克|毫升|克|片|粒|袋|支|丸|包|滴|勺)",
    RegexOption.IGNORE_CASE
)
private val DOSE_SLASH = Regex(
    "([0-9]+(?:\\.[0-9]+)?|[一二两三四五六七八九十半]+)\\s*" +
        "(mg|ml|g|μg|ug|毫克|毫升|克|片|粒|袋|支|丸|包|滴|勺)\\s*/\\s*次",
    RegexOption.IGNORE_CASE
)
private val DOSE_STRENGTH = Regex(
    "[0-9]+(?:\\.[0-9]+)?\\s*(?:mg|ml|μg|ug|g|毫克|毫升|克)",
    RegexOption.IGNORE_CASE
)

private fun dose(ctx: String): String {
    DOSE_PER.find(ctx)?.let { return "每次" + it.groupValues[1] + it.groupValues[2] }
    DOSE_SLASH.find(ctx)?.let { return "每次" + it.groupValues[1] + it.groupValues[2] }
    return DOSE_STRENGTH.find(ctx)?.value?.replace(" ", "") ?: ""
}

private val TIMES_A = Regex("(?:每日|每天|[1一]日|日)\\s*([1-4一二两三四])\\s*次")
private val TIMES_B = Regex("([1-4一二两三四])\\s*次\\s*[/每]\\s*(?:日|天)")
private val TIMES_EN = Regex(
    "(?<![A-Za-z])(qd|bid|tid|qid|qn|q8h|q12h)(?![A-Za-z])",
    RegexOption.IGNORE_CASE
)
private val CN_NUM = mapOf('一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4)

private fun toInt(s: String): Int = s.toIntOrNull() ?: CN_NUM[s.first()] ?: 3

private fun frequency(ctx: String): Int {
    TIMES_A.find(ctx)?.let { return toInt(it.groupValues[1]).coerceIn(1, 3) }
    TIMES_B.find(ctx)?.let { return toInt(it.groupValues[1]).coerceIn(1, 3) }
    TIMES_EN.find(ctx)?.let {
        return when (it.value.lowercase()) {
            "qd", "qn" -> 1
            "bid", "q12h" -> 2
            else -> 3
        }
    }
    val morning = Regex("早\\s*[0-9一二两]").containsMatchIn(ctx)
    val noon = Regex("中\\s*[0-9一二两]").containsMatchIn(ctx)
    val evening = Regex("晚\\s*[0-9一二两]").containsMatchIn(ctx)
    if (morning && noon && evening) return 3
    if (morning && evening) return 2
    if (ctx.contains("早中晚") || ctx.contains("三餐")) return 3
    if (ctx.contains("早晚")) return 2
    return 3
}

private fun timing(ctx: String): String = when {
    ctx.contains("空腹") -> "空腹"
    ctx.contains("睡前") || ctx.contains("临睡") -> "睡前"
    ctx.contains("饭中") || ctx.contains("餐中") || ctx.contains("随餐") -> "随餐"
    ctx.contains("饭前") || ctx.contains("餐前") -> "饭前"
    else -> "饭后"
}

/** 把识别出的处方文字拆成药品列表。识别不准的地方由用户在界面上手动修改。 */
fun parsePrescription(text: String): List<Medicine> {
    val lines = normalize(text).lines()
        .map { stripLead(it.trim()) }
        .filter { it.isNotEmpty() }

    val items = mutableListOf<Medicine>()
    lines.forEachIndexed { index, line ->
        val hits = findHits(line)
        if (hits.isEmpty()) {
            val name = looseName(line) ?: return@forEachIndexed
            val ctx = (line + " " + collect(lines, index, 3)).trim()
            items.add(Medicine(name, dose(ctx), frequency(ctx), timing(ctx)))
            return@forEachIndexed
        }
        hits.forEach { hit ->
            val ctx = (line.substring(hit.end) + " " + collect(lines, index, 3)).trim()
            items.add(Medicine(hit.name, dose(ctx), frequency(ctx), timing(ctx)))
        }
    }
    return items.distinctBy { it.name }
}
