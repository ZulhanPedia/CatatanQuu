package com.zulhanpedia.catatan.quu.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateHelper {
    val MONTHS_ID = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    val MONTHS_SHORT_ID = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    fun todayTriple(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance()
        return Triple(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    fun isValidDate(day: Int, month: Int, year: Int): Boolean {
        if (year !in 1970..2100) return false
        if (month !in 1..12) return false
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return try {
            cal.time
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatFull(day: Int, month: Int, year: Int): String {
        val m = MONTHS_ID.getOrElse(month - 1) { "Jan" }
        return "$day $m $year"
    }

    fun formatShort(day: Int, month: Int, year: Int): String {
        val m = MONTHS_SHORT_ID.getOrElse(month - 1) { "Jan" }
        return "%02d %s %d".format(day, m, year)
    }

    fun formatTodayHeader(): String {
        val fmt = SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID"))
        return fmt.format(Date())
    }

    fun formatNowTimestamp(): String {
        val fmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("id", "ID"))
        return fmt.format(Date())
    }
}
