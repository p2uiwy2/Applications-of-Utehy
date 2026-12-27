package com.example.myapplication

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ExamItem(
    val id: String = UUID.randomUUID().toString(),
    val subjectName: String,
    val examDate: String,
    val examTime: String,
    val room: String,
    val examType: String = "Cuối kỳ",
    val isManual: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("subjectName", subjectName)
        put("examDate", examDate)
        put("examTime", examTime)
        put("room", room)
        put("examType", examType)
        put("isManual", isManual)
    }

    companion object {
        fun fromJson(o: JSONObject): ExamItem = ExamItem(
            id = o.optString("id").ifEmpty { UUID.randomUUID().toString() },
            subjectName = o.optString("subjectName"),
            examDate = o.optString("examDate"),
            examTime = o.optString("examTime"),
            room = o.optString("room"),
            examType = o.optString("examType", "Cuối kỳ"),
            isManual = o.optBoolean("isManual", false)
        )

        fun listToJsonString(items: List<ExamItem>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): MutableList<ExamItem> {
            val out = mutableListOf<ExamItem>()
            if (raw.isNullOrBlank()) return out
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    out.add(fromJson(arr.getJSONObject(i)))
                }
            } catch (_: Exception) {
            }
            return out
        }

        fun portalId(date: String, time: String, subject: String): String {
            val norm = "${date.trim()}|${time.trim()}|${subject.trim()}".lowercase()
            return "portal_${norm.hashCode()}"
        }
    }
}

data class GradeItem(
    val ky: String,
    val credits: String,
    val componentScore: String,
    val subjectName: String,
    val examScore: String,
    val finalScore: String,
    val letterGrade: String,
    val requiresEvaluation: Boolean = false,
    val evaluationUrl: String = ""
)

data class TeacherEntry(
    val teacherName: String,
    val subjectName: String,
    val phone: String = ""
)
