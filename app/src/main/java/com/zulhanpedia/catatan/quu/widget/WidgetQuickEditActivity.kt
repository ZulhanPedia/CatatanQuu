package com.zulhanpedia.catatan.quu.widget

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.gson.Gson
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.data.local.NoteEntity
import com.zulhanpedia.catatan.quu.data.model.ChecklistItem
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs
import com.zulhanpedia.catatan.quu.databinding.ActivityWidgetQuickEditBinding
import com.zulhanpedia.catatan.quu.ui.editor.ChecklistAdapter
import com.zulhanpedia.catatan.quu.ui.editor.NoteEditorActivity
import com.zulhanpedia.catatan.quu.util.DateHelper
import kotlinx.coroutines.launch

class WidgetQuickEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetQuickEditBinding
    private lateinit var db: CatatanDatabase
    private lateinit var prefs: AppPrefs
    private lateinit var checklistAdapter: ChecklistAdapter

    private var noteId: Long = 0L
    private var isPinned: Boolean = false
    private var isChecklistMode: Boolean = false
    private var existingCreatedAt: Long = System.currentTimeMillis()
    private val checklistItems = mutableListOf<ChecklistItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWidgetQuickEditBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = CatatanDatabase.getInstance(this)
        prefs = AppPrefs(this)
        noteId = intent.getLongExtra(EXTRA_NOTE_ID, 0L)

        setupMonthSpinner()
        setupChecklist()
        setupDefaultDate()
        setupListeners()

        if (noteId > 0L) {
            binding.tvOverlayTitle.text = "Edit Cepat"
            loadNote(noteId)
        } else {
            binding.tvOverlayTitle.text = "Catat Cepat"
        }
    }

    private fun setupMonthSpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            DateHelper.MONTHS_ID
        )
        binding.spinnerOverlayMonth.adapter = adapter
    }

    private fun setupDefaultDate() {
        val (d, m, y) = DateHelper.todayTriple()
        binding.etOverlayDay.setText(d.toString())
        binding.spinnerOverlayMonth.setSelection(m - 1)
        binding.etOverlayYear.setText(y.toString())
    }

    private fun setupChecklist() {
        checklistAdapter = ChecklistAdapter(checklistItems) { currentDate() }
        binding.rvOverlayChecklist.layoutManager = LinearLayoutManager(this)
        binding.rvOverlayChecklist.itemAnimator = null
        binding.rvOverlayChecklist.adapter = checklistAdapter
    }

    private fun currentDate(): Triple<Int, Int, Int> {
        val today = DateHelper.todayTriple()
        val d = binding.etOverlayDay.text.toString().toIntOrNull() ?: today.first
        val m = (binding.spinnerOverlayMonth.selectedItemPosition + 1).coerceIn(1, 12)
        val y = binding.etOverlayYear.text.toString().toIntOrNull() ?: today.third
        return Triple(d, m, y)
    }

    private fun setupListeners() {
        // Ketuk area gelap di luar kartu untuk menutup overlay
        binding.overlayBackdrop.setOnClickListener { finish() }
        binding.btnOverlayCancel.setOnClickListener { finish() }

        binding.btnOpenFullApp.setOnClickListener {
            val intent = Intent(this, NoteEditorActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (noteId > 0L) putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId)
            }
            startActivity(intent)
            finish()
        }

        binding.btnOverlayToggleChecklist.setOnClickListener {
            if (!isChecklistMode) {
                val (d, m, y) = currentDate()
                val rawLines = binding.etOverlayContent.text.toString()
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                checklistItems.clear()
                if (rawLines.isNotEmpty()) {
                    rawLines.forEach { line ->
                        checklistItems.add(ChecklistItem(text = line, checked = false, day = d, month = m, year = y))
                    }
                } else {
                    checklistItems.add(ChecklistItem(text = "", checked = false, day = d, month = m, year = y))
                }
                checklistAdapter.notifyDataSetChanged()
                setChecklistMode(true)
            } else {
                val mergedText = checklistItems
                    .filter { it.text.isNotBlank() }
                    .joinToString("\n") { it.text.trim() }
                binding.etOverlayContent.setText(mergedText)
                setChecklistMode(false)
            }
        }

        binding.btnOverlayAddItem.setOnClickListener {
            val newIndex = checklistAdapter.addEmptyItem()
            binding.rvOverlayChecklist.post {
                if (newIndex >= 0 && newIndex < checklistItems.size) {
                    binding.rvOverlayChecklist.scrollToPosition(newIndex)
                }
            }
        }

        binding.btnOverlaySave.setOnClickListener { saveQuickNote() }
    }

    private fun setChecklistMode(enabled: Boolean) {
        isChecklistMode = enabled
        binding.etOverlayContent.visibility = if (enabled) View.GONE else View.VISIBLE
        binding.layoutOverlayChecklist.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.btnOverlayToggleChecklist.text = if (enabled) "Teks" else "☑ Daftar"
    }

    private fun loadNote(id: Long) {
        lifecycleScope.launch {
            val note = db.noteDao().getNoteById(id) ?: return@launch
            existingCreatedAt = note.createdAt
            isPinned = note.isPinned

            binding.etOverlayTitle.setText(note.title)
            binding.etOverlayContent.setText(note.content)
            binding.etOverlayDay.setText(note.day.toString())
            binding.spinnerOverlayMonth.setSelection((note.month - 1).coerceIn(0, 11))
            binding.etOverlayYear.setText(note.year.toString())

            checklistItems.clear()
            checklistItems.addAll(note.getChecklistItems())
            checklistAdapter.notifyDataSetChanged()
            setChecklistMode(note.isChecklist)
        }
    }

    private fun saveQuickNote() {
        val title = binding.etOverlayTitle.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, "Tulis judul catatan dulu.", Toast.LENGTH_SHORT).show()
            return
        }
        val d = binding.etOverlayDay.text.toString().trim().toIntOrNull()
        val m = binding.spinnerOverlayMonth.selectedItemPosition + 1
        val y = binding.etOverlayYear.text.toString().trim().toIntOrNull()

        if (d == null || y == null || !DateHelper.isValidDate(d, m, y)) {
            Toast.makeText(this, "Tanggal tidak sesuai. Periksa lagi ya.", Toast.LENGTH_SHORT).show()
            return
        }

        val cleanItems = checklistAdapter.getCleanItems()
        val entity = NoteEntity(
            id = noteId,
            title = title,
            content = binding.etOverlayContent.text.toString().trim(),
            day = d,
            month = m,
            year = y,
            category = "Umum",
            colorHex = "#2563EB",
            tags = "",
            isChecklist = isChecklistMode,
            checklistJson = Gson().toJson(cleanItems),
            isPinned = isPinned,
            createdAt = existingCreatedAt,
            updatedAt = System.currentTimeMillis()
        )

        lifecycleScope.launch {
            val savedId = db.noteDao().upsert(entity)
            // Tampilkan catatan yang baru disimpan/diedit langsung di Widget
            prefs.widgetNoteId = if (noteId > 0L) noteId else savedId
            CatatanWidgetHelper.requestRefresh(this@WidgetQuickEditActivity)
            Toast.makeText(this@WidgetQuickEditActivity, "Tersimpan", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_NOTE_ID = "extra_widget_note_id"
    }
}
