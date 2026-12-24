package com.zulhanpedia.catatan.quu.data.model

import com.zulhanpedia.catatan.quu.util.DateHelper

data class ChecklistItem(
    val text: String,
    val checked: Boolean = false,
    val day: Int? = null,
    val month: Int? = null, // 1..12
    val year: Int? = null
) {
    fun formattedDate(): String? {
        val d = day ?: return null
        val m = month ?: return null
        val y = year ?: return null
        return DateHelper.formatShort(d, m, y)
    }
}
