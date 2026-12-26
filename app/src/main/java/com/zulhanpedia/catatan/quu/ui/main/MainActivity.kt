package com.zulhanpedia.catatan.quu.ui.main

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.zulhanpedia.catatan.quu.BuildConfig
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs
import com.zulhanpedia.catatan.quu.data.update.GitHubUpdateChecker
import com.zulhanpedia.catatan.quu.databinding.ActivityMainBinding
import com.zulhanpedia.catatan.quu.ui.editor.NoteEditorActivity
import com.zulhanpedia.catatan.quu.ui.lock.LockActivity
import com.zulhanpedia.catatan.quu.ui.settings.SettingsActivity
import com.zulhanpedia.catatan.quu.util.DateHelper
import com.zulhanpedia.catatan.quu.util.ShareHelper
import com.zulhanpedia.catatan.quu.widget.CatatanWidgetHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: CatatanDatabase
    private lateinit var prefs: AppPrefs
    private lateinit var adapter: NoteAdapter

    private var notesJob: Job? = null
    private var currentSearch: String = ""
    private var currentCategory: String = "Semua"
    private var currentMonth: Int = 0 // 0 = semua
    private var currentYear: Int = 0 // 0 = semua
    private var isUnlockedThisSession = false
    private var lastUpdateCheckAt = 0L
    private var isCheckingUpdate = false
    private var dismissedUpdateTag: String? = null

    private val lockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            isUnlockedThisSession = true
            checkForUpdatesIfNeeded(force = true)
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = CatatanDatabase.getInstance(this)
        prefs = AppPrefs(this)

        setupRecyclerView()
        setupMonthSpinner()
        observeYearsSpinner()
        setupSearch()
        setupActions()
        observeNotes()

        if (prefs.isAppLockEnabled && prefs.hasPin() && !isUnlockedThisSession) {
            lockLauncher.launch(Intent(this, LockActivity::class.java))
        } else {
            isUnlockedThisSession = true
            checkForUpdatesIfNeeded(force = true)
        }
    }

    override fun onResume() {
        super.onResume()
        if (isUnlockedThisSession) {
            checkForUpdatesIfNeeded(force = false)
        }
    }

    private fun setupRecyclerView() {
        adapter = NoteAdapter(
            onClick = { note ->
                startActivity(
                    Intent(this, NoteEditorActivity::class.java)
                        .putExtra(NoteEditorActivity.EXTRA_NOTE_ID, note.id)
                )
            },
            onTogglePin = { note ->
                lifecycleScope.launch {
                    db.noteDao().setPinned(note.id, !note.isPinned)
                    CatatanWidgetHelper.requestRefresh(this@MainActivity)
                }
            },
            onShare = { note ->
                ShareHelper.shareNote(this, note)
            },
            onDelete = { note ->
                AlertDialog.Builder(this)
                    .setTitle("Hapus Catatan")
                    .setMessage("Hapus \"${note.title}\"?")
                    .setPositiveButton("Hapus") { _, _ ->
                        lifecycleScope.launch {
                            db.noteDao().delete(note)
                            CatatanWidgetHelper.requestRefresh(this@MainActivity)
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        )
        binding.rvNotes.layoutManager = LinearLayoutManager(this)
        binding.rvNotes.adapter = adapter
    }

    private fun setupMonthSpinner() {
        val months = listOf("Semua Bulan") + DateHelper.MONTHS_ID
        val monthAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, months)
        binding.spinnerMonth.adapter = monthAdapter
        binding.spinnerMonth.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                currentMonth = position
                observeNotes()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun observeYearsSpinner() {
        lifecycleScope.launch {
            db.noteDao().observeAvailableYears().collectLatest { yearsFromDb ->
                val currentYearInt = DateHelper.todayTriple().third
                val allYears = (yearsFromDb + currentYearInt).distinct().sortedDescending()
                val labels = listOf("Semua Tahun") + allYears.map { it.toString() }
                val yearAdapter = ArrayAdapter(
                    this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    labels
                )
                binding.spinnerYear.adapter = yearAdapter
                binding.spinnerYear.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        currentYear = if (position == 0) 0 else allYears[position - 1]
                        observeNotes()
                    }

                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                }
            }
        }
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                currentSearch = s?.toString()?.trim() ?: ""
                observeNotes()
            }
        })
    }

    private fun setupActions() {
        binding.fabAddNote.setOnClickListener {
            startActivity(Intent(this, NoteEditorActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun observeNotes() {
        notesJob?.cancel()
        notesJob = lifecycleScope.launch {
            db.noteDao().observeFilteredNotes(
                search = currentSearch,
                category = currentCategory,
                month = currentMonth,
                year = currentYear
            ).collectLatest { list ->
                adapter.submitList(list)
                binding.tvEmptyState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                binding.tvNoteCount.text = "${list.size} catatan"
            }
        }
    }

    private fun checkForUpdatesIfNeeded(force: Boolean) {
        if (isCheckingUpdate) return
        val now = System.currentTimeMillis()
        // Cek ulang tiap 2 menit saat aplikasi kembali dibuka dari background
        if (!force && (now - lastUpdateCheckAt) < 120_000L) return

        isCheckingUpdate = true
        lifecycleScope.launch {
            try {
                val info = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                if (info != null) {
                    lastUpdateCheckAt = System.currentTimeMillis()
                }
                if (info != null && info.isUpdateAvailable && info.latestTag != dismissedUpdateTag && !isFinishing) {
                    binding.tvUpdateTitle.text = "Pembaruan tersedia · ${info.latestTag}"
                    val preview = info.changelog
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .ifEmpty { "Ketuk Detail untuk melihat perubahan terbaru." }
                    binding.tvUpdatePreview.text = preview
                    binding.cardUpdateBanner.visibility = View.VISIBLE

                    val openDetail: () -> Unit = {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Pembaruan ${info.latestTag}")
                            .setMessage(info.changelog.ifBlank { "Perbaikan dan peningkatan aplikasi." })
                            .setPositiveButton("Perbarui Sekarang") { _, _ ->
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                            }
                            .setNegativeButton("Nanti", null)
                            .show()
                    }

                    binding.cardUpdateBanner.setOnClickListener { openDetail() }
                    binding.btnUpdateDetail.setOnClickListener { openDetail() }
                    binding.btnUpdateNow.setOnClickListener {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                    }
                    binding.btnUpdateDismiss.setOnClickListener {
                        dismissedUpdateTag = info.latestTag
                        binding.cardUpdateBanner.visibility = View.GONE
                    }
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }
}
