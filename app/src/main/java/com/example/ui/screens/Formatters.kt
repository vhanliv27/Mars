package com.example.ui.screens

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {

    private val idLocale = Locale("id", "ID")

    fun compactRupiah(value: Double): String {
        if (value == 0.0) return "Rp0"
        val a = abs(value)
        return when {
            a >= 1_000_000_000.0 -> String.format(idLocale, "Rp%.2f M", value / 1_000_000_000.0)
            a >= 1_000_000.0 -> String.format(idLocale, "Rp%.1f jt", value / 1_000_000.0)
            a >= 1_000.0 -> String.format(idLocale, "Rp%.0f rb", value / 1_000.0)
            else -> "Rp" + NumberFormat.getNumberInstance(idLocale).format(value.toLong())
        }
    }

    fun spacedNumber(value: Long): String {
        val raw = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in raw.length - 1 downTo 0) {
            sb.append(raw[i])
            count++
            if (count % 3 == 0 && i > 0 && raw[i - 1] != '-') {
                sb.append(' ')
            }
        }
        return sb.reverse().toString()
    }

    fun percent(value: Double): String = String.format(idLocale, "%.1f%%", value)

    fun timeAgoOrClock(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Belum sinkron"
        val diff = System.currentTimeMillis() - timestampMs
        return when {
            diff < 60_000L -> "Baru saja"
            diff < 3_600_000L -> "${diff / 60_000L} mnt lalu"
            diff < 86_400_000L -> SimpleDateFormat("HH:mm", idLocale).format(Date(timestampMs))
            else -> SimpleDateFormat("dd MMM HH:mm", idLocale).format(Date(timestampMs))
        }
    }
}
