package com.zulhanpedia.catatan.quu.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zulhanpedia.catatan.quu.data.model.ChecklistItem

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val content: String = "",
    val day: Int,
    val month: Int, // 1..12
    val year: Int,
    val category: String,
    val colorHex: String,
    val tags: String = "",
    val isChecklist: Boolean = false,
    val checklistJson: String = "[]",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun getChecklistItems(): List<ChecklistItem> {
        return try {
            val type = object : TypeToken<List<ChecklistItem>>() {}.type
            Gson().fromJson<List<ChecklistItem>>(checklistJson, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getSummaryText(): String {
        return if (isChecklist) {
            val items = getChecklistItems()
            if (items.isEmpty()) "Daftar centang kosong"
            else {
                val done = items.count { it.checked }
                val preview = items.take(2).joinToString(", ") { item ->
                    val d = item.formattedDate()
                    if (d != null) "$d: ${item.text}" else item.text
                }
                "$done/${items.size} selesai · $preview"
            }
        } else {
            content.trim().ifEmpty { "Tidak ada isi catatan" }
        }
    }

    fun getWidgetBodyText(): String {
        return if (isChecklist) {
            val items = getChecklistItems()
            if (items.isEmpty()) "Daftar centang masih kosong."
            else {
                items.joinToString("\n") { item ->
                    val box = if (item.checked) "☑" else "☐"
                    val d = item.formattedDate()
                    if (d != null) "$box $d — ${item.text}" else "$box ${item.text}"
                }
            }
        } else {
            content.trim().ifEmpty { "Belum ada isi. Ketuk Edit untuk menulis." }
        }
    }
}
