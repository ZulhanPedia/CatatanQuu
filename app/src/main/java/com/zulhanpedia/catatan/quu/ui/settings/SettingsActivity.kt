package com.zulhanpedia.catatan.quu.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.zulhanpedia.catatan.quu.BuildConfig
import com.zulhanpedia.catatan.quu.R
import com.zulhanpedia.catatan.quu.data.backup.BackupResult
import com.zulhanpedia.catatan.quu.data.backup.GoogleDriveBackupHelper
import com.zulhanpedia.catatan.quu.data.local.CatatanDatabase
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs
import com.zulhanpedia.catatan.quu.data.update.GitHubUpdateChecker
import com.zulhanpedia.catatan.quu.databinding.ActivitySettingsBinding
import com.zulhanpedia.catatan.quu.util.BiometricHelper
import com.zulhanpedia.catatan.quu.util.DateHelper
import com.zulhanpedia.catatan.quu.widget.CatatanWidgetHelper
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPrefs
    private lateinit var db: CatatanDatabase

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            prefs.googleAccountEmail = account.email
            refreshDriveUi()
            Toast.makeText(this, "Akun Google terhubung: ${account.email}", Toast.LENGTH_SHORT).show()
        } catch (e: ApiException) {
            Toast.makeText(
                this,
                "Gagal masuk Google (kode ${e.statusCode}). Pastikan SHA-1 terdaftar di Google Cloud Console.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPrefs(this)
        db = CatatanDatabase.getInstance(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.tvAppVersion.text = "Versi saat ini: v${BuildConfig.VERSION_NAME}"

        setupThemeToggle()
        setupSecurityControls()
        setupDriveBackupControls()
        setupUpdateControl()
    }

    private fun setupThemeToggle() {
        binding.switchDarkMode.isChecked = prefs.isDarkMode
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.isDarkMode = isChecked
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
    }

    private fun setupSecurityControls() {
        binding.switchAppLock.isChecked = prefs.isAppLockEnabled && prefs.hasPin()
        binding.switchBiometric.isChecked = prefs.isBiometricEnabled
        binding.switchBiometric.isEnabled = binding.switchAppLock.isChecked && BiometricHelper.isAvailable(this)

        binding.switchAppLock.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                showSetPinDialog()
            } else {
                prefs.clearPin()
                binding.switchBiometric.isChecked = false
                binding.switchBiometric.isEnabled = false
                Toast.makeText(this, "Kunci aplikasi dinonaktifkan", Toast.LENGTH_SHORT).show()
            }
        }

        binding.switchBiometric.setOnCheckedChangeListener { _, isChecked ->
            prefs.isBiometricEnabled = isChecked
        }

        binding.btnChangePin.setOnClickListener { showSetPinDialog() }
    }

    private fun showSetPinDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_pin_setup, null)
        val etPin = view.findViewById<EditText>(R.id.etNewPin)
        val etConfirm = view.findViewById<EditText>(R.id.etConfirmPin)

        AlertDialog.Builder(this)
            .setTitle("Atur PIN Aplikasi")
            .setView(view)
            .setPositiveButton("Simpan") { _, _ ->
                val p1 = etPin.text.toString().trim()
                val p2 = etConfirm.text.toString().trim()
                when {
                    p1.length < 4 -> {
                        Toast.makeText(this, "PIN minimal 4 digit", Toast.LENGTH_SHORT).show()
                        binding.switchAppLock.isChecked = prefs.isAppLockEnabled && prefs.hasPin()
                    }
                    p1 != p2 -> {
                        Toast.makeText(this, "Konfirmasi PIN tidak cocok", Toast.LENGTH_SHORT).show()
                        binding.switchAppLock.isChecked = prefs.isAppLockEnabled && prefs.hasPin()
                    }
                    else -> {
                        prefs.setPin(p1)
                        prefs.isAppLockEnabled = true
                        binding.switchAppLock.isChecked = true
                        binding.switchBiometric.isEnabled = BiometricHelper.isAvailable(this)
                        Toast.makeText(this, "PIN berhasil disimpan", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Batal") { _, _ ->
                binding.switchAppLock.isChecked = prefs.isAppLockEnabled && prefs.hasPin()
            }
            .show()
    }

    private fun setupDriveBackupControls() {
        refreshDriveUi()

        binding.btnLinkGoogle.setOnClickListener {
            val existing = GoogleDriveBackupHelper.getSignedInAccount(this)
            if (existing != null) {
                GoogleDriveBackupHelper.getSignInClient(this).signOut().addOnCompleteListener {
                    prefs.googleAccountEmail = null
                    refreshDriveUi()
                    Toast.makeText(this, "Akun Google dilepas", Toast.LENGTH_SHORT).show()
                }
            } else {
                val intent = GoogleDriveBackupHelper.getSignInClient(this).signInIntent
                googleSignInLauncher.launch(intent)
            }
        }

        binding.btnBackupNow.setOnClickListener {
            setDriveBusy(true)
            lifecycleScope.launch {
                val notes = db.noteDao().getAllNotes()
                when (val res = GoogleDriveBackupHelper.uploadBackup(this@SettingsActivity, notes)) {
                    is BackupResult.Success -> {
                        prefs.lastBackupTime = DateHelper.formatNowTimestamp()
                        refreshDriveUi()
                        Toast.makeText(this@SettingsActivity, res.message, Toast.LENGTH_LONG).show()
                    }
                    is BackupResult.Error -> {
                        Toast.makeText(this@SettingsActivity, res.message, Toast.LENGTH_LONG).show()
                    }
                }
                setDriveBusy(false)
            }
        }

        binding.btnRestoreNow.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Pulihkan Data dari Drive")
                .setMessage("Data catatan lokal saat ini akan diganti dengan backup dari Google Drive. Lanjutkan?")
                .setPositiveButton("Restore") { _, _ ->
                    setDriveBusy(true)
                    lifecycleScope.launch {
                        val (restoredNotes, res) = GoogleDriveBackupHelper.restoreBackup(this@SettingsActivity)
                        when (res) {
                            is BackupResult.Success -> {
                                restoredNotes?.let {
                                    db.noteDao().replaceAllNotes(it)
                                    CatatanWidgetHelper.requestRefresh(this@SettingsActivity)
                                }
                                Toast.makeText(this@SettingsActivity, res.message, Toast.LENGTH_LONG).show()
                            }
                            is BackupResult.Error -> {
                                Toast.makeText(this@SettingsActivity, res.message, Toast.LENGTH_LONG).show()
                            }
                        }
                        setDriveBusy(false)
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun refreshDriveUi() {
        val account = GoogleDriveBackupHelper.getSignedInAccount(this)
        val connected = account != null
        binding.tvGoogleAccount.text = if (connected) {
            "Terhubung: ${account?.email ?: prefs.googleAccountEmail}"
        } else {
            "Belum ada akun Google terhubung"
        }
        binding.btnLinkGoogle.text = if (connected) "Putus Akun Google" else "Kaitkan Akun Google"
        binding.btnBackupNow.isEnabled = connected
        binding.btnRestoreNow.isEnabled = connected
        binding.tvLastBackup.text = "Backup terakhir: ${prefs.lastBackupTime}"
    }

    private fun setDriveBusy(busy: Boolean) {
        binding.btnBackupNow.isEnabled = !busy && GoogleDriveBackupHelper.getSignedInAccount(this) != null
        binding.btnRestoreNow.isEnabled = !busy && GoogleDriveBackupHelper.getSignedInAccount(this) != null
        binding.btnBackupNow.text = if (busy) "Memproses..." else "Backup Sekarang"
    }

    private fun setupUpdateControl() {
        binding.btnCheckUpdate.setOnClickListener {
            binding.btnCheckUpdate.isEnabled = false
            binding.btnCheckUpdate.text = "Memeriksa..."
            lifecycleScope.launch {
                val info = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                binding.btnCheckUpdate.isEnabled = true
                binding.btnCheckUpdate.text = "Cek Update"

                if (info == null) {
                    Toast.makeText(
                        this@SettingsActivity,
                        "Belum ada rilis di GitHub atau koneksi terputus.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (info.isUpdateAvailable) {
                    AlertDialog.Builder(this@SettingsActivity)
                        .setTitle("Update Tersedia (${info.latestTag})")
                        .setMessage(info.changelog)
                        .setPositiveButton("Update / Unduh") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                        }
                        .setNegativeButton("Nanti", null)
                        .show()
                } else {
                    Toast.makeText(
                        this@SettingsActivity,
                        "CatatanQuu sudah versi terbaru (v${BuildConfig.VERSION_NAME}).",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}
