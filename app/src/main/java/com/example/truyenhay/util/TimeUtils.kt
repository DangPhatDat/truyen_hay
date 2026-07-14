package com.example.truyenhay.util

import java.text.SimpleDateFormat
import java.util.*

object TimeUtils {
    fun formatRelativeTime(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp

        return when {
            diff < 60_000 -> "Vừa xong"
            diff < 3600_000 -> "${diff / 60_000} phút trước"
            diff < 86400_000 -> "${diff / 3600_000} giờ trước"
            diff < 604800_000 -> "${diff / 86400_000} ngày trước"
            else -> {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))
                sdf.format(Date(timestamp))
            }
        }
    }

    fun formatDateTime(value: Any?): String {
        return try {
            val date = when (value) {
                is com.google.firebase.Timestamp -> value.toDate()
                is java.util.Date -> value
                is Long -> java.util.Date(value)
                else -> null
            }

            if (date == null) return ""

            val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN"))
            formatter.format(date)
        } catch (e: Exception) {
            ""
        }
    }
}
