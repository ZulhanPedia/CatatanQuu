package com.zulhanpedia.catatan.quu.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.zulhanpedia.catatan.quu.data.local.NoteEntity

object ShareHelper {

    fun buildShareText(note: NoteEntity): String {
        val sb = StringBuilder()
        sb.appendLine(note.title)
        sb.appendLine("Tanggal: ${DateHelper.formatFull(note.day, note.month, note.year)}")
        sb.appendLine("Kategori: ${note.category}")
        if (note.tags.isNotBlank()) {
            sb.appendLine("Tag: ${note.tags}")
        }
        sb.appendLine("------------------------")
        if (note.isChecklist) {
            note.getChecklistItems().forEach { item ->
                val mark = if (item.checked) "[x]" else "[ ]"
                val d = item.formattedDate()
                if (d != null) {
                    sb.appendLine("$mark $d — ${item.text}")
                } else {
                    sb.appendLine("$mark ${item.text}")
                }
            }
        } else {
            sb.appendLine(note.content)
        }
        sb.appendLine()
        sb.append("— CatatanQuu")
        return sb.toString()
    }

    fun copyToClipboard(context: Context, note: NoteEntity) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("CatatanQuu", buildShareText(note))
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Catatan disalin ke clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareNote(context: Context, note: NoteEntity) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, buildShareText(note))
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan catatan lewat...")
        context.startActivity(chooser)
    }
}
