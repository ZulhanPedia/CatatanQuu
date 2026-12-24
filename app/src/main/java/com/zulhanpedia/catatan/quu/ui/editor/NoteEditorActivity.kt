package com.zulhanpedia.catatan.quu.ui.editor

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.gson.Gson
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.data.local.NoteEntity
import com.zulhanpedia.catatan.quu.data.model.CategoryCatalog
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
    private var selectedCategory: String = CategoryCatalog.ALL.first().name
    private var existingCreatedAt: Long = System.currentTimeMillis()
    private val checklistItems = mutableListOf<ChecklistItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNoteEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = CatatanDatabase.getInstance(this)
        noteId = intent.getLongExtra(EXTRA_NOTE_ID, 0L)

        setupMonthDropdown()
        setupCategoryChips()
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

    private fun setupCategoryChips() {
        binding.chipGroupCategory.removeAllViews()
        CategoryCatalog.ALL.forEach { cat ->
            val chip = Chip(this).apply {
                text = cat.name
                isCheckable = true
                isChecked = cat.name == selectedCategory
                setOnClickListener { selectedCategory = cat.name }
            }
            binding.chipGroupCategory.addView(chip)
        }
    }

    private fun setupChecklist() {
        checklistAdapter = ChecklistAdapter(checklistItems) {
            val d = binding.etDay.text.toString().toIntOrNull() ?: DateHelper.todayTriple().first
            val mIdx = DateHelper.MONTHS_ID.indexOf(binding.actvMonth.text.toString())
            val m = if (mIdx >= 0) mIdx + 1 else DateHelper.todayTriple().second
            val y = binding.etYear.text.toString().toIntOrNull() ?: DateHelper.todayTriple().third
            Triple(d, m, y)
        }
        binding.rvChecklist.layoutManager = LinearLayoutManager(this)
        binding.rvChecklist.adapter = checklistAdapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnDatePicker.setOnClickListener {
            val currentDay = binding.etDay.text.toString().toIntOrNull() ?: DateHelper.todayTriple().first
            val currentMonthIdx = DateHelper.MONTHS_ID.indexOf(binding.actvMonth.text.toString())
                .takeIf { it >= 0 } ?: (DateHelper.todayTriple().second - 1)
            val currentYear = binding.etYear.text.toString().toIntOrNull() ?: DateHelper.todayTriple().third

            DatePickerDialog(this, { _, y, mZero, d ->
                binding.etDay.setText(d.toString())
                binding.actvMonth.setText(DateHelper.MONTHS_ID[mZero], false)
                binding.etYear.setText(y.toString())
            }, currentYear, currentMonthIdx, currentDay).show()
        }

        binding.btnModeText.setOnClickListener { setChecklistMode(false) }
        binding.btnModeChecklist.setOnClickListener { setChecklistMode(true) }

        binding.btnAddChecklistItem.setOnClickListener {
            checklistAdapter.addEmptyItem()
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
        binding.layoutTextMode.visibility = if (enabled) View.GONE else View.VISIBLE
        binding.layoutChecklistMode.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.btnModeText.isSelected = !enabled
        binding.btnModeChecklist.isSelected = enabled
        if (enabled && checklistItems.isEmpty()) {
            checklistAdapter.addEmptyItem()
        }
    }

    private fun updatePinUi() {
        binding.btnTogglePin.text = if (isPinned) "Disematkan" else "Sematkan"
    }

    private fun loadExistingNote(id: Long) {
        lifecycleScope.launch {
            val note = db.noteDao().getNoteById(id) ?: return@launch
            existingCreatedAt = note.createdAt
            isPinned = note.isPinned
            selectedCategory = note.category

            binding.etTitle.setText(note.title)
            binding.etTags.setText(note.tags)
            binding.etContent.setText(note.content)
            binding.etDay.setText(note.day.toString())
            binding.actvMonth.setText(DateHelper.MONTHS_ID.getOrElse(note.month - 1) { "Januari" }, false)
            binding.etYear.setText(note.year.toString())

            for (i in 0 until binding.chipGroupCategory.childCount) {
                val chip = binding.chipGroupCategory.getChildAt(i) as? Chip
                chip?.isChecked = chip?.text?.toString() == note.category
            }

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
            Toast.makeText(this, "Tanggal, Bulan, dan Tahun wajib diisi.", Toast.LENGTH_SHORT).show()
            return null
        }
        if (!DateHelper.isValidDate(day, month, year)) {
            Toast.makeText(this, "Tanggal tidak valid. Periksa kembali angka tanggal/bulan/tahun.", Toast.LENGTH_SHORT).show()
            return null
        }
        return Triple(day, month, year)
    }

    private fun buildPreviewNote(): NoteEntity? {
        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, "Judul catatan wajib diisi.", Toast.LENGTH_SHORT).show()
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
            category = selectedCategory,
            colorHex = CategoryCatalog.colorFor(selectedCategory),
            tags = binding.etTags.text.toString().trim(),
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
            Toast.makeText(this@NoteEditorActivity, "Catatan tersimpan", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_NOTE_ID = "extra_note_id"
    }
}
