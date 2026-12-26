package com.zulhanpedia.catatan.quu.ui.editor

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.gson.Gson
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.data.local.NoteEntity
import com.zulhanpedia.catatan.quu.data.model.ChecklistItem
import com.zulhanpedia.catatan.quu.databinding.ActivityNoteEditorBinding
import com.zulhanpedia.catatan.quu.util.DateHelper
import com.zulhanpedia.catatan.quu.util.ShareHelper
import com.zulhanpedia.catatan.quu.widget.CatatanWidgetHelper
import kotlinx.coroutines.launch

class NoteEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNoteEditorBinding
    private lateinit var db: CatatanDatabase
    private lateinit var checklistAdapter: ChecklistAdapter

    private var noteId: Long = 0L
    private var isPinned: Boolean = false
    private var isChecklistMode: Boolean = false
    private var existingCreatedAt: Long = System.currentTimeMillis()
    private val checklistItems = mutableListOf<ChecklistItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNoteEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = CatatanDatabase.getInstance(this)
        noteId = intent.getLongExtra(EXTRA_NOTE_ID, 0L)

        setupMonthDropdown()
        setupChecklist()
        setupListeners()

        val (d, m, y) = DateHelper.todayTriple()
        binding.etDay.setText(d.toString())
        binding.actvMonth.setText(DateHelper.MONTHS_ID[m - 1], false)
        binding.etYear.setText(y.toString())

        if (noteId > 0L) {
            loadExistingNote(noteId)
            binding.tvEditorHeader.text = "Edit Catatan"
            binding.btnDeleteNote.visibility = View.VISIBLE
        } else {
            binding.tvEditorHeader.text = "Catatan Baru"
            binding.btnDeleteNote.visibility = View.GONE
        }
    }

    private fun setupMonthDropdown() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            DateHelper.MONTHS_ID
        )
        binding.actvMonth.setAdapter(adapter)
    }

    private fun setupChecklist() {
        checklistAdapter = ChecklistAdapter(checklistItems) {
            currentNoteDate()
        }
        binding.rvChecklist.layoutManager = LinearLayoutManager(this)
        binding.rvChecklist.itemAnimator = null
        binding.rvChecklist.adapter = checklistAdapter
    }

    private fun currentNoteDate(): Triple<Int, Int, Int> {
        val d = binding.etDay.text.toString().toIntOrNull() ?: DateHelper.todayTriple().first
        val mIdx = DateHelper.MONTHS_ID.indexOf(binding.actvMonth.text.toString())
        val m = if (mIdx >= 0) mIdx + 1 else DateHelper.todayTriple().second
        val y = binding.etYear.text.toString().toIntOrNull() ?: DateHelper.todayTriple().third
        return Triple(d, m, y)
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        // Tombol kecil di dalam kotak catatan untuk beralih teks <-> daftar centang
        binding.btnToggleChecklist.setOnClickListener {
            if (!isChecklistMode) {
                val (d, m, y) = currentNoteDate()
                val rawLines = binding.etContent.text.toString()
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
                binding.etContent.setText(mergedText)
                setChecklistMode(false)
            }
        }

        binding.btnAddChecklistItem.setOnClickListener {
            checklistAdapter.addEmptyItem()
            binding.noteEditorScroll.post {
                binding.noteEditorScroll.fullScroll(View.FOCUS_DOWN)
            }
        }

        binding.btnTogglePin.setOnClickListener {
            isPinned = !isPinned
            updatePinUi()
        }

        binding.btnCopy.setOnClickListener {
            buildPreviewNote()?.let { ShareHelper.copyToClipboard(this, it) }
        }

        binding.btnShare.setOnClickListener {
            buildPreviewNote()?.let { ShareHelper.shareNote(this, it) }
        }

        binding.btnDeleteNote.setOnClickListener {
            if (noteId > 0L) {
                AlertDialog.Builder(this)
                    .setTitle("Hapus Catatan")
                    .setMessage("Yakin ingin menghapus catatan ini?")
                    .setPositiveButton("Hapus") { _, _ ->
                        lifecycleScope.launch {
                            db.noteDao().getNoteById(noteId)?.let { db.noteDao().delete(it) }
                            CatatanWidgetHelper.requestRefresh(this@NoteEditorActivity)
                            finish()
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }

        binding.btnSave.setOnClickListener { saveNote() }
    }

    private fun setChecklistMode(enabled: Boolean) {
        isChecklistMode = enabled
        binding.etContent.visibility = if (enabled) View.GONE else View.VISIBLE
        binding.layoutChecklistMode.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.btnToggleChecklist.text = if (enabled) "Teks" else "☑ Daftar"
    }

    private fun updatePinUi() {
        binding.btnTogglePin.text = if (isPinned) "Disematkan" else "Sematkan"
    }

    private fun loadExistingNote(id: Long) {
        lifecycleScope.launch {
            val note = db.noteDao().getNoteById(id) ?: return@launch
            existingCreatedAt = note.createdAt
            isPinned = note.isPinned

            binding.etTitle.setText(note.title)
            binding.etContent.setText(note.content)
            binding.etDay.setText(note.day.toString())
            binding.actvMonth.setText(DateHelper.MONTHS_ID.getOrElse(note.month - 1) { "Januari" }, false)
            binding.etYear.setText(note.year.toString())

            checklistItems.clear()
            checklistItems.addAll(note.getChecklistItems())
            checklistAdapter.notifyDataSetChanged()
            setChecklistMode(note.isChecklist)
            updatePinUi()
        }
    }

    private fun parseDateTriple(): Triple<Int, Int, Int>? {
        val day = binding.etDay.text.toString().trim().toIntOrNull()
        val monthIdx = DateHelper.MONTHS_ID.indexOf(binding.actvMonth.text.toString().trim())
        val month = if (monthIdx >= 0) monthIdx + 1 else binding.actvMonth.text.toString().trim().toIntOrNull()
        val year = binding.etYear.text.toString().trim().toIntOrNull()

        if (day == null || month == null || year == null) {
            Toast.makeText(this, "Lengkapi tanggal, bulan, dan tahun dulu.", Toast.LENGTH_SHORT).show()
            return null
        }
        if (!DateHelper.isValidDate(day, month, year)) {
            Toast.makeText(this, "Tanggal tidak sesuai. Periksa lagi ya.", Toast.LENGTH_SHORT).show()
            return null
        }
        return Triple(day, month, year)
    }

    private fun buildPreviewNote(): NoteEntity? {
        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, "Tulis judul catatan dulu.", Toast.LENGTH_SHORT).show()
            return null
        }
        val (d, m, y) = parseDateTriple() ?: return null
        val cleanItems = checklistAdapter.getCleanItems()
        return NoteEntity(
            id = noteId,
            title = title,
            content = binding.etContent.text.toString().trim(),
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
    }

    private fun saveNote() {
        val note = buildPreviewNote() ?: return
        lifecycleScope.launch {
            db.noteDao().upsert(note)
            CatatanWidgetHelper.requestRefresh(this@NoteEditorActivity)
            Toast.makeText(this@NoteEditorActivity, "Tersimpan", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_NOTE_ID = "extra_note_id"
    }
}
